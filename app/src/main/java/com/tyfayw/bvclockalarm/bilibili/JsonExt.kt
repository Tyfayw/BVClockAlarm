// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.bilibili

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * `JsonObject` 的安全取值扩展。
 *
 * 单独成文件的原因：B 站接口的字段类型并不稳定（同一个字段有时是数字、
 * 有时是字符串），这些兼容处理被 view / playurl 两个接口共用，
 * 放在 [BilibiliApiClient] 里会让那个类同时承担「发请求」和「解 JSON」两种职责。
 *
 * 全部返回可空，让调用方用 `?:` 决定兜底值 —— 接口字段缺失不是异常，
 * 而是常态。
 */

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
