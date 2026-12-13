// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.alarm

import android.content.Context
import android.util.Log
import com.tyfayw.bvclockalarm.R
import com.tyfayw.bvclockalarm.bilibili.BilibiliConfig
import com.tyfayw.bvclockalarm.bilibili.PlayableAudio
import com.tyfayw.bvclockalarm.core.ApiResult
import com.tyfayw.bvclockalarm.core.AppContainer
import com.tyfayw.bvclockalarm.core.ErrorCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

/**
 * 响铃专用的一次性音频解析器：把「带预算地拿一条可播地址」封装成一个挂起函数。
 *
 * 从 [RingingService] 拆出来的理由是这里集中了全部「失败也要说得清」的知识：
 * 超时、无网、B 站风控分别对应不同的用户可读文案，散在服务里会淹没响铃主流程。
 */
internal class BvRingtoneLoader(private val context: Context) {

    /**
     * 解析 B 站音频。
     *
     * 整条解析链有硬超时：两次串行接口 × 重试 × callTimeout 叠加起来最坏能到 70 秒以上，
     * 那段时间里只有振动、没有任何声音，用户完全可能以为闹钟没响。
     * 超过预算就当作解析失败，交由调用方立刻降级系统铃声。
     */
    suspend fun load(bvId: String): ApiResult<PlayableAudio> {
        val resolved = try {
            withTimeoutOrNull(RESOLVE_BUDGET_MILLIS) {
                val container = AppContainer.instance
                container.bvAudioCache.getOrResolve(bvId) { container.bvResolver.resolvePlayable(it) }
            }
        } catch (c: CancellationException) {
            // 服务销毁 / 用户关闭时协程被取消：不是错误，更不能在这里另起一路铃声
            throw c
        } catch (e: Exception) {
            Log.e(TAG, "解析 B 站音频异常 bvId=$bvId", e)
            return ApiResult.Error(
                ErrorCode.UNKNOWN,
                context.getString(R.string.error_unknown, e.message ?: ""),
                e,
            )
        }
        return resolved ?: run {
            Log.e(TAG, "解析 B 站音频超时（>${RESOLVE_BUDGET_MILLIS}ms），降级系统铃声 bvId=$bvId")
            ApiResult.Error(ErrorCode.TIMEOUT, context.getString(R.string.error_timeout))
        }
    }

    /** B 站直链要求的 Referer；取不到就不加，交由播放失败走降级。 */
    fun refererFor(bvId: String): String? = try {
        BilibiliConfig.refererFor(bvId)
    } catch (e: Exception) {
        Log.w(TAG, "构造 Referer 失败 bvId=$bvId", e)
        null
    }

    /**
     * 解析失败时给用户看的那句话。
     * 无网单独给一句文案：用户更容易理解「是网络问题，不是 App 坏了」。
     */
    fun failureNotice(code: Int): String = if (code == ErrorCode.NO_NETWORK) {
        context.getString(R.string.ring_fallback_no_network)
    } else {
        context.getString(R.string.ring_fallback_notice)
    }

    private companion object {
        const val TAG = "BvRingtoneLoader"

        /** 解析总预算：超过就当作失败，闹钟首要承诺是「一定响」。 */
        const val RESOLVE_BUDGET_MILLIS = 10_000L
    }
}
