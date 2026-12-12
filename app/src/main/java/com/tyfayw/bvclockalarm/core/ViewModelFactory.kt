// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.core

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider

/**
 * ViewModel 工厂工具。
 *
 * 不引入 Hilt，用最小实现把「构造函数带依赖」的 ViewModel 交给 Compose。
 * 各 ViewModel 只暴露 `Action`（用户意图）与 `UiState`（界面状态），
 * 避免把 ViewModel 实例直接传进 Composable。
 */
object ViewModelFactory {

    /** 快速创建带参数的 ViewModel 工厂。 */
    inline fun <reified VM : ViewModel> factory(
        crossinline creator: () -> VM,
    ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = creator() as T
    }
}
