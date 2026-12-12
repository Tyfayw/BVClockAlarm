// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.bilibili

import android.content.Context
import com.tyfayw.bvclockalarm.R
import com.tyfayw.bvclockalarm.core.ApiResult
import com.tyfayw.bvclockalarm.core.ErrorCode

/**
 * B 站接口配置的集中管理点。
 *
 * 所有接口地址、请求头、参数都在这里，接口变动时**只改这一个文件**。
 * 不引入任何第三方 B 站 SDK，全部走公开 Web API。
 *
 * 说明：部分高清晰度/高音质（如 Dolby、Hi-Res）需要登录 Cookie 才能拿到，
 * 本 App 默认只请求**免登录可用的音频流**（DASH 的 30216/30232/30280 档位）。
 * 若后续要支持登录态，只需在此追加 [buildCookieHeader] 的返回值。
 */
object BilibiliConfig {

    /** 视频信息接口：返回标题、cid、封面、时长。 */
    const val VIDEO_INFO_URL = "https://api.bilibili.com/x/web-interface/view"

    /** 播放地址接口：返回 DASH 音频流。 */
    const val PLAY_URL_API = "https://api.bilibili.com/x/player/playurl"

    /** 短链展开探测入口（只用于获取重定向，不解析内容）。 */
    const val SHORT_LINK_HOST = "https://b23.tv/"

    /**
     * 移动端 UA。B 站对无 UA 请求会返回 -412 风控，
     * 使用桌面 UA 更容易拿到完整 DASH 数据。
     */
    const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

    /** 必须带 Referer，否则 CDN 直链会 403。 */
    fun refererFor(bvId: String): String = "https://www.bilibili.com/video/$bvId"

    /** 通用请求头。 */
    fun commonHeaders(bvId: String? = null): Map<String, String> = buildMap {
        put("User-Agent", USER_AGENT)
        put("Accept", "application/json, text/plain, */*")
        put("Accept-Language", "zh-CN,zh;q=0.9")
        bvId?.let { put("Referer", refererFor(it)) }
    }

    /** 播放地址接口的固定查询参数。fnval=4048 表示请求 DASH（含音频流）。 */
    fun playUrlParams(bvId: String, cid: Long): Map<String, String> = mapOf(
        "bvid" to bvId,
        "cid" to cid.toString(),
        "qn" to "64",
        "fnval" to "4048",
        "fnver" to "0",
        "fourk" to "0",
        "platform" to "pc",
    )

    /** 网络超时（毫秒）：解析环节不能拖太久，响铃场景有 10 秒预算。 */
    const val CONNECT_TIMEOUT_MILLIS = 8_000L
    const val READ_TIMEOUT_MILLIS = 10_000L

    /** 单个请求的重试次数（仅对可重试错误生效）。 */
    const val MAX_RETRY_COUNT = 2

    /** 重试退避基数（毫秒），第 n 次重试等待 base * 2^(n-1)。 */
    const val RETRY_BACKOFF_MILLIS = 400L

    /**
     * B 站业务码 → 用户可读提示。
     *
     * @param code 接口返回的 code 字段
     * @param fallbackMessage 接口自带 message，作为兜底
     */
    fun messageForCode(context: Context, code: Int, fallbackMessage: String?): String = when (code) {
        -404 -> context.getString(R.string.error_bv_not_found)
        -403 -> context.getString(R.string.error_bv_forbidden)
        -412 -> context.getString(R.string.error_bv_risk_control)
        -101 -> context.getString(R.string.error_bv_need_login)
        0 -> context.getString(R.string.error_unknown)
        else -> fallbackMessage?.takeIf { it.isNotBlank() }
            ?: context.getString(R.string.error_unknown)
    }

    /** 把业务码映射为统一错误码，便于 UI 侧区分处理。 */
    fun errorCodeOf(code: Int): Int = when (code) {
        -404 -> ErrorCode.VIDEO_NOT_FOUND
        else -> code
    }

    /** 便捷构造：把 B 站业务失败包装成统一错误结果。 */
    fun <T> businessError(
        context: Context,
        code: Int,
        fallbackMessage: String?,
    ): ApiResult<T> = ApiResult.Error(
        code = errorCodeOf(code),
        userMessage = messageForCode(context, code, fallbackMessage),
    )
}
