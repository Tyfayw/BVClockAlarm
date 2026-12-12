// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.alarm

import android.content.Context
import android.content.Intent

/**
 * 响铃界面的控制入口。
 *
 * 为什么用广播而不是直接持有 Service 引用：
 * 响铃界面与前台服务分属不同生命周期（Activity 可能被系统重建、Service 可能先启动），
 * 用显式广播解耦后，两边都不需要互相持有实例，也不会因内存泄漏导致闹钟停不下来。
 *
 * 通知栏上的「贪睡 / 关闭」按钮走同一套广播，保证两条入口行为完全一致。
 */
object RingingCommands {

    /** 关闭闹钟，停止播放并移除前台服务。 */
    fun dismiss(context: Context, alarmId: Long) {
        sendAction(context, alarmId, AlarmIntentArgs.ACTION_DISMISS)
    }

    /** 贪睡：停止当前播放，并在指定分钟后再次响铃。 */
    fun snooze(context: Context, alarmId: Long) {
        sendAction(context, alarmId, AlarmIntentArgs.ACTION_SNOOZE)
    }

    private fun sendAction(context: Context, alarmId: Long, action: String) {
        val intent = Intent(context, RingingActionReceiver::class.java).apply {
            this.action = action
            putExtra(AlarmIntentArgs.EXTRA_ALARM_ID, alarmId)
        }
        context.sendBroadcast(intent)
    }
}
