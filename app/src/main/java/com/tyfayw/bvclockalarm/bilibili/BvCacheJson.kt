// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.bilibili

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 缓存用的 JSON DTO 与领域模型之间的映射。
 *
 * 为什么不让 [CachedBvAudio] / [BvVideoInfo] / [BvAudioSource] 直接加 `@Serializable`：
 * 那些是**对外契约**，属性改名或加字段会同时影响 UI 与缓存反序列化；
 * 单独定义一套 DTO 后，磁盘上的 JSON 结构可以独立演进，
 * 老版本写下的缓存即使字段变了也能通过默认值平滑读出（见各字段的 `= ...` 默认值）。
 */
@Serializable
internal data class CachedAudioDto(
    @SerialName("bvId") val bvId: String,
    @SerialName("cid") val cid: Long,
    @SerialName("title") val title: String = "",
    @SerialName("coverUrl") val coverUrl: String? = null,
    @SerialName("durationMillis") val durationMillis: Long = 0L,
    @SerialName("ownerName") val ownerName: String? = null,
    @SerialName("url") val url: String = "",
    @SerialName("backupUrls") val backupUrls: List<String> = emptyList(),
    @SerialName("expireAtMillis") val expireAtMillis: Long = 0L,
    @SerialName("bandwidth") val bandwidth: Int = 0,
    @SerialName("mimeType") val mimeType: String = BvAudioSource.MIME_AUDIO_MP4,
    @SerialName("cachedAtMillis") val cachedAtMillis: Long = 0L,
)

/** 领域模型 → DTO。扁平化存储：一条缓存就是一个对象，读的时候不必拆两层。 */
internal fun CachedBvAudio.toDto(): CachedAudioDto = CachedAudioDto(
    bvId = bvId,
    cid = videoInfo.cid,
    title = videoInfo.title,
    coverUrl = videoInfo.coverUrl,
    durationMillis = videoInfo.durationMillis,
    ownerName = videoInfo.ownerName,
    url = audioSource.url,
    backupUrls = audioSource.backupUrls,
    expireAtMillis = audioSource.expireAtMillis,
    bandwidth = audioSource.bandwidth,
    mimeType = audioSource.mimeType,
    cachedAtMillis = cachedAtMillis,
)

/**
 * DTO → 领域模型。
 *
 * 注意：这里不做「是否过期」判断 —— 过期策略属于领域层，
 * 由 [CachedBvAudio.isUsableAt] 决定，避免两处各写一套阈值。
 */
internal fun CachedAudioDto.toModel(): CachedBvAudio = CachedBvAudio(
    bvId = bvId,
    videoInfo = BvVideoInfo(
        bvId = bvId,
        cid = cid,
        title = title,
        coverUrl = coverUrl,
        durationMillis = durationMillis,
        ownerName = ownerName,
    ),
    audioSource = BvAudioSource(
        url = url,
        backupUrls = backupUrls,
        expireAtMillis = expireAtMillis,
        bandwidth = bandwidth,
        mimeType = mimeType.ifBlank { BvAudioSource.MIME_AUDIO_MP4 },
    ),
    cachedAtMillis = cachedAtMillis,
)

/** 缓存条目在结构上是否可用：没有直链或没有 cid 的记录直接丢弃重新解析。 */
internal fun CachedAudioDto.isStructurallyValid(): Boolean =
    bvId.isNotBlank() && url.isNotBlank() && cid > 0L && expireAtMillis > 0L
