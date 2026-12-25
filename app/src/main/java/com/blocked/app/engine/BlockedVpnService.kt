package com.blocked.app.engine

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import com.blocked.app.MainActivity
import com.blocked.app.R
import com.blocked.app.data.local.prefs.BlockedPreferencesRepository
import com.blocked.app.data.repository.AnalyticsRepository
import com.blocked.app.data.repository.RuleRepository
import com.blocked.engine.model.BlockingRule
import com.blocked.engine.model.OverrideGrant
import com.blocked.engine.model.TargetFeature
import com.blocked.engine.network.DnsPacketCodec
import com.blocked.engine.network.DomainDecision
import com.blocked.engine.network.DomainMatcher
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.time.LocalDateTime
import javax.inject.Inject

/**
 * Local on-device DNS filtering VPN.
 *
 * - Blocks explicitly configured domain/subdomain rules locally by replying with NXDOMAIN
 *   (zero external DNS call for blocked queries).
 * - Forwards allowed queries via a `protect()`ed socket to the active system network DNS server
 *   obtained from `ConnectivityManager` (no hardcoded external DNS provider).
 * - Never blocks broad platform domains (e.g. youtube.com) for feature-only rules.
 */
@AndroidEntryPoint
class BlockedVpnService : VpnService() {

    @Inject lateinit var ruleRepository: RuleRepository
    @Inject lateinit var analyticsRepository: AnalyticsRepository
    @Inject lateinit var preferencesRepository: BlockedPreferencesRepository

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var vpnInterface: ParcelFileDescriptor? = null
    private var packetLoopJob: Job? = null

    @Volatile private var cachedRules: List<BlockingRule> = emptyList()
    @Volatile private var cachedOverrides: List<OverrideGrant> = emptyList()

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
        serviceScope.launch {
            ruleRepository.enabledRules.collectLatest { cachedRules = it }
        }
        serviceScope.launch {
            analyticsRepository.observeActiveOverrides().collectLatest { cachedOverrides = it }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopVpn()
            return START_NOT_STICKY
        }
        startForegroundWithNotification()
        startVpn()
        return START_STICKY
    }

    private fun startForegroundWithNotification() {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, BlockedVpnService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle(getString(R.string.vpn_notification_title))
            .setContentText(getString(R.string.vpn_notification_body))
            .setContentIntent(openIntent)
            .addAction(0, getString(R.string.vpn_notification_stop), stopIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun startVpn() {
        if (vpnInterface != null) return
        val builder = Builder()
            .setSession(getString(R.string.app_name))
            .addAddress(TUN_CLIENT_IP, 32)
            .addDnsServer(TUN_DNS_IP)
            .addRoute(TUN_DNS_IP, 32)
            .setMtu(1500)

        runCatching { builder.addDisallowedApplication(packageName) }

        val fd = runCatching { builder.establish() }.getOrNull()
        if (fd == null) {
            _isRunning.value = false
            stopSelf()
            return
        }

        vpnInterface = fd
        _isRunning.value = true
        packetLoopJob = serviceScope.launch { runPacketLoop(fd) }
    }

    private suspend fun runPacketLoop(fd: ParcelFileDescriptor) {
        val input = FileInputStream(fd.fileDescriptor)
        val output = FileOutputStream(fd.fileDescriptor)
        val buffer = ByteArray(2048)

        while (serviceScope.isActive && vpnInterface != null) {
            val length = try {
                input.read(buffer)
            } catch (_: Exception) {
                break
            }
            if (length <= 0) continue

            val parsed = DnsPacketCodec.parseIpv4UdpDnsQuery(buffer, length) ?: continue
            val nowLocal = LocalDateTime.now()
            val decision = DomainMatcher.evaluate(
                queryDomain = parsed.queryDomain,
                rules = cachedRules,
                localDayOfWeek = nowLocal.dayOfWeek.value,
                localMinuteOfDay = nowLocal.hour * 60 + nowLocal.minute,
                nowEpochMs = System.currentTimeMillis(),
                activeOverrides = cachedOverrides,
            )

            when (decision) {
                is DomainDecision.Block -> {
                    val nxReply = DnsPacketCodec.buildNxDomainResponse(buffer, parsed)
                    runCatching { output.write(nxReply) }
                    serviceScope.launch {
                        analyticsRepository.recordBlockEvent(
                            ruleId = decision.rule.id,
                            ruleName = decision.rule.name,
                            packageName = null,
                            feature = TargetFeature.NETWORK_DOMAIN,
                            domain = parsed.queryDomain,
                            actionTaken = "VPN_NXDOMAIN",
                        )
                    }
                }

                DomainDecision.Allow, is DomainDecision.AllowByException -> {
                    val upstreamDns = resolveSystemDnsServer() ?: run {
                        // Offline or no upstream DNS available: answer cleanly with NXDOMAIN instead of hanging.
                        val fallback = DnsPacketCodec.buildNxDomainResponse(buffer, parsed)
                        runCatching { output.write(fallback) }
                        continue
                    }
                    val queryPayload = DnsPacketCodec.extractDnsPayload(buffer, parsed)
                    val responsePayload = forwardDnsQuery(queryPayload, upstreamDns) ?: continue
                    val ipPacket = DnsPacketCodec.wrapDnsPayloadAsIpv4Udp(
                        dnsPayload = responsePayload.first,
                        payloadLength = responsePayload.second,
                        parsed = parsed,
                    )
                    runCatching { output.write(ipPacket) }
                }
            }
        }
    }

    private fun resolveSystemDnsServer(): InetAddress? {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return null
        val network = cm.activeNetwork ?: return null
        val linkProps = cm.getLinkProperties(network) ?: return null
        return linkProps.dnsServers.firstOrNull { addr ->
            addr is Inet4Address && addr.hostAddress != TUN_DNS_IP
        } ?: linkProps.dnsServers.firstOrNull { it.hostAddress != TUN_DNS_IP }
    }

    private fun forwardDnsQuery(payload: ByteArray, upstream: InetAddress): Pair<ByteArray, Int>? {
        return runCatching {
            DatagramSocket().use { socket ->
                protect(socket)
                socket.soTimeout = 2_500
                socket.send(DatagramPacket(payload, payload.size, upstream, 53))
                val recvBuf = ByteArray(1500)
                val recvPacket = DatagramPacket(recvBuf, recvBuf.size)
                socket.receive(recvPacket)
                recvBuf to recvPacket.length
            }
        }.getOrNull()
    }

    private fun stopVpn() {
        packetLoopJob?.cancel()
        packetLoopJob = null
        runCatching { vpnInterface?.close() }
        vpnInterface = null
        _isRunning.value = false
        serviceScope.launch { preferencesRepository.setVpnBlockingEnabled(false) }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onRevoke() {
        stopVpn()
        super.onRevoke()
    }

    override fun onDestroy() {
        stopVpn()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun ensureNotificationChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.vpn_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.vpn_channel_desc)
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
    }

    companion object {
        const val ACTION_START = "com.blocked.app.VPN_START"
        const val ACTION_STOP = "com.blocked.app.VPN_STOP"
        private const val CHANNEL_ID = "blocked_vpn_channel"
        private const val NOTIFICATION_ID = 4102
        private const val TUN_CLIENT_IP = "10.89.0.2"
        private const val TUN_DNS_IP = "10.89.0.1"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun start(context: Context) {
            val intent = Intent(context, BlockedVpnService::class.java).setAction(ACTION_START)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, BlockedVpnService::class.java).setAction(ACTION_STOP)
            context.startService(intent)
        }
    }
}
