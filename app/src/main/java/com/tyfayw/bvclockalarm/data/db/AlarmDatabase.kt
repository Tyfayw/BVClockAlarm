// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * 本地数据库，目前只有闹钟一张表。
 *
 * 单例放在 companion 而不是再抽一个 DatabaseProvider：
 * 建库入口只有这里一处，多一层间接不会带来任何测试收益，
 * 反而让「谁持有连接」变得不直观。
 *
 * exportSchema = false：首版没有历史版本要迁移，不导出 schema.json，
 * 省掉 ksp 的 schema 目录配置。代价是将来加字段时必须手写 Migration，
 * 这里留作显式提醒而不是悄悄依赖自动迁移。
 */
@Database(
    entities = [AlarmEntity::class],
    version = 1,
    exportSchema = false, // 首版无历史 schema，避免额外配置 ksp 导出目录
)
abstract class AlarmDatabase : RoomDatabase() {

    abstract fun alarmDao(): AlarmDao

    companion object {
        /**
         * 库名一旦发布就不能再改：改名等价于换一个全新的空库，
         * 用户已设置的闹钟会凭空消失，且不会有任何错误提示。
         */
        private const val DATABASE_NAME = "bvclockalarm.db"

        /** 双重检查锁需要 @Volatile 保证可见性，否则另一个线程可能读到未初始化完成的引用。 */
        @Volatile
        private var instance: AlarmDatabase? = null

        /** 进程内单例；重复调用返回同一个连接池，避免多份连接各自持锁。 */
        fun create(context: Context): AlarmDatabase =
            instance ?: synchronized(this) {
                instance ?: build(context.applicationContext).also { instance = it }
            }

        private fun build(context: Context): AlarmDatabase =
            Room.databaseBuilder(context, AlarmDatabase::class.java, DATABASE_NAME)
                // 首版没有可迁移的旧结构；显式声明走重建，是为了让将来误改 version
                // 时降级为「清库」而不是在启动路径上抛 IllegalStateException 直接崩。
                // 真到加字段那一版，必须补 Migration 并移除此行，否则会丢用户闹钟。
                .fallbackToDestructiveMigration()
                .build()
    }
}
