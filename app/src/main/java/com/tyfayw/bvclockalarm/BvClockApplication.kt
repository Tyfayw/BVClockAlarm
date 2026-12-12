// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm

import android.app.Application
import com.tyfayw.bvclockalarm.alarm.AlarmNotificationChannels
import com.tyfayw.bvclockalarm.core.AppContainer
import com.tyfayw.bvclockalarm.core.DefaultAppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * 应用入口。
 *
 * 职责只有三件事：
 * 1. 初始化依赖容器；
 * 2. 创建通知渠道（响铃渠道必须在任何通知发出前创建）；
 * 3. 启动时重排一次闹钟，修复「App 被卸载重装/系统清理」导致 PendingIntent 丢失的情况。
 */
class BvClockApplication : Application() {

    /** 应用级协程作用域，随进程存活。 */
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        AppContainer.initialize(DefaultAppContainer(this))

        AlarmNotificationChannels.createAll(this)

        // 应用启动后重排已启用闹钟，避免系统清理 PendingIntent 后闹钟静默失效。
        applicationScope.launch {
            AppContainer.instance.alarmScheduler.rescheduleAll()
        }
    }
}
