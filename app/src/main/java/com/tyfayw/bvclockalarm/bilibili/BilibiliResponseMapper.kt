// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.bilibili

import android.util.Log
import com.tyfayw.bvclockalarm.core.ApiResult
import com.tyfayw.bvclockalarm.core.ErrorCode
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * B 站 JSON 响应 → 领域模型的唯一映射点。
 *
 * 为什么单独一个文件：接口字段名在不同时期/不同接口间会漂移（`baseUrl` 与 `base_url`、
 * `cid` 在 data 顶层还是 pages[0] 里），把所有「结构假设」集中在此，
 * 将来接口变了只需要改这个文件，并且这些假设都要写进 README 风险提示。
 */
internal object BilibiliResponseMapper {

    private const val TAG = "BiliResponseMapper"

    /** 优先取 DASH 音频的 MIME 常量，接口未给时按 DASH 音频默认值处理。 */
    private const val DEFAULT_MIME = BvAudioSource.MIME_AUDIO_MP4

    /**
     * 解析 `/x/web-interface/view` 的响应体。
     *
     * cid 有两条来源，真实接口**两种都可能出现**：
     * 1. `data.cid`（单 P 视图，最常见）；
     * 2. `data.pages[0].cid`（分 P 视图，多 P 视频时更可靠）。
     * 两者都取不到就属于致命错误 —— 没有 cid 根本没法定向音频流。
     */
    fun mapVideoInfo(root: JsonObject, fallbackBvId: String): ApiResult<BvVideoInfo> {
        val data = root.objectOrNull("data")
            ?: return videoNotFound()

        val cid = data.longOrNull("cid") ?: firstPageCid(data)
        if (cid == null || cid <= 0L) {
            // 无 cid：多半是视频已删除/受限，接口仍返回 200 + code=0 的空壳
            Log.w(TAG, "响应中缺少 cid，bvid=$fallbackBvId")
            return videoNotFound()
        }

        val title = data.stringOrNull("title").orEmpty().ifBlank { fallbackBvId }
        val durationMillis = (data.longOrNull("duration") ?: 0L) * 1000L
        val cover = data.stringOrNull("pic")?.takeIf { it.isNotBlank() }
        val owner = data.objectOrNull("owner")?.stringOrNull("name")

        return ApiResult.Success(
            BvVideoInfo(
                bvId = data.stringOrNull("bvid") ?: fallbackBvId,
                cid = cid,
                title = title,
                coverUrl = cover,
                durationMillis = durationMillis,
                ownerName = owner?.takeIf { it.isNotBlank() },
            ),
        )
    }

    /**
     * 解析 `/x/player/playurl` 的响应体，挑出可用音频流。
     *
     * 挑选策略：`data.dash.audio[]` 里取 **bandwidth 最大** 的一条作为主音质；
     * 其余条目（通常是 30216/30232/30280 三档）的直链全部并入 backupUrls，
     * 这样主链被 CDN 拒绝时播放器可以立刻换档，而不是整个铃声失效。
     */
    fun mapAudioSource(root: JsonObject, nowMillis: Long): ApiResult<BvAudioSource> {
        val data = root.objectOrNull("data")
            ?: return audioUnavailable()

        val dash = data.objectOrNull("dash")
            ?: return audioUnavailable()

        val audioArray = dash["audio"] as? JsonArray
        if (audioArray == null || audioArray.isEmpty()) {
            // 常见于：视频需要登录、地区限制，或 fnval 未生效返回了 durl 而非 dash
            Log.w(TAG, "dash.audio 为空或缺失")
            return audioUnavailable()
        }

        val candidates = audioArray.mapNotNull { element -> readAudioEntry(element as? JsonObject) }
        val best = candidates.maxByOrNull { it.bandwidth }
        if (best == null || best.url.isBlank()) {
            return audioUnavailable()
        }

        // 备用直链：其它档位的主备地址，去重后排除主地址本身；顺序保持接口原文顺序
        val backups = buildList {
            candidates.forEach { entry ->
                if (entry.url != best.url) add(entry.url)
                addAll(entry.backupUrls.filter { it != best.url })
            }
        }.distinct()

        val expireAt = expireAtFromUrl(best.url)
            ?: expireAtFromUrl(best.backupUrls.firstOrNull())
            // 拿不到 deadline 时用保守 TTL：宁可早点重新解析，也不要播放中途 403
            ?: (nowMillis + BvAudioSource.FALLBACK_TTL_MILLIS)

        return ApiResult.Success(
            BvAudioSource(
                url = best.url,
                backupUrls = backups,
                expireAtMillis = expireAt,
                bandwidth = best.bandwidth,
                mimeType = best.mimeType.ifBlank { DEFAULT_MIME },
            ),
        )
    }

