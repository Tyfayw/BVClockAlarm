// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.bilibili

import android.util.Log
import com.tyfayw.bvclockalarm.core.ApiResult
import com.tyfayw.bvclockalarm.core.ErrorCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.io.InterruptedIOException

/**
 * 短链展开：手动跟随 302，取出 b23.tv 短链的最终地址。
 *
 * 为什么不用 OkHttp 的自动重定向：b23.tv 会 302 到 `bilibili.com/video/BVxxx`，
 * 但中间可能夹跳转页；手动跟随可以限制最大跳数，并且只读 `Location` 头、
 * 不下载页面正文 —— 展开短链不该消耗用户的流量。
 *
 * 独立于 [BilibiliApiClient] 的原因：那一边负责「带重试的 JSON 接口调用」，
 * 这边只做一次性的重定向跟随，两者的重试语义、错误文案都不同，
 * 混在一个类里会让「哪个方法带重试」变得难以判断。
 */
internal class BilibiliRedirectFollower(client: OkHttpClient) {

    /**
     * 关闭自动重定向的客户端副本。
     *
     * 复用了调用方的连接池与超时配置，只把两个 followRedirect 开关关掉，
     * 这样短链请求的预算与其他接口保持一致。
     */
    private val noRedirectClient: OkHttpClient = client.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    /**
     * 跟随重定向直到没有 `Location` 头，返回最终地址。
     *
     * @return 最终 URL；入参不是合法 URL、超时或网络失败时返回已本地化的错误
     */
    suspend fun follow(url: String): ApiResult<String> = withContext(Dispatchers.IO) {
        var current: HttpUrl = url.toHttpUrlOrNull()
            ?: return@withContext ApiResult.Error(
                code = ErrorCode.INVALID_INPUT,
                userMessage = BiliMessages.shortLinkFailed(),
            )

        // 限深：短链正常 1~2 跳，超过即视为异常，同时防止死循环
        repeat(MAX_REDIRECT_HOPS) {
            val request = Request.Builder()
                .url(current)
                .get()
                .apply {
                    BilibiliConfig.commonHeaders(null).forEach { (name, value) ->
                        header(name, value)
                    }
                }
                .build()

            val location = try {
                noRedirectClient.newCall(request).execute().use { response: Response ->
                    response.header("Location")
                }
            } catch (timeout: InterruptedIOException) {
                // callTimeout 到点抛的是 InterruptedIOException（OkHttp 的 "timeout"），
                // 不是 SocketTimeoutException；只捕后者会把超时误报成「网络不可用」。
                Log.w(TAG, "短链跟随超时: $current", timeout)
                return@withContext ApiResult.Error(
                    code = ErrorCode.TIMEOUT,
                    userMessage = BiliMessages.shortLinkFailed(),
                    cause = timeout,
                )
            } catch (io: IOException) {
                Log.w(TAG, "短链跟随失败: $current", io)
                return@withContext ApiResult.Error(
                    code = ErrorCode.NO_NETWORK,
                    userMessage = BiliMessages.shortLinkFailed(),
                    cause = io,
                )
            }

            // 没有 Location 时说明已到落点：当前地址就是最终页。
            // Location 允许是**相对路径**（如 `/video/BV1xx411c7mD`），
            // 直接 toHttpUrlOrNull() 会得到 null，于是把仍然是 b23.tv 的短链当成落点返回，
            // 上层从中提取不到 BV 号，报「短链展开失败」。用当前地址做基准解析，两种形态都能处理。
            if (location.isNullOrBlank()) {
                return@withContext ApiResult.Success(current.toString())
            }
            val next = current.resolve(location)
            if (next == null) {
                return@withContext ApiResult.Success(current.toString())
            }
            current = next
        }
        // 跳数用完：把最后地址交回，由调用方从中提取 BV 号
        ApiResult.Success(current.toString())
    }

    private companion object {
        private const val TAG = "BilibiliRedirect"

        /** 短链最多跟随跳数，超过即视为异常（防止被异常链拖住）。 */
        private const val MAX_REDIRECT_HOPS = 5
    }
}
