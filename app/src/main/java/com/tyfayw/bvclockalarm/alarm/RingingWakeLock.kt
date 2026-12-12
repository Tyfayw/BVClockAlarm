// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.alarm

import android.content.Context
import android.os.PowerManager
import android.util.Log

/**
 * 响铃期间的 CPU 唤醒锁。
 *
 * 为什么必须要它：闹钟在**熄屏 + 未充电**时触发，这正是最常见的场景。
 * 此时屏幕是关的，若没有 PARTIAL_WAKE_LOCK：
 * - B 站 playurl 的 TLS 握手和 ExoPlayer 的流式缓冲会被 CPU 休眠掐断，
 *   表现为「闹钟响了半秒就没了」或「一直没声音，只有震动」；
 * - 系统铃声虽然由 Ringtone 播放，但播放器线程同样可能被冻结。
 *
 * 为什么不写在 RingingService 里：Service 已经有 300 行、职责够多，
 * 唤醒锁的获取/超时/释放属于独立的系统资源管理，单独成类也方便单测与复用。
 *
 * 超时是硬性要求：即便 onDestroy 因为进程被杀而没走到，
 * 系统也会在 [TIMEOUT_MILLIS] 后自动回收，避免用户白掉电。
 *
 * @param context 任意 Context，内部只保留 applicationContext
 */
class RingingWakeLock(context: Context) {

    private val appContext = context.applicationContext

    private var wakeLock: PowerManager.WakeLock? = null

    /**
     * 获取唤醒锁，重复调用是安全的（已持有则直接返回）。
     *
     * @return true 表示当前持有唤醒锁；false 表示设备不支持或系统拒绝
     */
    fun acquire(): Boolean {
        if (wakeLock?.isHeld == true) return true
        val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
        if (powerManager == null) {
            Log.e(TAG, "无法获取 PowerManager，响铃期间 CPU 可能休眠")
            return false
        }
        return try {
            val lock = powerManager.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                WAKE_LOCK_TAG,
            )
            lock.setReferenceCounted(false)
            // 超时兜底：最坏情况进程被杀导致没释放，系统也会自动回收
            lock.acquire(TIMEOUT_MILLIS)
            wakeLock = lock
            true
        } catch (e: Exception) {
            // SecurityException（缺 WAKE_LOCK 权限）等：不阻断响铃，只记录
            Log.e(TAG, "获取唤醒锁失败，响铃可能不够稳定", e)
            false
        }
    }

    /** 释放唤醒锁。可重复调用，未持有时什么也不做。 */
    fun release() {
        val lock = wakeLock ?: return
        wakeLock = null
        try {
            if (lock.isHeld) lock.release()
        } catch (e: Exception) {
            Log.w(TAG, "释放唤醒锁异常", e)
        }
    }

    /**
     * 续期：保持唤醒锁，但把 10 分钟超时从**现在**重新计时。
     *
     * 为什么必须有它：[acquire] 在已持有时直接返回（`setReferenceCounted(false)` 下
     * 重复 acquire 也不会重置超时）。而同一只服务实例可能连续响两次
     * （用户贪睡后服务被复用、或两只闹钟时间重叠），若第二次只说 acquire，
     * 超时时刻仍锚在第一次，第二只闹钟可能响到一半就被系统回收唤醒锁、CPU 休眠静音。
     *
     * @return 同 [acquire]
     */
    fun renew(): Boolean {
        release()
        return acquire()
    }

    private companion object {
        const val TAG = "RingingWakeLock"

        /** 唤醒锁 tag，排查电量问题时可在 dumpsys 里直接搜到。 */
        const val WAKE_LOCK_TAG = "bvclockalarm:ringing"

        /**
         * 最长持有 10 分钟。
         *
         * 闹钟响铃很少超过这个时长：用户要么关掉、要么贪睡（贪睡会重启服务并重新计时），
         * 真响到 10 分钟说明用户不在设备旁，此时再占着 CPU 只会白耗电。
         */
        const val TIMEOUT_MILLIS = 10L * 60L * 1000L
    }
}
