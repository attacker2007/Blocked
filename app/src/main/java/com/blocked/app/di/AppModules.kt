package com.blocked.app.di

import android.content.Context
import androidx.room.Room
import com.blocked.app.data.local.db.AnalyticsDao
import com.blocked.app.data.local.db.BlockedDatabase
import com.blocked.app.data.local.db.Migrations
import com.blocked.app.data.local.db.RuleDao
import com.blocked.app.data.local.db.SyncQueueDao
import com.blocked.engine.detector.FeatureDetectorRegistry
import com.blocked.engine.evaluator.BlockingEngine
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): BlockedDatabase {
        return Room.databaseBuilder(
            context,
            BlockedDatabase::class.java,
            BlockedDatabase.DB_NAME,
        )
            .addMigrations(*Migrations.ALL)
            .build()
    }

    @Provides
    fun provideRuleDao(db: BlockedDatabase): RuleDao = db.ruleDao()

    @Provides
    fun provideAnalyticsDao(db: BlockedDatabase): AnalyticsDao = db.analyticsDao()

    @Provides
    fun provideSyncQueueDao(db: BlockedDatabase): SyncQueueDao = db.syncQueueDao()
}

@Module
@InstallIn(SingletonComponent::class)
object EngineModule {

    @Provides
    @Singleton
    fun provideFeatureDetectorRegistry(): FeatureDetectorRegistry = FeatureDetectorRegistry()

    @Provides
    @Singleton
    fun provideBlockingEngine(registry: FeatureDetectorRegistry): BlockingEngine =
        BlockingEngine(registry)
}
