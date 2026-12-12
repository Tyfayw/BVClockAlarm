// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BV 号提取器的单元测试。
 *
 * 覆盖真实使用场景：手输 BV 号、粘贴完整链接、粘贴分享文案。
 */
class BvIdExtractorTest {

    @Test
    fun `纯 BV 号可原样提取`() {
        assertEquals("BV1GJ411x7h7", BvIdExtractor.extract("BV1GJ411x7h7"))
    }

    @Test
    fun `前后空格与换行不影响提取`() {
        assertEquals("BV1GJ411x7h7", BvIdExtractor.extract("  BV1GJ411x7h7 \n"))
    }

    @Test
    fun `小写 bv 前缀会被规范化为大写`() {
        assertEquals("BV1GJ411x7h7", BvIdExtractor.extract("bv1GJ411x7h7"))
    }

    @Test
    fun `完整视频链接可提取 BV 号并忽略携带的参数`() {
        val url = "https://www.bilibili.com/video/BV1GJ411x7h7?p=1&t=12"
        assertEquals("BV1GJ411x7h7", BvIdExtractor.extract(url))
    }

    @Test
    fun `分享文案中夹带的链接可提取 BV 号`() {
        val share = "【标题】 https://www.bilibili.com/video/BV1uv411q7Mv?share_source=copy"
        assertEquals("BV1uv411q7Mv", BvIdExtractor.extract(share))
    }

    @Test
    fun `空输入与无 BV 号文本返回 null`() {
        assertNull(BvIdExtractor.extract(null))
        assertNull(BvIdExtractor.extract(""))
        assertNull(BvIdExtractor.extract("https://www.bilibili.com/video/av12345"))
    }

    @Test
    fun `位数不足的 BV 号不会被误判为合法`() {
        assertNull(BvIdExtractor.extract("BV1GJ411x7h"))
        assertFalse(BvIdExtractor.isValidFormat("BV1GJ411x7h"))
    }

    @Test
    fun `含易混淆字符的 BV 号不被接受`() {
        // base58 去掉了 0 / O / I / l，这些字符不应通过校验
        assertFalse(BvIdExtractor.isValidFormat("BV1GJ411x7hO"))
        assertFalse(BvIdExtractor.isValidFormat("BV1GJ411x7hl"))
    }

    @Test
    fun `合法 BV 号通过格式校验`() {
        assertTrue(BvIdExtractor.isValidFormat("BV1GJ411x7h7"))
    }

    @Test
    fun `normalize 对无法识别的输入返回空串`() {
        assertEquals("", BvIdExtractor.normalize("随便写点什么"))
        assertEquals("BV1GJ411x7h7", BvIdExtractor.normalize("BV1GJ411x7h7"))
    }

    @Test
    fun `能识别并单独取出 b23 短链`() {
        val share = "【标题】https://b23.tv/AbCdEf 复制打开"
        assertTrue(BvIdExtractor.containsShortLink(share))
        assertEquals("https://b23.tv/AbCdEf", BvIdExtractor.extractShortLink(share))
        // 短链里不含 BV 号，必须交由网络层展开后再提取
        assertNull(BvIdExtractor.extract(share))
    }

    @Test
    fun `不含短链的文本不会误报`() {
        assertFalse(BvIdExtractor.containsShortLink("BV1GJ411x7h7"))
        assertNull(BvIdExtractor.extractShortLink("BV1GJ411x7h7"))
    }
}
