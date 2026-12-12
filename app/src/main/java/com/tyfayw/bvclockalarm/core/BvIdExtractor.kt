// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.core

/**
 * BV 号提取器：全工程唯一实现。
 *
 * 支持三种输入形态：
 * 1. 纯 BV 号：`BV1xx411c7mD`
 * 2. 完整视频链接：`https://www.bilibili.com/video/BV1xx411c7mD?p=1`
 * 3. 分享文案：`【标题】 https://b23.tv/xxxxx`（短链需由调用方先展开）
 *
 * 注意：BV 号固定 12 位，由 `BV` 前缀 + 10 位 base58 字符组成。
 * `b23.tv` 短链里不含 BV 号，必须先跟随重定向，见 [ShortLinkExpander]。
 */
object BvIdExtractor {

    /** BV 号正则：BV 前缀 + 10 位 base58（去掉易混淆的 0/O/I/l）。 */
    private val BV_PATTERN = Regex("""[Bb][Vv]([1-9A-HJ-NP-Za-km-z]{10})""")

    /** b23.tv 短链形态，用于判断是否需要展开。 */
    private val SHORT_LINK_PATTERN = Regex("""https?://b23\.tv/[A-Za-z0-9]+""")

    /**
     * 从任意文本中提取 BV 号。
     *
     * @return 规范化后的大写 BV 号（BV 开头），无法识别时返回 null
     */
    fun extract(rawInput: String?): String? {
        val input = rawInput?.trim().orEmpty()
        if (input.isEmpty()) return null
        val match = BV_PATTERN.find(input) ?: return null
        return "BV" + match.groupValues[1]
    }

    /** 判断文本中是否包含 b23.tv 短链（需要先网络展开）。 */
    fun containsShortLink(rawInput: String?): Boolean =
        !rawInput.isNullOrBlank() && SHORT_LINK_PATTERN.containsMatchIn(rawInput)

    /** 从分享文案中取出 b23.tv 短链本身，供网络层跟随重定向。 */
    fun extractShortLink(rawInput: String?): String? {
        val input = rawInput?.trim().orEmpty()
        if (input.isEmpty()) return null
        return SHORT_LINK_PATTERN.find(input)?.value
    }

    /** 校验是否为格式合法的 BV 号（不校验视频是否存在）。 */
    fun isValidFormat(bvId: String?): Boolean {
        val id = bvId?.trim().orEmpty()
        return BV_PATTERN.matches(id)
    }

    /**
     * 输入框实时清洗：允许用户边粘贴边输入，返回可直接展示的规范化文本。
     * 输入为空或无法识别时返回空串，调用方据此展示占位提示。
     */
    fun normalize(rawInput: String?): String = extract(rawInput).orEmpty()
}
