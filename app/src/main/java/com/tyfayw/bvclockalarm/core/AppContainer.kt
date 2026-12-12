// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.core

import com.tyfayw.bvclockalarm.alarm.AlarmScheduler
import com.tyfayw.bvclockalarm.alarm.SystemCapabilityReader
import com.tyfayw.bvclockalarm.bilibili.BvAudioCache
import com.tyfayw.bvclockalarm.bilibili.BvResolver
import com.tyfayw.bvclockalarm.data.AlarmRepository
import com.tyfayw.bvclockalarm.data.SettingsRepository
import com.tyfayw.bvclockalarm.permission.PermissionChecker

/**
 * 极简依赖容器（手写单例，不引入 Hilt，保持单模块编译轻量）。
 *
 * 由 [com.tyfayw.bvclockalarm.BvClockApplication] 在启动时初始化一次，
 * 之后所有 ViewModel / Receiver / Service 通过 [AppContainer.instance] 取依赖。
 *
 * 之所以抽成接口，是为了在测试中可以替换为假实现。
 */
interface AppContainer {

    val alarmRepository: AlarmRepository

    val settingsRepository: SettingsRepository

    val bvResolver: BvResolver

    val bvAudioCache: BvAudioCache

    val alarmScheduler: AlarmScheduler

    val permissionChecker: PermissionChecker

    /** 一次性读取全部系统能力快照，供设置页与列表页横幅使用。 */
    val systemCapabilityReader: SystemCapabilityReader

    companion object {
        @Volatile
        private var current: AppContainer? = null

        /** 已初始化的容器；未初始化时抛出明确异常，避免空指针蔓延。 */
        val instance: AppContainer
            get() = current ?: error("AppContainer 尚未初始化，请检查 BvClockApplication")

        /** 由 Application 调用，重复调用会被忽略。 */
        fun initialize(container: AppContainer) {
            if (current == null) {
                synchronized(this) {
                    if (current == null) current = container
                }
            }
        }
    }
}
