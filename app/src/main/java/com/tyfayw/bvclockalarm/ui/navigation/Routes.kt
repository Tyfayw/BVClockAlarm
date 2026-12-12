// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.ui.navigation

/**
 * 全工程路由常量。
 *
 * 用常量而不是散落的字符串字面量，避免拼写错误导致导航静默失败。
 * [ROUTE_GATE] 不在 NavHost 内，它是独立于主图之外的门禁页，
 * 这样主界面根本没有「被导航到」的入口，杜绝绕过权限说明的后门。
 */
object Routes {

    /** 权限说明门禁页（NavHost 之外，由根 Composable 条件渲染）。 */
    const val GATE = "gate"

    /** 闹钟列表（首页）。 */
    const val ALARM_LIST = "alarm_list"

    /** 添加/编辑闹钟；[ARG_ALARM_ID] 为 0 表示新建。 */
    const val ALARM_EDIT = "alarm_edit"

    /** 设置页。 */
    const val SETTINGS = "settings"

    /** 关于页。 */
    const val ABOUT = "about"

    /** 响铃页；参数为目标闹钟 id。 */
    const val RINGING = "ringing"

    const val ARG_ALARM_ID = "alarmId"

    /** 编辑页完整路由模板。 */
    const val ALARM_EDIT_PATTERN = "$ALARM_EDIT/{$ARG_ALARM_ID}"

    /** 响铃页完整路由模板。 */
    const val RINGING_PATTERN = "$RINGING/{$ARG_ALARM_ID}"

    /** 构造编辑页路由。 */
    fun alarmEdit(alarmId: Long): String = "$ALARM_EDIT/$alarmId"

    /** 构造响铃页路由。 */
    fun ringing(alarmId: Long): String = "$RINGING/$alarmId"
}
