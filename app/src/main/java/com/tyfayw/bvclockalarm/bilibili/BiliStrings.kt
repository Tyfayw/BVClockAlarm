// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.bilibili

import android.content.Context
import com.tyfayw.bvclockalarm.R
import com.tyfayw.bvclockalarm.core.ApiResult
import com.tyfayw.bvclockalarm.core.ErrorCode

/**
 * 进程级 Application Context 存放点。
 *
 * 为什么需要它：DefaultAppContainer 里按无参形式构造 `BilibiliApiClient()`，
 * 而错误文案必须读 strings.xml（[BilibiliConfig.messageForCode] 需要 Context）。
 * 因此 [BvResolverImpl] 在构造时把 Application Context 注入这里，
 * 客户端在自身没有 Context 时回退到这里取文案。
 * 只保存 applicationContext，不会造成 Activity 泄漏。
 */
internal object BiliAppContext {

    @Volatile
    private var appContext: Context? = null

    /**
     * 兜底文案在安装时就从 strings.xml 取好缓存下来。
     *
     * 为什么不把它写成 Kotlin 常量：本工程要求所有用户可见文案集中在 strings.xml，
     * 而兜底文案在没有 Context 时也要能取到值，只能提前读进内存。
     */
    @Volatile
    private var fallbackMessage: String = ""

    fun install(context: Context) {
        val application = context.applicationContext
        appContext = application
        fallbackMessage = application.getString(R.string.error_no_network)
    }

    fun current(): Context? = appContext

    /** 未注入 Context 时唯一的可用文案来源；注入前调用会得到空串。 */
    fun fallbackMessage(): String = fallbackMessage
}

/**
 * 面向用户的错误文案工厂。
 *
 * 所有文案都来自 strings.xml 中已有的 error_* / edit_bv_* key，
 * 这里集中一处，避免各实现文件里散落硬编码中文。
 */
internal object BiliMessages {

    /**
     * 兜底文案：仅当 Context 完全没有被注入（正常链路不会发生）时使用，
     * 目的是保证 ApiResult.Error 的 userMessage 永不为空串。
     * 文案本身来自 strings.xml，在 [BiliAppContext.install] 时读入内存。
     */
    private fun noContextFallback(): String =
        BiliAppContext.fallbackMessage().ifBlank { "-" }

    /**
     * 实测得到的「视频不可用」业务码集合（2024 年实测）：
     * 62002 = 稿件不可见，62004/62012 = 稿件审核中/私密，-404 = 播放器侧找不到。
     * 放在这里而不是 [BilibiliConfig]：契约文件不改签名，且这些码是 bilibili 层
     * 的适配知识，随接口变化时只动本文件。
     */
    private val VIDEO_GONE_CODES = setOf(62002, 62004, 62012)

    private fun text(resId: Int, vararg args: Any): String =
        BiliAppContext.current()?.getString(resId, *args) ?: noContextFallback()

    fun noNetwork(): String = text(R.string.error_no_network)

    fun timeout(): String = text(R.string.error_timeout)

    fun server(httpStatus: Int): String = text(R.string.error_server, httpStatus)

    fun parse(): String = text(R.string.error_parse)

    fun unknown(detail: String?): String =
        text(R.string.error_unknown, detail.orEmpty().ifBlank { "-" })

    fun shortLinkFailed(): String = text(R.string.error_short_link_failed)

    fun audioUnavailable(): String = text(R.string.error_audio_unavailable)

    fun videoNotFound(): String = text(R.string.error_video_not_found)

    fun invalidBvId(): String = text(R.string.edit_bv_invalid_format_error)

    /**
     * 把 B 站业务码（code != 0）转成统一的错误结果。
     *
     * 映射规则全部复用 [BilibiliConfig.businessError]，避免两处维护同一张错误码表；
     * 接口自带的 message 只在未知错误码时作为兜底展示。
     */
    fun businessError(code: Int, fallbackMessage: String?): ApiResult.Error {
        // 实测补充：view 接口对「稿件不可见/不存在」返回的是 62002 等正数码（不是 -404），
        // 与 playurl 的 -404 不一致。这些码语义上等同于「视频找不到」，
        // 先在此归一，避免把接口原文「啥都木有/稿件不可见」直接抛给用户。
        if (code in VIDEO_GONE_CODES) {
            return ApiResult.Error(
                code = ErrorCode.VIDEO_NOT_FOUND,
                userMessage = videoNotFound(),
            )
        }

        val context = BiliAppContext.current()
        if (context == null) {
            // 极端兜底：宁可给出接口自带 message，也不要让 userMessage 变成空串
            return ApiResult.Error(
                code = BilibiliConfig.errorCodeOf(code),
                userMessage = fallbackMessage?.takeIf { it.isNotBlank() } ?: noContextFallback(),
            )
        }
        // 语义上一旦走到这里必然是失败，用 requireNotNull 之外的显式分支表达更直观
        val mapped = BilibiliConfig.businessError<Unit>(context, code, fallbackMessage)
        return if (mapped is ApiResult.Error) {
            mapped
        } else {
            ApiResult.Error(
                code = BilibiliConfig.errorCodeOf(code),
                userMessage = BilibiliConfig.messageForCode(context, code, fallbackMessage),
            )
        }
    }
}
