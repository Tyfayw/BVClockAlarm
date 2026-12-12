// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.data.repository

import com.tyfayw.bvclockalarm.data.AlarmRepository
import com.tyfayw.bvclockalarm.data.db.AlarmDao
import com.tyfayw.bvclockalarm.data.db.AlarmEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/**
 * [AlarmRepository] 的 Room 实现。
 *
 * 只做「契约 → DAO」的搬运，不在这里放业务规则：
 * 计算下一次触发时刻属于调度层，判定是否重复属于实体自身，
 * 仓库层一旦开始做这些，同一份逻辑很快会在 UI 里再出现一份。
 *
 * 写操作统一包 [withContext] + [Dispatchers.IO]，即使 DAO 的挂起方法本身
 * 已经离开调用者线程；这样既不依赖 Room 的线程池细节，
 * 也让「哪里会阻塞磁盘」在阅读时一眼可见。
 */
class AlarmRepositoryImpl(
    private val dao: AlarmDao,
) : AlarmRepository {

    /** Room 的 Flow 已在查询执行器上产生值，这里直接透传，不做额外缓冲。 */
    override fun observeAll(): Flow<List<AlarmEntity>> = dao.observeAll()

    override suspend fun getEnabled(): List<AlarmEntity> = dao.getEnabled()

    override suspend fun getById(id: Long): AlarmEntity? = dao.getById(id)

    override suspend fun insert(alarm: AlarmEntity): Long = withContext(Dispatchers.IO) {
        dao.insert(alarm)
    }

    override suspend fun update(alarm: AlarmEntity): Unit = withContext(Dispatchers.IO) {
        dao.update(alarm)
    }

    override suspend fun delete(alarm: AlarmEntity): Unit = withContext(Dispatchers.IO) {
        dao.delete(alarm)
    }

    /**
     * 用块体而不是 `= withContext { ... }`：DAO 返回受影响行数，
     * 契约要求返回 Unit，表达式体在这里会因为 Int 无法隐式转成 Unit 而编译失败。
     */
    override suspend fun deleteById(id: Long) {
        withContext(Dispatchers.IO) {
            dao.deleteById(id)
        }
    }

    /**
     * 返回切换后的启用值。
     *
     * 正常情况下单列 UPDATE 命中即代表写入成功，直接把入参回给 UI 即可，
     * 省掉一次回读；只有「0 行受影响」说明该闹钟已被别处删除，
     * 此时回读一次拿到真实终态，避免把写失败当成成功显示。
     */
    override suspend fun setEnabled(id: Long, enabled: Boolean): Boolean =
        withContext(Dispatchers.IO) {
            if (dao.setEnabled(id, enabled) > 0) {
                enabled
            } else {
                dao.getById(id)?.enabled ?: enabled
            }
        }

    /** 同 [deleteById]，DAO 行数结果在此被丢弃。 */
    override suspend fun markFiredOnce(id: Long) {
        withContext(Dispatchers.IO) {
            dao.markFiredOnce(id)
        }
    }
}
