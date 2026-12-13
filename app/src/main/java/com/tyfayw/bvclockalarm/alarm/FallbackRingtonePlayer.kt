// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.alarm

import android.content.Context
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.util.Log

/**
 * 系统铃声降级播放器：B 站音频拿不到（无网 / 直链过期 / 接口风控）时的唯一退路。
 *
 * 从 [AlarmAudioPlayer] 里拆出来，理由是职责不同：那边管网络流媒体，这边管
 * 「系统里有什么能响的东西」，两者的兼容性坑完全不相干。
 *
 * 两个必须记住的兼容点：
 * 1. `Ringtone.setLooping` 是 API 28 才有的，minSdk 26 上直接用它只会响一遍
 *    （系统闹铃大多 20~40 秒），响完就只剩振动 —— 所以低版本改用 MediaPlayer 循环。
 * 2. 铃声必须走 `STREAM_ALARM`：走媒体音量的话，用户把媒体音量调 0 就再也叫不醒。
 *
 * @param requestRamp 需要渐强时的回调；由调用方负责临时拉高闹钟音量，本类不碰音量。
 */
internal class FallbackRingtonePlayer(
    context: Context,
    private val requestRamp: () -> Unit,
) {

    private val appContext = context.applicationContext
    private var ringtone: Ringtone? = null

    /** API 26/27 的循环铃声载体，见类注释第 1 点。 */
    private var loopPlayer: MediaPlayer? = null

    /** 是否有可播放的系统铃声。返回 false 时调用方只能保留振动。 */
    fun play(ramp: Boolean): Boolean {
        stop()
        val uri = resolveDefaultRingtoneUri()
        if (uri == null) {
            Log.e(TAG, "设备没有可用的默认铃声，只能保留振动")
            return false
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            if (startLoopingMediaPlayer(uri, ramp)) return true
            Log.w(TAG, "MediaPlayer 起播失败，退回 Ringtone 单次播放")
        }
        return startRingtone(uri, ramp)
    }

    /** 停止并释放载体。可重复调用。 */
    fun stop() {
        stopLoopPlayer()
        val current = ringtone
        ringtone = null
        if (current == null) return
        try {
            if (current.isPlaying) current.stop()
        } catch (e: Exception) {
            Log.w(TAG, "停止系统铃声异常", e)
        }
    }

    /** 用 Ringtone 播放（API 28+ 可循环）。 */
    private fun startRingtone(uri: Uri, ramp: Boolean): Boolean {
        val instance = try {
            RingtoneManager.getRingtone(appContext, uri)
        } catch (e: Exception) {
            Log.e(TAG, "获取系统铃声失败", e)
            null
        }
        if (instance == null) {
            Log.e(TAG, "设备没有可用的默认铃声，只能保留振动")
            return false
        }
        return try {
            // 注意：这里是 android.media.AudioAttributes，与 ExoPlayer 的 media3 版本不是同一个类
            instance.audioAttributes = PLATFORM_ALARM_ATTRIBUTES
            // setLooping 是 API 28 才有；低版本由上面的 MediaPlayer 分支兜底
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                instance.isLooping = true
            }
            // 先起渐强再 play：渐强第一步会把音量压到接近 0，避免第一声就满音量
            if (ramp) requestRamp()
            instance.play()
            ringtone = instance
            true
        } catch (e: Exception) {
            Log.e(TAG, "播放系统铃声失败", e)
            false
        }
    }

    /** API 26/27 的循环铃声兜底：MediaPlayer 挂 STREAM_ALARM 通道并无限循环。 */
    private fun startLoopingMediaPlayer(uri: Uri, ramp: Boolean): Boolean {
        val player = try {
            MediaPlayer().apply {
                setAudioAttributes(PLATFORM_ALARM_ATTRIBUTES)
                setDataSource(appContext, uri)
                isLooping = true
                prepare()
            }
        } catch (e: Exception) {
            Log.e(TAG, "准备循环铃声失败", e)
            return false
        }
        return try {
            if (ramp) requestRamp()
            player.start()
            loopPlayer = player
            true
        } catch (e: Exception) {
            Log.e(TAG, "播放循环铃声失败", e)
            try {
                player.release()
            } catch (releaseError: Exception) {
                Log.w(TAG, "释放循环铃声失败", releaseError)
            }
            false
        }
    }

    /** 释放 API 26/27 的循环铃声播放器。 */
    private fun stopLoopPlayer() {
        val player = loopPlayer
        loopPlayer = null
        if (player == null) return
        try {
            if (player.isPlaying) player.stop()
        } catch (e: Exception) {
            Log.w(TAG, "停止循环铃声异常", e)
        }
        try {
            player.release()
        } catch (e: Exception) {
            Log.w(TAG, "释放循环铃声异常", e)
        }
    }

    /** 取系统默认闹铃 URI；取不到再退到通知音，两者都没有才返回 null。 */
    private fun resolveDefaultRingtoneUri(): Uri? = try {
        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
    } catch (e: Exception) {
        Log.e(TAG, "读取系统铃声 URI 失败", e)
        null
    }

    private companion object {
        const val TAG = "FallbackRingtonePlayer"

        /** Ringtone / MediaPlayer 用的平台音频属性（与 media3 的 AudioAttributes 同名不同类）。 */
        val PLATFORM_ALARM_ATTRIBUTES = android.media.AudioAttributes.Builder()
            .setUsage(android.media.AudioAttributes.USAGE_ALARM)
            .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
    }
}
