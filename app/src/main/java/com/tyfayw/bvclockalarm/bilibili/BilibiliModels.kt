// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.bilibili

/**
 * 视频基础信息，成功解析 BV 号后回显给用户。
 */
data class BvVideoInfo(
    val bvId: String,
    val cid: Long,
    val title: String,
    val coverUrl: String?,
    val durationMillis: Long,
    /** 版权/分区等辅助信息，可为空 */
    val ownerName: String? = null,
)

/**
 * 一条可直接交给 ExoPlayer 的音频流。
 *
 * 注意 [url] 是**有时效的 CDN 直链**，过期后必须重新解析。
 */
data class BvAudioSource(
    val url: String,
    /** 备用直链，主链路失败时依次尝试 */
    val backupUrls: List<String> = emptyList(),
    /** 过期时间戳（毫秒），优先取 URL 中的 deadline 参数 */
    val expireAtMillis: Long,
    /** 码率，用于挑选音质 */
    val bandwidth: Int = 0,
    /** MIME 类型，如 audio/mp4 */
    val mimeType: String = MIME_AUDIO_MP4,
) {
    /** 在给定时刻是否仍然可用（预留 2 分钟安全边界）。 */
    fun isUsableAt(nowMillis: Long): Boolean = nowMillis < expireAtMillis - EXPIRE_SAFETY_MILLIS

    companion object {
        const val MIME_AUDIO_MP4 = "audio/mp4"

        /** 提前 2 分钟视为过期，避免播放中途断流。 */
        const val EXPIRE_SAFETY_MILLIS = 2 * 60 * 1000L

        /** 无法从 URL 解析出 deadline 时的保守有效期。 */
        const val FALLBACK_TTL_MILLIS = 2 * 60 * 60 * 1000L
    }
}