    // ------------------------------------------------------------------
    // 内部工具
    // ------------------------------------------------------------------

    /** 一条音频候选：主地址 + 备用地址 + 码率 + MIME。 */
    private data class AudioEntry(
        val url: String,
        val backupUrls: List<String>,
        val bandwidth: Int,
        val mimeType: String,
    )

    private fun readAudioEntry(json: JsonObject?): AudioEntry? {
        if (json == null) return null
        // 字段名两种写法都要兼容：近期接口是 baseUrl/backupUrl，早期与文档示例是 base_url/backup_url
        val url = json.stringOrNull("baseUrl")
            ?: json.stringOrNull("base_url")
            ?: return null
        if (url.isBlank()) return null

        val backups = readStringList(json, "backupUrl") + readStringList(json, "backup_url")
        val bandwidth = json.intOrNull("bandwidth") ?: 0
        val mime = json.stringOrNull("mimeType")
            ?: json.stringOrNull("mime_type")
            ?: DEFAULT_MIME

        return AudioEntry(
            url = url,
            backupUrls = backups.filter { it.isNotBlank() }.distinct(),
            bandwidth = bandwidth,
            mimeType = mime,
        )
    }

    /** 读取数组字段里的字符串元素（backupUrl 可能缺失、也可能是 null）。 */
    private fun readStringList(json: JsonObject, key: String): List<String> {
        val array = json[key] as? JsonArray ?: return emptyList()
        return array.mapNotNull { element ->
            (element as? JsonPrimitive)?.takeIf { it.isString }?.content
        }
    }

    /** 多 P 视频时 cid 只在 pages[0] 里；取第一页。 */
    private fun firstPageCid(data: JsonObject): Long? {
        val pages = data["pages"] as? JsonArray ?: return null
        val first = pages.firstOrNull() as? JsonObject ?: return null
        return first.longOrNull("cid")
    }

    /**
     * 从 CDN 直链的 `deadline` 查询参数解析过期时间（秒级时间戳）。
     *
     * 这是比 `dash.duration` 更可靠的依据：duration 是视频时长，不是链路有效期。
     * URL 不含 deadline（部分代理/CDN 会去掉）时返回 null，由调用方用保守 TTL 兜底。
     */
    private fun expireAtFromUrl(url: String?): Long? {
        if (url.isNullOrBlank()) return null
        val parsed = url.toHttpUrlOrNull() ?: return null
        val deadline = parsed.queryParameter("deadline")?.trim()?.toLongOrNull() ?: return null
        if (deadline <= 0L) return null
        // B 站 deadline 是 10 位秒级时间戳；若误给毫秒级则直接采用，避免二次换算出错
        return if (deadline < 100_000_000_000L) deadline * 1000L else deadline
    }

    private fun <T> audioUnavailable(): ApiResult<T> = ApiResult.Error(
        code = ErrorCode.SERVER,
        userMessage = BiliMessages.audioUnavailable(),
    )

    private fun <T> videoNotFound(): ApiResult<T> = ApiResult.Error(
        code = ErrorCode.VIDEO_NOT_FOUND,
        userMessage = BiliMessages.videoNotFound(),
    )
}
