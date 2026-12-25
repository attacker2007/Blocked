import { Router } from 'express';
import { z } from 'zod';
import { requireAuth } from '../auth.js';
import { withUserContext } from '../db.js';

const RulePayloadSchema = z.object({
  id: z.string().uuid(),
  name: z.string().min(1).max(120),
  targetPackage: z.string().max(200).nullable().optional(),
  targetFeature: z.enum([
    'YOUTUBE_SHORTS',
    'INSTAGRAM_REELS',
    'TIKTOK_FOR_YOU',
    'REDDIT_FEEDS',
    'BROWSER_URL_PATTERN',
    'NETWORK_DOMAIN',
    'WHOLE_APP',
  ]),
  blockingMethod: z.enum([
    'ACCESSIBILITY_FEATURE',
    'ACCESSIBILITY_APP',
    'VPN_LOCAL_DNS',
    'USAGE_LIMIT',
  ]),
  enforcementBehaviour: z.enum([
    'NAVIGATE_BACK_WITH_BANNER',
    'REDIRECT_SAFE_TAB_WITH_BANNER',
    'BLOCK_OVERLAY',
    'VPN_NXDOMAIN',
  ]),
  isEnabled: z.boolean(),
  priority: z.number().int().min(0).max(1000),
  dailyAllowanceSeconds: z.number().int().min(0).nullable().optional(),
  customMessage: z.string().max(500).default(''),
  domainPatterns: z.array(z.string().max(253)).max(500).default([]),
  urlPatterns: z.array(z.string().max(500)).max(500).default([]),
  subredditPatterns: z.array(z.string().max(100)).max(200).default([]),
  allowTemporaryOverride: z.boolean().default(true),
  overrideDurationMinutes: z.number().int().min(1).max(120).default(5),
  maxOverridesPerDay: z.number().int().min(0).max(20).default(2),
  updatedAtEpochMs: z.number().int().nonnegative(),
  deleted: z.boolean().default(false),
});

const SyncRequestSchema = z.object({
  sinceEpochMs: z.number().int().nonnegative().default(0),
  mutations: z.array(RulePayloadSchema).max(200).default([]),
});

export const syncRouter = Router();

syncRouter.post('/v1/sync/rules', requireAuth, async (req, res) => {
  const parsed = SyncRequestSchema.safeParse(req.body);
  if (!parsed.success) {
    res.status(400).json({ error: 'invalid_payload', details: parsed.error.flatten() });
    return;
  }

  const { sub: userId, deviceId } = req.auth!;
  const { sinceEpochMs, mutations } = parsed.data;

  try {
    const result = await withUserContext(userId, async (client) => {
      for (const rule of mutations) {
        const deletedAt = rule.deleted ? new Date(rule.updatedAtEpochMs).toISOString() : null;
        await client.query(
          `
          INSERT INTO blocking_rules (
            id, user_id, owner_device_id, name, target_package, target_feature,
            blocking_method, enforcement_behaviour, is_enabled, priority,
            daily_allowance_seconds, custom_message, domain_patterns, url_patterns,
            subreddit_patterns, allow_temporary_override, override_duration_minutes,
            max_overrides_per_day, updated_at, deleted_at
          ) VALUES (
            $1, $2, $3, $4, $5, $6,
            $7, $8, $9, $10,
            $11, $12, $13, $14,
            $15, $16, $17,
            $18, to_timestamp($19 / 1000.0), $20
          )
          ON CONFLICT (id) DO UPDATE SET
            name = EXCLUDED.name,
            target_package = EXCLUDED.target_package,
            target_feature = EXCLUDED.target_feature,
            blocking_method = EXCLUDED.blocking_method,
            enforcement_behaviour = EXCLUDED.enforcement_behaviour,
            is_enabled = EXCLUDED.is_enabled,
            priority = EXCLUDED.priority,
            daily_allowance_seconds = EXCLUDED.daily_allowance_seconds,
            custom_message = EXCLUDED.custom_message,
            domain_patterns = EXCLUDED.domain_patterns,
            url_patterns = EXCLUDED.url_patterns,
            subreddit_patterns = EXCLUDED.subreddit_patterns,
            allow_temporary_override = EXCLUDED.allow_temporary_override,
            override_duration_minutes = EXCLUDED.override_duration_minutes,
            max_overrides_per_day = EXCLUDED.max_overrides_per_day,
            version = blocking_rules.version + 1,
            updated_at = GREATEST(blocking_rules.updated_at, EXCLUDED.updated_at),
            deleted_at = EXCLUDED.deleted_at
          WHERE blocking_rules.user_id = $2
            AND EXCLUDED.updated_at >= blocking_rules.updated_at
          `,
          [
            rule.id,
            userId,
            deviceId,
            rule.name,
            rule.targetPackage ?? null,
            rule.targetFeature,
            rule.blockingMethod,
            rule.enforcementBehaviour,
            rule.isEnabled,
            rule.priority,
            rule.dailyAllowanceSeconds ?? null,
            rule.customMessage,
            rule.domainPatterns,
            rule.urlPatterns,
            rule.subredditPatterns,
            rule.allowTemporaryOverride,
            rule.overrideDurationMinutes,
            rule.maxOverridesPerDay,
            rule.updatedAtEpochMs,
            deletedAt,
          ],
        );
      }

      const pulled = await client.query(
        `
        SELECT id, name, target_package, target_feature, blocking_method,
               enforcement_behaviour, is_enabled, priority, daily_allowance_seconds,
               custom_message, domain_patterns, url_patterns, subreddit_patterns,
               allow_temporary_override, override_duration_minutes, max_overrides_per_day,
               (EXTRACT(EPOCH FROM updated_at) * 1000)::BIGINT AS updated_at_ms,
               (deleted_at IS NOT NULL) AS deleted
        FROM blocking_rules
        WHERE updated_at > to_timestamp($1 / 1000.0)
        ORDER BY updated_at ASC
        LIMIT 500
        `,
        [sinceEpochMs],
      );

      await client.query(
        `
        INSERT INTO sync_cursors (device_id, last_pulled_at, last_pushed_at)
        VALUES ($1, NOW(), NOW())
        ON CONFLICT (device_id) DO UPDATE SET
          last_pulled_at = NOW(),
          last_pushed_at = NOW(),
          updated_at = NOW()
        `,
        [deviceId],
      );

      return {
        serverEpochMs: Date.now(),
        changes: pulled.rows.map((r) => ({
          id: r.id,
          name: r.name,
          targetPackage: r.target_package,
          targetFeature: r.target_feature,
          blockingMethod: r.blocking_method,
          enforcementBehaviour: r.enforcement_behaviour,
          isEnabled: r.is_enabled,
          priority: r.priority,
          dailyAllowanceSeconds: r.daily_allowance_seconds,
          customMessage: r.custom_message,
          domainPatterns: r.domain_patterns,
          urlPatterns: r.url_patterns,
          subredditPatterns: r.subreddit_patterns,
          allowTemporaryOverride: r.allow_temporary_override,
          overrideDurationMinutes: r.override_duration_minutes,
          maxOverridesPerDay: r.max_overrides_per_day,
          updatedAtEpochMs: Number(r.updated_at_ms),
          deleted: Boolean(r.deleted),
        })),
      };
    });

    res.json(result);
  } catch (err) {
    console.error('Sync error:', err);
    res.status(500).json({ error: 'sync_failed' });
  }
});
