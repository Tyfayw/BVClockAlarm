// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.permission

import android.content.Context
import androidx.activity.compose.ManagedActivityResultLauncher

/**
 * 系统权限状态的实时检测与申请入口。
 *
 * 与 DataStore 里的「同意标记」不同，这里读的是**真实系统状态**：
 * 用户可能在系统设置里撤销了权限，下次启动必须重新弹说明页。
 */
interface PermissionChecker {

    /** 是否拥有通知权限（Android 13+ 需运行时授予，低版本默认 true）。 */
    fun hasNotificationPermission(context: Context): Boolean

    /** 是否拥有精确闹钟权限（Android 12+ 可为 false）。 */
    fun hasExactAlarmPermission(context: Context): Boolean

    /** 是否已忽略电池优化（加入白名单）。 */
    fun isIgnoringBatteryOptimizations(context: Context): Boolean

    /** 是否可发起全屏 Intent 通知（Android 14+ 需单独授权）。 */
    fun canUseFullScreenIntent(context: Context): Boolean

    /** 三项核心权限是否全部就绪；门禁页在返回主界面前校验它。 */
    fun allGranted(context: Context): Boolean

    /** 跳转系统「通知设置」页。 */
    fun openNotificationSettings(context: Context)

    /** 跳转系统「闹钟和提醒」页。 */
    fun openExactAlarmSettings(context: Context)

    /** 发起电池优化白名单请求。 */
    fun requestIgnoreBatteryOptimizations(context: Context)

    /** 跳转系统「全屏通知」页（Android 14+）。 */
    fun openFullScreenIntentSettings(context: Context)

    /**
     * 逐个申请运行时权限（仅通知），由 Activity 的 launcher 执行。
     * 说明页只做告知，真正系统弹窗在使用点触发。
     */
    fun launchNotificationPermission(
        launcher: ManagedActivityResultLauncher<String, Boolean>,
    )
}
