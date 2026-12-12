// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.bilibili

import com.tyfayw.bvclockalarm.core.ApiResult

/**
 * 音频解析结果缓存契约。
 *
 * 目的：避免每次响铃都重新请求 B 站接口（既慢又容易触发风控）。
 * 缓存条目带过期时间，过期后自动重新解析一次，见 [getOrResolve]。
 *
 * 存储用 DataStore(Preferences) + JSON 序列化，条目极少、无需 Room。
 */
interface BvAudioCache {

    /**
     * 读取缓存的音频源。
     *
     * @return 未缓存或已过期时返回 null
     */
    suspend fun get(bvId: String): CachedBvAudio?

    /** 写入/覆盖缓存。 */
    suspend fun put(entry: CachedBvAudio)

    /** 清除某个视频的缓存。 */
    suspend fun remove(bvId: String)

    /**
     * 优先返回可用缓存，否则调用 [resolve] 重新解析并写入缓存。
     *
     * 响铃链路的核心方法：
     * 1. 缓存命中且未过期 → 直接返回；
     * 2. 未命中/过期 → 重新解析一次；
     * 3. 解析失败 → 把失败原因原样透传（调用方据此降级到系统铃声）。
     */
    suspend fun getOrResolve(
        bvId: String,
        resolve: suspend (String) -> ApiResult<PlayableAudio>,
    ): ApiResult<PlayableAudio>
}

/** 一条缓存记录。 */
data class CachedBvAudio(
    val bvId: String,
    val videoInfo: BvVideoInfo,
    val audioSource: BvAudioSource,
    /** 写入时间戳，用于统计与调试 */
    val cachedAtMillis: Long = System.currentTimeMillis(),
) {
    /** 在给定时刻是否仍可用。 */
    fun isUsableAt(nowMillis: Long): Boolean = audioSource.isUsableAt(nowMillis)
}
