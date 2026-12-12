// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.data

import kotlinx.coroutines.flow.Flow

/**
 * 应用级设置与权限同意状态的持久化契约（DataStore 实现）。
 *
 * 「同意状态持久化 + 检测到系统权限被撤销则重置」是本 App 的硬性门禁，
 * 相关字段集中在这里，避免散落在各 ViewModel 中。
 */
interface SettingsRepository {

    /** 是否已在权限说明页点击「同意并继续」。 */
    val permissionAccepted: Flow<Boolean>

    /** 一次性读取同意状态，供启动路由判断。 */
    suspend fun isPermissionAccepted(): Boolean

    /** 写入同意状态。 */
    suspend fun setPermissionAccepted(accepted: Boolean)

    /** 是否已完成首次引导（用于区分「首次启动」与「撤销后重弹」）。 */
    suspend fun isFirstLaunchDone(): Boolean

    /** 标记首次引导已完成。 */
    suspend fun setFirstLaunchDone(done: Boolean)
}
