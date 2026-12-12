// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * 闹钟表的唯一读写入口。
 *
 * 查询一律用挂起函数或 [Flow]：Room 会把 suspend 查询调度到自己的查询执行器上，
 * 调用方不需要、也不应该在 DAO 外面再套一层线程切换，
 * 否则同一次查询会被调度两次，白白多一次上下文切换。
 */
@Dao
interface AlarmDao {

    /**
     * 全量闹钟，按「小时 → 分钟 → 创建时间」升序。
     *
     * 第三个排序键 created_at 不是可有可无的补充：
     * 同一时刻允许存在多个闹钟，只按 hour/minute 排序时 SQLite 对同值行的顺序不确定，
     * 列表在每次重组后可能换位置，用户会以为闹钟被改动了。
     */
    @Query("SELECT * FROM alarms ORDER BY hour ASC, minute ASC, created_at ASC")
    fun observeAll(): Flow<List<AlarmEntity>>

    /** 仅已启用的闹钟；开机、时间变更、权限恢复后调度器据此重排全部闹钟。 */
    @Query("SELECT * FROM alarms WHERE enabled = 1 ORDER BY hour ASC, minute ASC, created_at ASC")
    suspend fun getEnabled(): List<AlarmEntity>

    /** 按 id 取单个闹钟。LIMIT 1 让查询命中后立即停止，不必扫完整张表。 */
    @Query("SELECT * FROM alarms WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): AlarmEntity?

    /**
     * 插入并返回自增主键。
     *
     * 用 REPLACE 而不是 ABORT：编辑页保存时可能带着已有主键回写，
     * REPLACE 把「先删后插」和「原地更新」合并成一次原子写，
     * 避免中间态被列表的 Flow 观察到而产生列表闪一下的问题。
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(alarm: AlarmEntity): Long

    @Update
    suspend fun update(alarm: AlarmEntity)

    @Delete
    suspend fun delete(alarm: AlarmEntity)

    /** 返回受影响行数；0 表示该 id 已被别处删除，调用方可据此区分「删掉了」与「本来就没有」。 */
    @Query("DELETE FROM alarms WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    /**
     * 只改启用位，不整行回写。
     *
     * 列表页的开关与编辑页可能同时存在，整行 update 会用陈旧的副本覆盖掉
     * 编辑页刚改的铃声或重复规则；单列更新把冲突面收缩到最小。
     *
     * **同时复位 fired_once**：这是「重新启用」语义的关键。
     * 单次闹钟响过一次后 fired_once 会留在 1，若这里不清零，
     * 用户关掉再打开开关时 schedule() 算出的下一次触发时间仍是 null，
     * 结果「开关是开的，但永远不会响」——一条静默失效的闹钟。
     * 只在 enabled = 1 时清零：关闭动作不应抹掉「已响过」的历史事实。
     */
    @Query("UPDATE alarms SET enabled = :enabled, fired_once = CASE WHEN :enabled = 1 THEN 0 ELSE fired_once END WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean): Int

    /**
     * 把单次闹钟标记为已响过。
     *
     * 同样用独立的 UPDATE 而不是读改写整行：响铃服务与 UI 处于不同进程生命周期，
     * 一条 SQL 完成写入能缩短持锁窗口，也保证响铃侧的写入不会覆盖用户同时做的编辑。
     */
    @Query("UPDATE alarms SET fired_once = 1 WHERE id = :id")
    suspend fun markFiredOnce(id: Long): Int
}
