// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.ui.edit

import android.content.Context
import androidx.lifecycle.ViewModelProvider
import com.tyfayw.bvclockalarm.R
import com.tyfayw.bvclockalarm.core.AppContainer
import com.tyfayw.bvclockalarm.core.ViewModelFactory

/**
 * 编辑页 ViewModel 工厂。
 *
 * 需要读 strings.xml 的三条本地文案，因此这里是唯一持有 Context 的地方；
 * 只取 `applicationContext`，不随 Activity 泄漏。
 */
object AlarmEditViewModelFactory {

    fun create(
        context: Context,
        alarmId: Long,
        onSaved: () -> Unit,
    ): ViewModelProvider.Factory {
        val container = AppContainer.instance
        val appContext = context.applicationContext
        val messages = EditMessages(
            emptyInput = appContext.getString(R.string.edit_bv_empty_error),
            invalidFormat = appContext.getString(R.string.edit_bv_invalid_format_error),
            saveFailed = appContext.getString(R.string.edit_save_failed),
            loadFailed = appContext.getString(R.string.edit_load_failed),
        )
        return ViewModelFactory.factory {
            AlarmEditViewModel(
                alarmId = alarmId,
                repository = container.alarmRepository,
                bvResolver = container.bvResolver,
                scheduler = container.alarmScheduler,
                messages = messages,
                onSaved = onSaved,
            )
        }
    }
}
