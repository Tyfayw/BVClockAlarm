// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.data

import com.tyfayw.bvclockalarm.data.db.AlarmEntity
import kotlinx.coroutines.flow.Flow

/**
 * 闹钟数据仓库契约。
 *
 * UI 层与调度层只依赖这个接口，不直接接触 Room。
 * 所有方法都是挂起函数或 Flow，DAO 内部自行切到 IO 线程。
 */
interface AlarmRepository {

    /** 全量闹钟，按「小时+分钟」升序；列表页据此渲染。 */
    fun observeAll(): Flow<List<AlarmEntity>>

    /** 仅已启用的闹钟，供调度器在开机/时间变更后重排。 */
    suspend fun getEnabled(): List<AlarmEntity>

    /** 按 id 取单个闹钟，不存在返回 null。 */
    suspend fun getById(id: Long): AlarmEntity?

    /** 新建闹钟，返回自增主键。 */
    suspend fun insert(alarm: AlarmEntity): Long

    /** 更新已存在的闹钟。 */
    suspend fun update(alarm: AlarmEntity)

    /** 删除闹钟。 */
    suspend fun delete(alarm: AlarmEntity)

    /** 删除指定 id 的闹钟。 */
    suspend fun deleteById(id: Long)

    /** 切换启用状态，返回切换后的值。 */
    suspend fun setEnabled(id: Long, enabled: Boolean): Boolean

    /** 标记单次闹钟已响过，避免重复触发。 */
    suspend fun markFiredOnce(id: Long)
}
