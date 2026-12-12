// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.alarm

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log

/**
 * 响铃期间的持续振动。
 *
 * 为什么不用通知渠道自带的振动：渠道振动只在通知**首次弹出**时触发一次，
 * 闹钟要一直响到用户操作，必须自己维持循环波形。
 *
 * 为什么必须显式停止：波形带 repeat 索引，不调用 cancel() 会一直振下去，
 * 用户关了闹钟手机还在抖，是本类最容易出的线上问题。
 *
 * @param context 任意 Context，内部只保留 applicationContext
 */
class VibrateHelper(context: Context) {

    private val appContext: Context = context.applicationContext

    /** 是否已发起振动，避免重复 start 叠加出多路振动。 */
    private var vibrating: Boolean = false

    private val vibrator: Vibrator? = resolveVibrator()

    /**
     * 开始循环振动。
     *
     * @return true 表示确实开始振动；无振动器或调用失败返回 false
     */
    fun start(): Boolean {
        if (vibrating) return true
        val target = vibrator
        if (target == null || !target.hasVibrator()) {
            // 平板、模拟器等无马达设备：静默跳过，绝不抛异常打断响铃流程
            Log.w(TAG, "设备没有振动器，跳过振动")
            return false
        }
        return try {
            // repeat = 0 表示从波形数组第 0 位开始无限重复
            val effect = VibrationEffect.createWaveform(VIBRATION_PATTERN, 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                // API 33 起旧的 vibrate(effect, AudioAttributes) 被废弃，
                // 改用 VibrationAttributes，声明 USAGE_ALARM 才能在静音/勿扰下仍按闹钟策略振动
                target.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
            } else {
                @Suppress("DEPRECATION")
                target.vibrate(effect, AlarmNotificationChannels.ALARM_AUDIO_ATTRIBUTES)
            }
            vibrating = true
            true
        } catch (e: Exception) {
            // 部分 ROM 在「勿扰 / 静音」下会拒绝振动调用
            Log.e(TAG, "开始振动失败", e)
            false
        }
    }

    /** 停止振动；重复调用安全。 */
    fun stop() {
        if (!vibrating) return
        vibrating = false
        val target = vibrator ?: return
        try {
            target.cancel()
        } catch (e: Exception) {
            Log.w(TAG, "停止振动失败", e)
        }
    }

    /**
     * 获取振动器。
     *
     * Android 12 起 Vibrator 从 VibratorManager 取（多马达设备可区分具体马达），
     * 旧版本仍走 VIBRATOR_SERVICE。取不到时返回 null 而不是抛异常。
     */
    private fun resolveVibrator(): Vibrator? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = appContext.getSystemService(VibratorManager::class.java)
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    } catch (e: Exception) {
        Log.e(TAG, "获取振动器失败", e)
        null
    }

    private companion object {
        const val TAG = "VibrateHelper"

        /** 振动节奏：响 800ms、停 600ms，与通知渠道里的节奏保持一致。 */
        val VIBRATION_PATTERN = longArrayOf(0L, 800L, 600L, 800L, 600L)
    }
}

/**
 * 振动使用的音频属性。
 *
 * 用 USAGE_ALARM 而不是 USAGE_NOTIFICATION：勿扰模式允许「闹钟」类别的振动穿透，
 * 用通知类别会被静音，导致闹钟只响不震。
 */
private val ALARM_VIBRATION_ATTRIBUTES: AudioAttributes = AudioAttributes.Builder()
    .setUsage(AudioAttributes.USAGE_ALARM)
    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
    .build()
