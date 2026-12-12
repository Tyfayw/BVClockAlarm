// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.core

/**
 * 全工程统一的调用结果封装。
 *
 * 网络层、数据库层、解析层都只返回这两种分支，UI 层用 `when` 穷尽消费，
 * 避免到处写 try/catch，也杜绝空 catch。
 */
sealed interface ApiResult<out T> {

    data class Success<T>(val data: T) : ApiResult<T>

    /**
     * @param code 平台/业务错误码，无具体码时用 [ErrorCode] 中的通用值
     * @param userMessage 已本地化、可直接展示给用户的中文说明
     * @param cause 原始异常，仅用于日志排查，不展示给用户
     */
    data class Error(
        val code: Int,
        val userMessage: String,
        val cause: Throwable? = null,
    ) : ApiResult<Nothing>
}

/** 与具体平台无关的错误码，用于 UI 侧区分处理策略。 */
object ErrorCode {
    const val NO_NETWORK = -1000
    const val TIMEOUT = -1001
    const val SERVER = -1002
    const val PARSE = -1003
    const val UNKNOWN = -1004
    const val INVALID_INPUT = -1005

    /** B 站业务错误码：视频不存在或已被删除。 */
    const val VIDEO_NOT_FOUND = -404
}

/** 便捷取值：成功时返回数据，否则返回 null。 */
fun <T> ApiResult<T>.dataOrNull(): T? = when (this) {
    is ApiResult.Success -> data
    is ApiResult.Error -> null
}

/** 便捷取值：成功时返回数据，否则抛出携带用户文案的异常（仅限非 UI 层内部使用）。 */
fun <T> ApiResult<T>.requireData(): T = when (this) {
    is ApiResult.Success -> data
    is ApiResult.Error -> throw IllegalStateException(userMessage)
}

/** 结果变换，保持错误分支原样透传。 */
inline fun <T, R> ApiResult<T>.map(transform: (T) -> R): ApiResult<R> = when (this) {
    is ApiResult.Success -> ApiResult.Success(transform(data))
    is ApiResult.Error -> this
}
