// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import com.tyfayw.bvclockalarm.data.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * DataStore 实例必须是「每个文件名一个」的进程级单例，
 * 所以扩展属性只能放在文件顶层：放进类里会让每个实例各自建一份连接，
 * 两个实例同时写同一个文件会抛 IllegalStateException。
 */
private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/**
 * [SettingsRepository] 的 Preferences DataStore 实现。
 *
 * 「是否同意权限」是硬门禁，它的默认值必须是 false：
 * 文件损坏、读到脏数据、字段缺失时一律当作「未同意」，
 * 让用户重新走一次说明页，好过在用户没同意的情况下继续走权限流程。
 */
class SettingsRepositoryImpl(
    context: Context,
) : SettingsRepository {

    // 只保留 ApplicationContext：仓库可能被长生命周期对象持有，
    // 存 Activity 会造成泄漏。顶层 dataStore 扩展挂在任意 Context 上，
    // 用 ApplicationContext 取到的是同一份进程级实例。
    private val appContext: Context = context.applicationContext

    /**
     * 读到 [IOException] 时降级为空配置而不是让整条 Flow 终止。
     *
     * DataStore 在磁盘被清理、文件句柄失效时会抛 IOException；
     * 若让它冒泡，收集者会在无提示的情况下永远收不到值。
     * 降级为「未同意」是安全的一侧：最坏结果是多看一次权限说明页。
     */
    private val preferences: Flow<Preferences> = appContext.dataStore.data
        .catch { error ->
            if (error is IOException) {
                emit(emptyPreferences())
            } else {
                throw error
            }
        }

    override val permissionAccepted: Flow<Boolean> = preferences
        .map { it[KEY_PERMISSION_ACCEPTED] ?: false }
        // DataStore 会在写入后重发同一份快照，去掉重复值以免门禁界面被反复重组。
        .distinctUntilChanged()

    /** 首次引导与同意状态分开存：撤销权限后需要重新同意，但不应重新播放引导。 */
    private val firstLaunchDone: Flow<Boolean> = preferences
        .map { it[KEY_FIRST_LAUNCH_DONE] ?: false }
        .distinctUntilChanged()

    override suspend fun isPermissionAccepted(): Boolean = permissionAccepted.first()

    /**
     * 用块体：`edit` 的返回值是写完后的 [Preferences] 快照，
     * 而契约要求返回 Unit，表达式体会因此类型不匹配。
     * 写入本身是原子的，不需要额外的结果回传。
     */
    override suspend fun setPermissionAccepted(accepted: Boolean) {
        withContext(Dispatchers.IO) {
            appContext.dataStore.edit { prefs ->
                prefs[KEY_PERMISSION_ACCEPTED] = accepted
            }
        }
    }

    override suspend fun isFirstLaunchDone(): Boolean = firstLaunchDone.first()

    /**
     * 上次检查时权限是否齐全。
     *
     * 与 [permissionAccepted] 一样走 preferences flow（自带 IOException 降级）。
     * 默认值 false：老用户升级上来没有这个字段时，不会误判成「权限被撤销」，
     * 因为撤销判定要求「从 true 变成 false」，初始 false 不满足这个条件。
     */
    private val lastKnownAllGranted: Flow<Boolean> = preferences
        .map { it[KEY_LAST_KNOWN_ALL_GRANTED] ?: false }
        .distinctUntilChanged()

    override suspend fun isLastKnownAllGranted(): Boolean = lastKnownAllGranted.first()

    /** 同 [setPermissionAccepted]，忽略 `edit` 回传的快照。 */
    override suspend fun setLastKnownAllGranted(granted: Boolean) {
        withContext(Dispatchers.IO) {
            appContext.dataStore.edit { prefs ->
                prefs[KEY_LAST_KNOWN_ALL_GRANTED] = granted
            }
        }
    }
    /** 同 [setPermissionAccepted]，忽略 `edit` 回传的快照。 */
    override suspend fun setFirstLaunchDone(done: Boolean) {
        withContext(Dispatchers.IO) {
            appContext.dataStore.edit { prefs ->
                prefs[KEY_FIRST_LAUNCH_DONE] = done
            }
        }
    }

    companion object {
        /** 键名一旦发布即为持久化格式的一部分，改名等于丢弃老用户的已有状态。 */
        private val KEY_PERMISSION_ACCEPTED = booleanPreferencesKey("permission_accepted")

        private val KEY_FIRST_LAUNCH_DONE = booleanPreferencesKey("first_launch_done")

        /** 「上次检查时权限齐全」；只用于识别「从有到无」的撤销动作。 */
        private val KEY_LAST_KNOWN_ALL_GRANTED = booleanPreferencesKey("last_known_all_granted")
    }
}
