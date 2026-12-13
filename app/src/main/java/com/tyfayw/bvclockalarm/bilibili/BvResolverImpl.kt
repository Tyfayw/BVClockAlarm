// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.bilibili

import android.content.Context
import android.util.Log
import com.tyfayw.bvclockalarm.core.ApiResult
import com.tyfayw.bvclockalarm.core.BvIdExtractor
import com.tyfayw.bvclockalarm.core.ErrorCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * [BvResolver] 的生产实现：把两次 Web API 调用拼成可直接播放的音频信息。
 *
 * 设计要点：
 * 1. **没有任何异常会逃出**：全部收敛为 [ApiResult.Error]，响铃服务据此降级到系统铃声；
 * 2. cid 复用：`resolvePlayable` 先取视频信息拿到 cid，再取音频，避免重复解析；
 * 3. 短链只在必要时发网络请求，纯 BV 号输入零请求。
 */
class BvResolverImpl(
    private val context: Context,
    private val apiClient: BilibiliApiClient,
) : BvResolver {

    init {
        // 让无参构造的 ApiClient 也能读到 strings.xml 的错误文案（Application Context，不会泄漏）
        BiliAppContext.install(context)
    }

    override suspend fun fetchVideoInfo(bvId: String): ApiResult<BvVideoInfo> =
        withContext(Dispatchers.IO) {
            val id = BvIdExtractor.extract(bvId)
                ?: return@withContext invalidBvId()

            val result = apiClient.getJson(
                url = BilibiliConfig.VIDEO_INFO_URL,
                params = mapOf("bvid" to id),
                bvId = id,
            )
            when (result) {
                is ApiResult.Error -> result
                is ApiResult.Success -> BilibiliResponseMapper.mapVideoInfo(result.data, id)
            }
        }

    override suspend fun resolveAudio(bvId: String, cid: Long): ApiResult<BvAudioSource> =
        withContext(Dispatchers.IO) {
            val id = BvIdExtractor.extract(bvId)
                ?: return@withContext invalidBvId()
            if (cid <= 0L) {
                // cid 缺失是致命错误：没有它接口只会返回空 dash，提前给出明确错误更利于排查
                Log.w(TAG, "resolveAudio 收到非法 cid=$cid, bvid=$id")
                return@withContext ApiResult.Error(
                    code = ErrorCode.VIDEO_NOT_FOUND,
                    userMessage = BiliMessages.videoNotFound(),
                )
            }

            val result = apiClient.getJson(
                url = BilibiliConfig.PLAY_URL_API,
                params = BilibiliConfig.playUrlParams(id, cid),
                bvId = id,
            )
            when (result) {
                is ApiResult.Error -> result
                is ApiResult.Success ->
                    BilibiliResponseMapper.mapAudioSource(result.data, System.currentTimeMillis())
            }
        }

    override suspend fun resolvePlayable(bvId: String): ApiResult<PlayableAudio> =
        withContext(Dispatchers.IO) {
            when (val info = fetchVideoInfo(bvId)) {
                is ApiResult.Error -> info
                is ApiResult.Success -> when (val audio = resolveAudio(info.data.bvId, info.data.cid)) {
                    is ApiResult.Error -> audio
                    is ApiResult.Success -> ApiResult.Success(
                        PlayableAudio(videoInfo = info.data, audioSource = audio.data),
                    )
                }
            }
        }

    /**
     * 展开 b23.tv 短链。
     *
     * 顺序很重要：先看输入里是否已有完整 BV 号（分享文案经常两者都带），
     * 命中就直接返回，省掉一次网络往返 —— 响铃链路的时间预算很紧。
     */
    override suspend fun expandShortLink(rawInput: String): ApiResult<String> =
        withContext(Dispatchers.IO) {
            BvIdExtractor.extract(rawInput)?.let { return@withContext ApiResult.Success(it) }

            val shortLink = BvIdExtractor.extractShortLink(rawInput)
                ?: return@withContext ApiResult.Error(
                    code = ErrorCode.INVALID_INPUT,
                    userMessage = BiliMessages.shortLinkFailed(),
                )

            when (val followed = apiClient.redirectFollower.follow(shortLink)) {
                is ApiResult.Error -> followed
                is ApiResult.Success -> extractFromFinalUrl(followed.data)
            }
        }

    /** 从重定向后的最终 URL（或落地页文本里的跳转）中取 BV 号。 */
    private fun extractFromFinalUrl(finalUrl: String): ApiResult<String> {
        // 常见落点直接是 https://www.bilibili.com/video/BV1xx411c7mD?...
        BvIdExtractor.extract(finalUrl)?.let { return ApiResult.Success(it) }

        // 少数短链落到活动页/p 参数页，URL 里仍可能有 bvid 参数。
        // 旧写法有两个问题：
        // 1. 只截 10 位 base58，而参数值本身**自带 BV 前缀**（...?bvid=BV1xx411c7mD），
        //    于是把值开头的 "BV" 当正文吃掉，再拼一次 "BV" 得到 "BVBV1xx411c" —— 不为 null 但必然不存在；
        // 2. 截断后的值可能被正则匹配成任意位置，拼出的 id 不带任何校验。
        // 现在取出完整参数值，先按「已含 BV 号」解析，失败再当裸 10 位串补前缀，并做格式校验。
        val paramValue = Regex("""[?&]bvid=([^&#\s]+)""")
            .find(finalUrl)
            ?.groupValues?.getOrNull(1)
        if (!paramValue.isNullOrBlank()) {
            // 交给统一提取器做前缀补齐与大小写归一化，避免这里手拼出 BV/Bv 混杂的 id
            val fromParam = BvIdExtractor.extract(paramValue)
                ?: BvIdExtractor.extract("BV$paramValue")?.takeIf { BvIdExtractor.isValidFormat(it) }
            if (fromParam != null) return ApiResult.Success(fromParam)
        }

        Log.w(TAG, "短链落地地址中未找到 BV 号: $finalUrl")
        return ApiResult.Error(
            code = ErrorCode.INVALID_INPUT,
            userMessage = BiliMessages.shortLinkFailed(),
        )
    }

    private fun invalidBvId(): ApiResult.Error = ApiResult.Error(
        code = ErrorCode.INVALID_INPUT,
        userMessage = BiliMessages.invalidBvId(),
    )

    private companion object {
        const val TAG = "BvResolverImpl"
    }
}
