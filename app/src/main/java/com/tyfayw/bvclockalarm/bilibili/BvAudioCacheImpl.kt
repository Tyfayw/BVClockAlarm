// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.bilibili

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.tyfayw.bvclockalarm.core.ApiResult
import com.tyfayw.bvclockalarm.core.BvIdExtractor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/**
 * 进程级 DataStore 单例。
 *
 * 为什么用顶层扩展属性：`preferencesDataStore` 委托保证同名文件在整个进程内只有一个实例；
 * 若在类内部每次 new 会抛 `IllegalStateException: There are multiple DataStores active
 * for the same file`。文件名与 SettingsRepositoryImpl 的 "settings" 区分开，避免争抢同一文件。
 */
private val Context.bvAudioDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "bv_audio_cache",
)

/**
 * B 站音频解析结果的本地缓存。
 *
 * 为什么用 DataStore(Preferences) 而不是 Room：
 * 条目数量等于「用户设置的闹钟数」，量级是个位数到几十，不需要查询与索引，
 * 一次 kv 读写即可，也免了引入新表与迁移成本。
 *
 * 为什么每条缓存一个键（`bv_audio_cache_<bvId>`）而不是整表一个 JSON：
 * 键级读写互不影响，多个闹钟同时解析不会互相覆盖，也不会写出巨大的单值。
 */
class BvAudioCacheImpl(context: Context) : BvAudioCache {

    /** 只持有 Application Context，避免任何场景下泄漏。 */
    private val appContext: Context = context.applicationContext

    init {
        // 与 BvResolverImpl 同样把 Application Context 供给错误文案工厂；
        // 若缓存先于解析器被构造，也不会出现「无 Context 只能用兜底文案」的情况
        BiliAppContext.install(appContext)
    }

    private val json = Json {
        ignoreUnknownKeys = true
        // 旧版本写下的 JSON 缺字段时由 DTO 默认值补上，而不是解析失败
        encodeDefaults = true
        isLenient = true
    }

    override suspend fun get(bvId: String): CachedBvAudio? = withContext(Dispatchers.IO) {
        val key = cacheKey(bvId) ?: return@withContext null
        // 不用「try 表达式 + elvis」写法：elvis 不能直接接在 try/catch 之后，需先落地成变量
        val raw: String? = try {
            appContext.bvAudioDataStore.data.first()[preferencesKey(key)]
        } catch (cancellation: CancellationException) {
            // 取消不是失败：必须原样抛出，否则 withContext 的取消语义被吞掉，
            // 调用方（响铃服务）在销毁后还会继续走后面的解析/播放流程
            throw cancellation
        } catch (io: Exception) {
            // 读取失败（磁盘 IO / 文件损坏）：当作未缓存让上层重新解析，绝不向外抛
            Log.w(TAG, "读取缓存失败: $bvId", io)
            null
        }
        if (raw == null) return@withContext null

        val dto = decode(raw, bvId) ?: return@withContext null
        if (!dto.isStructurallyValid()) {
            Log.w(TAG, "缓存结构不完整，视为未命中: $bvId")
            return@withContext null
        }
        val cached = dto.toModel()
        // 接口契约写明「未缓存或已过期时返回 null」，这里必须自己执行过期判定：
        // 旧实现只在 getOrResolve 里判断，直接调 get() 的调用方会拿到一条已过期的 CDN 直链。
        if (!cached.isUsableAt(System.currentTimeMillis())) {
            Log.i(TAG, "缓存已过期: $bvId")
            return@withContext null
        }
        cached
    }

