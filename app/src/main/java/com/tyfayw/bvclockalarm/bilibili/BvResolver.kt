// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.bilibili

import com.tyfayw.bvclockalarm.core.ApiResult

/**
 * BV 号解析器契约：只负责「拿数据」，不负责播放与缓存策略。
 *
 * 所有方法都返回 [ApiResult]，网络异常、业务码失败统一封装为 Error，
 * 调用方无需 try/catch。
 */
interface BvResolver {

    /**
     * 查询视频基础信息（标题、cid、时长、封面）。
     * 编辑页保存前校验 BV 号有效性时调用。
     */
    suspend fun fetchVideoInfo(bvId: String): ApiResult<BvVideoInfo>

    /**
     * 解析免登录音频流地址。
     *
     * @param bvId 视频 BV 号
     * @param cid 视频 cid（[fetchVideoInfo] 已返回，避免重复请求）
     */
    suspend fun resolveAudio(bvId: String, cid: Long): ApiResult<BvAudioSource>

    /**
     * 一步到位：先查信息再取音频，返回合成结果。
     * 响铃时使用，省去两次网络往返的判断逻辑。
     */
    suspend fun resolvePlayable(bvId: String): ApiResult<PlayableAudio>

    /**
     * 展开 b23.tv 短链，返回其中包含的 BV 号。
     * 输入本身已含 BV 时直接返回，不发网络请求。
     */
    suspend fun expandShortLink(rawInput: String): ApiResult<String>
}

/** 解析完成的音频，附带视频信息供响铃页展示。 */
data class PlayableAudio(
    val videoInfo: BvVideoInfo,
    val audioSource: BvAudioSource,
)
