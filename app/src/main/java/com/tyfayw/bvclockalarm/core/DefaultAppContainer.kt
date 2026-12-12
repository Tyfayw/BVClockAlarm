// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.core

import android.content.Context
import com.tyfayw.bvclockalarm.alarm.AlarmScheduler
import com.tyfayw.bvclockalarm.alarm.AlarmSchedulerImpl
import com.tyfayw.bvclockalarm.alarm.SystemCapabilityReader
import com.tyfayw.bvclockalarm.alarm.SystemCapabilitySnapshot
import com.tyfayw.bvclockalarm.bilibili.BilibiliApiClient
import com.tyfayw.bvclockalarm.bilibili.BvAudioCache
import com.tyfayw.bvclockalarm.bilibili.BvAudioCacheImpl
import com.tyfayw.bvclockalarm.bilibili.BvResolver
import com.tyfayw.bvclockalarm.bilibili.BvResolverImpl
import com.tyfayw.bvclockalarm.data.AlarmRepository
import com.tyfayw.bvclockalarm.data.SettingsRepository
import com.tyfayw.bvclockalarm.data.db.AlarmDatabase
import com.tyfayw.bvclockalarm.data.repository.AlarmRepositoryImpl
import com.tyfayw.bvclockalarm.data.repository.SettingsRepositoryImpl
import com.tyfayw.bvclockalarm.permission.PermissionChecker
import com.tyfayw.bvclockalarm.permission.PermissionCheckerImpl

/**
 * 生产环境的依赖容器实现。
 *
 * 所有单例都懒加载创建，Application 只需构造一次。
 * 依赖的声明顺序与分层方向一致（data → bilibili → alarm → permission），
 * 阅读时自上而下即为依赖关系。
 */
class DefaultAppContainer(private val appContext: Context) : AppContainer,
    ApplicationContainer {

    /** Room 数据库单例。 */
    private val database: AlarmDatabase by lazy { AlarmDatabase.create(appContext) }

    override val alarmRepository: AlarmRepository by lazy {
        AlarmRepositoryImpl(database.alarmDao())
    }

    override val settingsRepository: SettingsRepository by lazy {
        SettingsRepositoryImpl(appContext)
    }

    override val permissionChecker: PermissionChecker by lazy { PermissionCheckerImpl() }

    override val bvResolver: BvResolver by lazy {
        BvResolverImpl(
            context = appContext,
            apiClient = BilibiliApiClient(),
        )
    }

    override val bvAudioCache: BvAudioCache by lazy { BvAudioCacheImpl(appContext) }

    override val alarmScheduler: AlarmScheduler by lazy {
        AlarmSchedulerImpl(
            context = appContext,
            alarmRepository = alarmRepository,
            permissionChecker = permissionChecker,
        )
    }

    override val systemCapabilityReader: SystemCapabilityReader =
        SystemCapabilityReader { context: Context ->
            SystemCapabilitySnapshot(
                canScheduleExact = permissionChecker.hasExactAlarmPermission(context),
                notificationsGranted = permissionChecker.hasNotificationPermission(context),
                ignoringBatteryOptimizations = permissionChecker.isIgnoringBatteryOptimizations(context),
                canUseFullScreenIntent = permissionChecker.canUseFullScreenIntent(context),
            )
        }

    /** 容器的 Application Context，供需要 Context 的场景使用。 */
    val context: Context get() = appContext

    override val appContextForContainer: Context get() = appContext
}

/** 容器实现需额外暴露 Application Context（用于通知、跳转设置页等）。 */
interface ApplicationContainer {
    val appContextForContainer: Context
}
