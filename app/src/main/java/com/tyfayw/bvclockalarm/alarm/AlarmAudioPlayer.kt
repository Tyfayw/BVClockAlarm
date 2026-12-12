// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.alarm

import android.content.Context
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import com.tyfayw.bvclockalarm.bilibili.BilibiliConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import android.media.AudioAttributes as PlatformAudioAttributes

/**
 * 响铃音频播放器：B 站音频用 ExoPlayer，全部音源失败时降级系统铃声。
 *
 * 三条硬性行为，任何一条坏掉都会变成线上事故：
 *
 * 1. **永不静默失败**。主直链 + backupUrls 逐个尝试，全部失败立刻回调调用方切系统铃声。
 *    闹钟「响不了」比「响得不体面」严重得多。
 * 2. **渐强必须可取消**。渐强从 0 开始，若 stop() 没取消渐强任务，
 *    会留下一个 0 音量的播放器在后台空转，表现为「闹钟在响但没声音」。
 * 3. **系统铃声走 STREAM_ALARM**。走闹钟音量而非媒体音量，用户把媒体音量调 0
 *    也依然能被叫醒；渐强需要临时改系统音量，因此 stop() 里必须还原。
 */
class AlarmAudioPlayer(private val context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var exoPlayer: ExoPlayer? = null
    private var fallbackRingtone: Ringtone? = null

    /**
     * API 26/27 的降级铃声载体。
     *
     * `Ringtone.setLooping` 是 API 28 才有的，minSdk 26 上用它只能响一遍
     * （系统闹铃大多 20~40 秒），响完就只剩振动 —— 而降级路径往往必定走到
     * （直链带 Referer 校验，缺头就 403）。所以低版本改用 MediaPlayer + isLooping。
     */
    private var fallbackLoopPlayer: MediaPlayer? = null
    private var rampJob: Job? = null

    /** 播放 B 站直链时必须带的 Referer，缺了 CDN 会返回 403。 */
    private var currentReferer: String? = null

    /** 待尝试的直链队列与当前下标；播放失败时据此决定「换源」还是「放弃」。 */
    private var sources: List<String> = emptyList()
    private var sourceIndex: Int = 0
    private var volumeRamp: Boolean = false

    /** 已经通知过降级后不再重复回调，避免连续错误把系统铃声反复重启。 */
    private var notifiedFailure: Boolean = false

    /** 渐强临时改过系统闹钟音量时记录原值，停止时还原，避免污染用户设置。 */
    private var savedAlarmVolume: Int? = null

    /** 全部音源都失败时回调：服务用它切换到系统铃声，避免用户听不到响铃。 */
    var onAllSourcesFailed: (() -> Unit)? = null

    /**
     * 播放网络音频。[urls] 依次尝试，[ramp] 为 true 时从 0 渐强到 1（约 20 秒）。
     * [referer] 是 B 站 CDN 校验的来源页，缺了它绝大多数直链会返回 403。
     * 返回 false 表示连播放器都没建起来，调用方应立即降级。
     */
    fun playBvAudio(urls: List<String>, ramp: Boolean, referer: String? = null): Boolean {
        stop()
        val usable = urls.filter { it.isNotBlank() }
        if (usable.isEmpty()) return false
        sources = usable
        sourceIndex = 0
        volumeRamp = ramp
        currentReferer = referer
        notifiedFailure = false
        return startCurrentSource()
    }

    /**
     * 降级播放系统闹铃。返回 false 表示连默认铃声都取不到（极少数定制 ROM），
     * 调用方只能保留振动。
     */
    fun playFallbackRingtone(ramp: Boolean): Boolean {
        stop()
        notifiedFailure = true
        val uri = resolveDefaultRingtoneUri()
        if (uri == null) {
            Log.e(TAG, "设备没有可用的默认铃声，只能保留振动")
            return false
        }
        // API 28 起 Ringtone 自带 setLooping；低版本它只响一遍，必须换 MediaPlayer
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            if (startLoopingMediaPlayer(uri, ramp)) return true
            Log.w(TAG, "MediaPlayer 起播失败，退回 Ringtone 单次播放")
        }
        return startRingtone(uri, ramp)
    }

    /** 用 Ringtone 播放（API 28+ 可循环）。 */
    private fun startRingtone(uri: Uri, ramp: Boolean): Boolean {
        val ringtone = try {
            RingtoneManager.getRingtone(appContext, uri)
        } catch (e: Exception) {
            Log.e(TAG, "获取系统铃声失败", e)
            null
        }
        if (ringtone == null) {
            Log.e(TAG, "设备没有可用的默认铃声，只能保留振动")
            return false
        }
        return try {
            // 注意：这里是 android.media.AudioAttributes，与 ExoPlayer 的 media3 版本不是同一个类
            ringtone.audioAttributes = PLATFORM_ALARM_ATTRIBUTES
            // setLooping 是 API 28 才有；低版本依赖 STREAM_ALARM 的默认行为
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ringtone.isLooping = true
            }
            if (ramp) startRingtoneRamp()
            ringtone.play()
            fallbackRingtone = ringtone
            true
        } catch (e: Exception) {
            Log.e(TAG, "播放系统铃声失败", e)
            false
        }
    }

    /**
     * API 26/27 的循环铃声兜底：MediaPlayer 用 STREAM_ALARM 通道并无限循环。
     *
     * 不用 `Ringtone` 是因为 setLooping 在 P 才加入，低版本只会响一遍。
     */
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
            if (ramp) startRingtoneRamp()
            player.start()
            fallbackLoopPlayer = player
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

    /** 取系统默认闹铃 URI；取不到再退到通知音，两者都没有才返回 null。 */
    private fun resolveDefaultRingtoneUri(): Uri? = try {
        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
    } catch (e: Exception) {
        Log.e(TAG, "读取系统铃声 URI 失败", e)
        null
    }

    /** 释放全部资源并还原被渐强改过的系统音量。可重复调用。 */
    fun stop() {
        // 先关上「全部音源失败」这扇门：onPlayerError 是 post 到主线程队列的异步回调，
        // 用户在这一拍点「关闭」时 stop() 清了 sources，排队的 tryNextSource() 仍会执行，
        // 不置位就会在已销毁的服务上重新拉起系统铃声，表现为「关了还在响」。
        notifiedFailure = true
        rampJob?.cancel()
        rampJob = null
        sources = emptyList()
        sourceIndex = 0
        currentReferer = null

        releaseExoPlayer()

        stopRingtone()

        restoreAlarmVolume()
    }

    /**
     * 停止系统铃声。
     *
     * 单独抽成方法而不是写在 stop() 的 `?.let {}` 里：lambda 的返回值会被当作表达式，
     * 末尾的 `if (x) y()` 没有 else 分支就编译不过（'if' must have both branches）。
     * 放进返回 Unit 的普通函数里就没有这个约束。
     */
    private fun stopRingtone() {
        stopLoopPlayer()
        val ringtone = fallbackRingtone
        fallbackRingtone = null
        if (ringtone == null) return
        try {
            if (ringtone.isPlaying) ringtone.stop()
        } catch (e: Exception) {
            Log.w(TAG, "停止系统铃声异常", e)
        }
    }

    /** 释放 API 26/27 的循环铃声播放器。 */
    private fun stopLoopPlayer() {
        val player = fallbackLoopPlayer
        fallbackLoopPlayer = null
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

    // ————————————————— 内部实现 —————————————————

    /**
     * 构造带 B 站请求头的数据源工厂。
     *
     * 这是「B 站铃声根本响不了」的根因修复：B 站 CDN 直链要求
     * `Referer: https://www.bilibili.com/video/<BV>`，缺了它一律 403。
     * ExoPlayer 默认的 HttpDataSource 不带任何自定义头，所以此前每一次
     * B 站音频播放都会失败并降级到系统铃声。
     */
    private fun buildMediaSourceFactory(referer: String?): MediaSource.Factory {
        val headers = BilibiliConfig.commonHeaders(null).toMutableMap()
        if (!referer.isNullOrBlank()) {
            headers["Referer"] = referer
        }
        val httpFactory = DefaultHttpDataSource.Factory()
            .setDefaultRequestProperties(headers)
            .setConnectTimeoutMs(BilibiliConfig.CONNECT_TIMEOUT_MILLIS.toInt())
            .setReadTimeoutMs(BilibiliConfig.CALL_TIMEOUT_MILLIS.toInt())
            .setAllowCrossProtocolRedirects(true)
        return DefaultMediaSourceFactory(DefaultDataSource.Factory(appContext, httpFactory))
    }

    private fun startCurrentSource(): Boolean {
        releaseExoPlayer()
        val url = sources.getOrNull(sourceIndex) ?: return false
        val referer = currentReferer
        val player = try {
            ExoPlayer.Builder(appContext)
                .setMediaSourceFactory(buildMediaSourceFactory(referer))
                .build()
                .apply {
                    setAudioAttributes(MEDIA_ALARM_ATTRIBUTES, /* handleAudioFocus = */ true)
                    // 单曲循环：B 站音频通常只有几分钟，用户贪睡前需要一直响
                    repeatMode = Player.REPEAT_MODE_ONE
                    volume = if (volumeRamp) 0f else 1f
                }
        } catch (e: Exception) {
            Log.e(TAG, "创建 ExoPlayer 失败", e)
            return false
        }
        player.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                // URL 过期是最常见原因（B 站直链带签名有效期）。回调发生在播放器线程上，
                // 直接在里面 release/换源会有重入风险，统一 post 到主线程队列末尾处理。
                Log.e(TAG, "音频播放失败 index=$sourceIndex url=${url.take(64)}", error)
                mainHandler.post { tryNextSource() }
            }
        })
        return try {
            player.setMediaItem(MediaItem.fromUri(url))
            player.prepare()
            player.playWhenReady = true
            exoPlayer = player
            if (volumeRamp) startExoRamp(player)
            true
        } catch (e: Exception) {
            Log.e(TAG, "设置音频源失败", e)
            player.release()
            false
        }
    }

    /** 换下一个备用直链；全部用完才通知调用方降级。 */
    private fun tryNextSource() {
        if (sourceIndex + 1 < sources.size) {
            sourceIndex += 1
            Log.w(TAG, "切换到备用音源 index=$sourceIndex")
            if (startCurrentSource()) return
        }
        if (notifiedFailure) return
        notifiedFailure = true
        onAllSourcesFailed?.invoke()
    }

    private fun releaseExoPlayer() {
        exoPlayer?.let { player ->
            try {
                player.stop()
                player.release()
            } catch (e: Exception) {
                Log.w(TAG, "释放旧 ExoPlayer 异常", e)
            }
        }
        exoPlayer = null
    }

    private fun startExoRamp(player: ExoPlayer) {
        rampJob = scope.launch {
            repeat(RAMP_STEPS) { step ->
                delay(RAMP_STEP_DELAY_MS)
                try {
                    player.volume = ((step + 1).toFloat() / RAMP_STEPS).coerceIn(0f, 1f)
                } catch (e: Exception) {
                    // 播放器已释放属于正常竞态（用户提前关闭），记一条即可
                    Log.w(TAG, "渐强设置音量失败，停止渐强", e)
                    return@launch
                }
            }
        }
    }

    private fun startRingtoneRamp() {
        val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (audioManager == null) {
            Log.w(TAG, "取不到 AudioManager，系统铃声不做渐强")
            return
        }
        val maxVolume = try {
            audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM)
        } catch (e: Exception) {
            Log.w(TAG, "读取闹钟最大音量失败", e)
            return
        }
        if (maxVolume <= 0) return
        val original = try {
            audioManager.getStreamVolume(AudioManager.STREAM_ALARM)
        } catch (e: Exception) {
            Log.w(TAG, "读取当前闹钟音量失败", e)
            return
        }
        savedAlarmVolume = original
        rampJob = scope.launch {
            repeat(RAMP_STEPS) { step ->
                val target = (maxVolume * (step + 1).toFloat() / RAMP_STEPS).toInt()
                try {
                    // flag = 0：不弹系统音量条，避免响铃时锁屏上突然出现 UI
                    audioManager.setStreamVolume(
                        AudioManager.STREAM_ALARM,
                        target.coerceIn(0, maxVolume),
                        0,
                    )
                } catch (e: Exception) {
                    Log.w(TAG, "系统铃声渐强失败，停止渐强", e)
                    return@launch
                }
                delay(RAMP_STEP_DELAY_MS)
            }
        }
    }

    private fun restoreAlarmVolume() {
        val original = savedAlarmVolume ?: return
        savedAlarmVolume = null
        val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        try {
            audioManager.setStreamVolume(AudioManager.STREAM_ALARM, original, 0)
        } catch (e: Exception) {
            Log.w(TAG, "还原闹钟音量失败", e)
        }
    }

    private companion object {
        const val TAG = "AlarmAudioPlayer"

        /** 渐强总时长约 20 秒：太短会突然吓醒，太长会让人以为没响。 */
        const val RAMP_STEPS = 40
        const val RAMP_STEP_DELAY_MS = 500L

        /** ExoPlayer 用的 media3 音频属性。 */
        val MEDIA_ALARM_ATTRIBUTES: AudioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_ALARM)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        /** Ringtone 用的平台音频属性（与上面的 media3 类同名但不同类）。 */
        val PLATFORM_ALARM_ATTRIBUTES: PlatformAudioAttributes = PlatformAudioAttributes.Builder()
            .setUsage(PlatformAudioAttributes.USAGE_ALARM)
            .setContentType(PlatformAudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
    }
}
