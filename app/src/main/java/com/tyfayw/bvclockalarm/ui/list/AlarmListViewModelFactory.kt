// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.ui.list

import android.content.Context
import androidx.lifecycle.ViewModelProvider
import com.tyfayw.bvclockalarm.core.AppContainer
import com.tyfayw.bvclockalarm.core.ViewModelFactory

/**
 * 列表页 ViewModel 工厂。
 *
 * 依赖从 [AppContainer.instance] 取，Context 只保留 Application 级实例，
 * 因此工厂本身可以在 Composable 里 `remember` 后安全复用。
 */
object AlarmListViewModelFactory {

    fun create(context: Context): ViewModelProvider.Factory {
        val container = AppContainer.instance
        val appContext = context.applicationContext
        return ViewModelFactory.factory {
            AlarmListViewModel(
                repository = container.alarmRepository,
                scheduler = container.alarmScheduler,
                permissionChecker = container.permissionChecker,
                appContext = appContext,
            )
        }
    }
}
