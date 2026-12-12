// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.ui

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.tyfayw.bvclockalarm.data.db.AlarmEntity
import com.tyfayw.bvclockalarm.ui.about.AboutScreen
import com.tyfayw.bvclockalarm.ui.edit.AlarmEditScreen
import com.tyfayw.bvclockalarm.ui.list.AlarmListScreen
import com.tyfayw.bvclockalarm.ui.navigation.Routes
import com.tyfayw.bvclockalarm.ui.settings.SettingsScreen

/**
 * 主界面导航图。
 *
 * 只有在门禁放行后才会被渲染（见 [AppRoot]），因此图内不存在门禁路由。
 * ViewModel 由各 Screen 内部通过 `viewModel(factory = ...)` 获取，
 * 保持 Screen 只接收回调参数、不暴露 NavController。
 *
 * 注意：响铃页**不**在这里被导航进入，而是由 [AppRoot] 以覆盖层形式渲染
 * （原因见 AppRoot 内的注释）。本图的 [Routes.RINGING_PATTERN] 仅为保持路由完整，
 * 避免将来需要深链接时重复定义。
 *
 * @param navController 可注入以便测试
 */
@Composable
fun MainNavigationHost(
    onOpenNotificationSettings: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onRequestIgnoreBatteryOptimizations: () -> Unit,
    onOpenFullScreenIntentSettings: () -> Unit,
    navController: NavHostController = rememberNavController(),
) {
    NavHost(
        navController = navController,
        startDestination = Routes.ALARM_LIST,
    ) {
        // 闹钟列表（首页）
        composable(Routes.ALARM_LIST) {
            AlarmListScreen(
                onCreateAlarm = { navController.navigate(Routes.alarmEdit(NEW_ALARM_ID)) },
                onEditAlarm = { alarmId -> navController.navigate(Routes.alarmEdit(alarmId)) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
            )
        }

        // 添加/编辑闹钟
        composable(
            route = Routes.ALARM_EDIT_PATTERN,
            arguments = listOf(
                navArgument(Routes.ARG_ALARM_ID) { type = NavType.LongType },
            ),
        ) { backStackEntry ->
            val alarmId = backStackEntry.arguments?.getLong(Routes.ARG_ALARM_ID) ?: NEW_ALARM_ID
            AlarmEditScreen(
                alarmId = alarmId,
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() },
            )
        }

        // 设置
        composable(Routes.SETTINGS) {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onOpenAbout = { navController.navigate(Routes.ABOUT) },
                onOpenNotificationSettings = onOpenNotificationSettings,
                onOpenExactAlarmSettings = onOpenExactAlarmSettings,
                onRequestIgnoreBatteryOptimizations = onRequestIgnoreBatteryOptimizations,
                onOpenFullScreenIntentSettings = onOpenFullScreenIntentSettings,
            )
        }

        // 关于
        composable(Routes.ABOUT) {
            AboutScreen(onBack = { navController.popBackStack() })
        }
    }
}

/** 「新建」用 0 表示，与 [AlarmEntity.ID_UNSET] 保持一致。 */
const val NEW_ALARM_ID = AlarmEntity.ID_UNSET