    override suspend fun put(entry: CachedBvAudio): Unit = withContext(Dispatchers.IO) {
        val key = cacheKey(entry.bvId) ?: return@withContext
        val payload = try {
            json.encodeToString(CachedAudioDto.serializer(), entry.toDto())
        } catch (serialize: Exception) {
            // 序列化失败属于 DTO 定义错误（编程错误），记日志后放弃写入即可
            Log.e(TAG, "缓存序列化失败: ${entry.bvId}", serialize)
            return@withContext
        }

        try {
            appContext.bvAudioDataStore.edit { prefs -> prefs[preferencesKey(key)] = payload }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (io: Exception) {
            // 写入失败不影响本次播放（数据已在内存），仅丢失下次复用机会
            Log.w(TAG, "写入缓存失败: ${entry.bvId}", io)
        }
    }

    override suspend fun remove(bvId: String): Unit = withContext(Dispatchers.IO) {
        val key = cacheKey(bvId) ?: return@withContext
        try {
            appContext.bvAudioDataStore.edit { prefs -> prefs.remove(preferencesKey(key)) }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (io: Exception) {
            Log.w(TAG, "删除缓存失败: $bvId", io)
        }
    }

    /**
     * 缓存优先策略，响铃链路的核心方法。
     *
     * 命中且未过期 → 直接返回，**不发任何网络请求**（响铃时最怕卡在网络上）；
     * 否则重新解析一次并写回缓存。解析失败时把 Error 原样透传 ——
     * 错误的 code/userMessage 是上层降级决策的依据，不能被这里改写成通用错误。
     */
    override suspend fun getOrResolve(
        bvId: String,
        resolve: suspend (String) -> ApiResult<PlayableAudio>,
    ): ApiResult<PlayableAudio> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()

        val cached = get(bvId)
        if (cached != null && cached.isUsableAt(now)) {
            return@withContext ApiResult.Success(
                PlayableAudio(
                    videoInfo = cached.videoInfo,
                    audioSource = cached.audioSource,
                ),
            )
        }

        when (val resolved = resolve(bvId)) {
            is ApiResult.Error -> resolved
            is ApiResult.Success -> {
                // 写入失败已在 put 内部记录日志并吞掉，这里无需再判断
                put(
                    CachedBvAudio(
                        bvId = resolved.data.videoInfo.bvId.ifBlank { bvId },
                        videoInfo = resolved.data.videoInfo,
                        audioSource = resolved.data.audioSource,
                        cachedAtMillis = now,
                    ),
                )
                resolved
            }
        }
    }

    // ------------------------------------------------------------------
    // 内部工具
    // ------------------------------------------------------------------

    /**
     * 键名：`bv_audio_cache_<规范 BV 号>`；bvId 为空时返回 null，避免写脏键。
     *
     * 这里做一次归一化是为了让 key 只取决于「视频身份」而不是「调用方怎么写的」：
     * 读路径收的是闹钟库里存的 bvId，写路径用的是 `resolved.data.videoInfo.bvId`，
     * 两者来源不同（前者可能是用户历史输入、大小写不同或误存成整条链接），
     * 只要有一处不同就会拆成两个键，表现为缓存永不命中、每次响铃都重新请求 B 站。
     * 当前生产链路两边恰好都是已归一化的 BV 号，所以这是**防御性修复**，
     * 不是已观测到的故障。
     */
    private fun cacheKey(bvId: String): String? {
        val trimmed = bvId.trim()
        if (trimmed.isEmpty()) return null
        // 能提取出规范 BV 号就用规范的；提取不到（例如调用方传了非 BV 文本）退回原串，
        // 保证写入与读取永远用同一套规则
        val normalized = BvIdExtractor.extract(trimmed) ?: trimmed
        return KEY_PREFIX + normalized
    }

    private fun preferencesKey(name: String): Preferences.Key<String> =
        stringPreferencesKey(name)

    /** 解析失败（旧格式/损坏）时返回 null，由调用方当作未命中处理。 */
    private fun decode(raw: String, bvId: String): CachedAudioDto? = try {
        json.decodeFromString(CachedAudioDto.serializer(), raw)
    } catch (parse: Exception) {
        // 缓存是可丢弃数据：结构变了就丢掉重新解析，绝不让坏数据冒泡成崩溃
        Log.w(TAG, "缓存 JSON 解析失败，丢弃: $bvId", parse)
        null
    }

    private companion object {
        const val TAG = "BvAudioCacheImpl"

        /** 键前缀，与 task 约定一致。 */
        const val KEY_PREFIX = "bv_audio_cache_"
    }
}
