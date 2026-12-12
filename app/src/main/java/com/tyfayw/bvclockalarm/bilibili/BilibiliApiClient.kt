// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.bilibili

import android.util.Log
import com.tyfayw.bvclockalarm.core.ApiResult
import com.tyfayw.bvclockalarm.core.ErrorCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.io.InterruptedIOException
import java.util.concurrent.TimeUnit

/**
 * B 站 Web API 的极薄 OkHttp 封装。
 *
 * 为什么单独抽一层：
 * 1. 超时/重试/Header 只在这里出现一次，解析层只关心 JSON 结构；
 * 2. 重试只对「网络抖动」有意义 —— 业务码失败（视频不存在、需要登录）重试也只会得到同样结果，
 *    所以业务错误绝不重试，避免无意义地放大请求量、触发风控；
 * 3. 所有异常在这里收敛成 [ApiResult.Error]，上层无需 try/catch。
 *
 * 构造保持无参，是为了配合 DefaultAppContainer 现有的 `BilibiliApiClient()` 写法；
 * 错误文案所需的 Context 通过 [BiliAppContext] 由 [BvResolverImpl] 注入。
 */
class BilibiliApiClient(
    /** 允许注入自定义客户端（测试/调试）；为 null 时用默认 lazy 实例。 */
    providedClient: OkHttpClient? = null,
) {

    /**
     * 实际使用的客户端。
     *
     * 用独立参数名 + 属性兜底，而不是「构造函数默认参数 = companion 属性」：
     * 默认参数在构造器作用域求值，引用 companion 里的非 const 成员容易产生解析歧义。
     */
    private val client: OkHttpClient = providedClient ?: defaultClient

    private val json = Json {
        // 接口字段会新增/改名，未知字段必须忽略，否则一有变更就整个解析失败
        ignoreUnknownKeys = true
        isLenient = true
    }

    /** 关闭自动重定向的副本，只用于短链展开。 */
    private val noRedirectClient: OkHttpClient by lazy {
        client.newBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }

    /**
     * 发起一次 GET，返回**整个**响应体的 JSON 对象。
     *
     * 之所以不返回泛型 `data`：各接口的 data 结构差异很大，
     * 由调用方按需取字段，接口结构的假设只集中在解析层一处。
     *
     * @param url 接口地址（https 绝对地址）
     * @param params 查询参数，会做 URL 编码
     * @param bvId 用于 Referer；为 null 时只带 UA
     * @return 成功时携带整个响应体；失败时为已本地化的错误
     */
    suspend fun getJson(
        url: String,
        params: Map<String, String>,
        bvId: String?,
    ): ApiResult<JsonObject> = withContext(Dispatchers.IO) {
        val requestUrl = buildUrl(url, params)
            ?: return@withContext ApiResult.Error(
                code = ErrorCode.INVALID_INPUT,
                userMessage = BiliMessages.unknown("invalid url: $url"),
            )

        val totalAttempts = BilibiliConfig.MAX_RETRY_COUNT + 1
        var lastRetryable: ApiResult.Error? = null
        // 重试必须受总时长约束：单次超时只管一次调用，叠加 MAX_RETRY_COUNT 后
        // 总耗时没有上限（最坏 (8s 连接 + 10s 读) × 3 + 退避），响铃场景会一直卡在「准备中」。
        // 这里给整个重试链一个截止时刻，超出就不再发起新的尝试。
        val retryDeadline = System.currentTimeMillis() + BilibiliConfig.RETRY_DEADLINE_MILLIS

        for (attempt in 0 until totalAttempts) {
            // 用户已关闭响铃时协程会被取消；阻塞式的 execute() 感知不到取消，
            // 没有这行就会在已取消的情况下继续把剩下的重试打完（最多再等十几秒）。
            currentCoroutineContext().ensureActive()
            if (attempt > 0) {
                val wait = backoffMillisFor(attempt)
                if (System.currentTimeMillis() + wait >= retryDeadline) {
                    // 没时间再等一轮退避了：保留已有结论，不再发起注定超预算的请求
                    break
                }
                // 退避：给 CDN/风控恢复时间，避免连打触发 -412
                delay(wait)
            }
            val request = Request.Builder()
                .url(requestUrl)
                .get()
                .apply {
                    BilibiliConfig.commonHeaders(bvId).forEach { (name, value) ->
                        header(name, value)
                    }
                }
                .build()

            when (val outcome = executeOnce(request)) {
                is Outcome.Parsed -> return@withContext outcome.result
                is Outcome.Retryable -> lastRetryable = outcome.error
                // 业务错误 / 结构错误：重试没有意义，立即返回
                is Outcome.Fatal -> return@withContext outcome.error
            }
        }

        // 每次尝试都可重试且全部失败，返回最后一次的准确原因
        lastRetryable ?: ApiResult.Error(
            code = ErrorCode.UNKNOWN,
            userMessage = BiliMessages.unknown("retry exhausted"),
        )
    }

    /**
     * 手动跟随重定向，拿到短链的最终落点。
     *
     * 为什么不用 OkHttp 的自动重定向：b23.tv 会 302 到 `bilibili.com/video/BVxxx`，
     * 但中间可能夹跳转页；手动跟随可以限制最大跳数并只取 Location，不下载页面正文。
     *
     * @return 最终 URL；失败时统一为 error_short_link_failed 文案
     */
    suspend fun resolveRedirectLocation(url: String): ApiResult<String> =
        withContext(Dispatchers.IO) {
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

                // 没有 Location 时说明已到落点：当前地址就是最终页
                // 注意 Location 允许是**相对路径**（如 `/video/BV1xx411c7mD`），
                // 旧写法直接 toHttpUrlOrNull() 会得到 null，于是把仍然是 b23.tv 的短链当成落点返回，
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

    // ------------------------------------------------------------------
    // 内部实现
    // ------------------------------------------------------------------

    /** 一次请求的三种结局：拿到结果 / 可重试 / 不可重试。 */
    private sealed interface Outcome {
        data class Parsed(val result: ApiResult<JsonObject>) : Outcome
        data class Retryable(val error: ApiResult.Error) : Outcome
        data class Fatal(val error: ApiResult.Error) : Outcome
    }

    private fun executeOnce(request: Request): Outcome {
        val response = try {
            client.newCall(request).execute()
        } catch (timeout: InterruptedIOException) {
            // 同时覆盖 socket 读超时（SocketTimeoutException）与 callTimeout 的总时长超时
            Log.w(TAG, "请求超时: ${request.url}", timeout)
            return Outcome.Retryable(
                ApiResult.Error(ErrorCode.TIMEOUT, BiliMessages.timeout(), timeout),
            )
        } catch (io: IOException) {
            // 连接重置、DNS 失败、断网都在这里；属于网络抖动，可重试
            Log.w(TAG, "网络异常: ${request.url}", io)
            return Outcome.Retryable(
                ApiResult.Error(ErrorCode.NO_NETWORK, BiliMessages.noNetwork(), io),
            )
        }

        response.use { res ->
            val bodyText = try {
                res.body?.string().orEmpty()
            } catch (io: IOException) {
                Log.w(TAG, "读取响应体失败: ${request.url}", io)
                return Outcome.Retryable(
                    ApiResult.Error(ErrorCode.NO_NETWORK, BiliMessages.noNetwork(), io),
                )
            }

            val root = parseObject(bodyText, res.code)
            if (root == null) {
                // 风控拦截时前置层返回的是 HTML 错误页而不是 JSON。
                // 412 是很明确的「请求被拦截」，直接给它对应的文案；
                if (res.code == 412) {
                    return Outcome.Fatal(BiliMessages.businessError(-res.code, null))
                }
                // 其余非 2xx 且响应体不是 JSON（如网关错误页）本质是 HTTP 层失败，
                // 报 SERVER 比报 PARSE 更贴近事实：旧写法对 403/404 会显示「数据解析失败，接口可能已变动」，
                // 把「被拦截」误导成「接口改了」，排查方向完全错误。
                // 5xx 多为临时故障，值得重试；4xx 重试无意义。
                if (!res.isSuccessful) {
                    val error = ApiResult.Error(ErrorCode.SERVER, BiliMessages.server(res.code))
                    return if (res.code >= 500) Outcome.Retryable(error) else Outcome.Fatal(error)
                }
                return Outcome.Fatal(ApiResult.Error(ErrorCode.PARSE, BiliMessages.parse()))
            }

            // B 站把业务结果放在顶层 code / message，先判业务码（此时 HTTP 仍可能 200）
            val code = root.intOrNull("code") ?: 0
            val message = root.stringOrNull("message")
            if (code != 0) {
                return Outcome.Fatal(BiliMessages.businessError(code, message))
            }
            if (!res.isSuccessful) {
                return Outcome.Fatal(
                    ApiResult.Error(ErrorCode.SERVER, BiliMessages.server(res.code)),
                )
            }
            return Outcome.Parsed(ApiResult.Success(root))
        }
    }

    private fun parseObject(body: String, httpCode: Int): JsonObject? {
        if (body.isBlank()) return null
        return try {
            json.parseToJsonElement(body).jsonObject
        } catch (parse: Exception) {
            // 捕获的是序列化异常（非 IOException），语义是「接口结构变了」，不是网络问题
            Log.w(TAG, "JSON 解析失败（HTTP $httpCode），响应体长度 ${body.length}", parse)
            null
        }
    }

    private fun buildUrl(url: String, params: Map<String, String>): HttpUrl? {
        val base = url.toHttpUrlOrNull() ?: return null
        return base.newBuilder().apply {
            params.forEach { (key, value) -> addQueryParameter(key, value) }
        }.build()
    }

    /** 第 attempt 次重试（从 1 开始）的等待时长：base * 2^(attempt-1)。 */
    private fun backoffMillisFor(attempt: Int): Long =
        BilibiliConfig.RETRY_BACKOFF_MILLIS shl (attempt - 1)

    companion object {
        private const val TAG = "BilibiliApiClient"

        /** 短链最多跟随跳数，超过即视为异常（防止被异常链拖住）。 */
        private const val MAX_REDIRECT_HOPS = 5

        /** 默认客户端：超时取 BilibiliConfig，响铃链路有 10 秒预算。 */
        val defaultClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(BilibiliConfig.CONNECT_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS)
                .readTimeout(BilibiliConfig.READ_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS)
                // GET 用不到写超时，保持一致以免连接复用出现意外差异
                .writeTimeout(BilibiliConfig.READ_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS)
                // 只设 connect/read 没有任何「整次调用」上限：本类还会重试 MAX_RETRY_COUNT 次，
                // 最坏耗时可达 (8s 连接 + 10s 读) × 3 + 退避 1.2s ≈ 55s，
                // 远超声明的 10 秒预算，闹钟会一直卡在「准备中」。
                // callTimeout 给单次调用一个硬上限，让重试链总时长可控。
                .callTimeout(BilibiliConfig.CALL_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS)
                .retryOnConnectionFailure(true)
                .build()
        }
    }
}

// ----------------------------------------------------------------------
// JsonObject 安全取值：接口字段可能缺失或类型不符（数字/字符串混用）。
// ----------------------------------------------------------------------

/** 读取字符串字段；缺失、null 或非字符串时返回 null。 */
internal fun JsonObject.stringOrNull(key: String): String? =
    (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

/** 读取整数字段，兼容字符串形式的数字。 */
internal fun JsonObject.intOrNull(key: String): Int? =
    (this[key] as? JsonPrimitive)?.content?.trim()?.toIntOrNull()

/** 读取长整数字段，兼容字符串形式。 */
internal fun JsonObject.longOrNull(key: String): Long? =
    (this[key] as? JsonPrimitive)?.content?.trim()?.toLongOrNull()

/** 读取嵌套对象；非对象时返回 null。 */
internal fun JsonObject.objectOrNull(key: String): JsonObject? = this[key] as? JsonObject
