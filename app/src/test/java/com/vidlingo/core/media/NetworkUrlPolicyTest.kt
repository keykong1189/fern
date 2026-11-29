package com.vidlingo.core.media

import org.junit.Assert.assertEquals
import org.junit.Test

/** v3.4.2：URL 校验单测（红色警示态的判定依据）。 */
class NetworkUrlPolicyTest {

    @Test
    fun `合法http和https直链通过`() {
        assertEquals(NetworkUrlPolicy.Result.Valid, NetworkUrlPolicy.validate("https://example.com/video.mp4"))
        assertEquals(NetworkUrlPolicy.Result.Valid, NetworkUrlPolicy.validate("http://cdn.example.com:8080/a.m3u8"))
    }

    @Test
    fun `大小写scheme与host仍合法`() {
        assertEquals(NetworkUrlPolicy.Result.Valid, NetworkUrlPolicy.validate("HTTPS://EXAMPLE.COM/video.mp4"))
    }

    @Test
    fun `非http协议或缺少host判为非法`() {
        assertEquals(NetworkUrlPolicy.Result.InvalidScheme, NetworkUrlPolicy.validate("ftp://example.com/a.mp4"))
        assertEquals(NetworkUrlPolicy.Result.InvalidScheme, NetworkUrlPolicy.validate("file:///sdcard/a.mp4"))
        assertEquals(NetworkUrlPolicy.Result.InvalidScheme, NetworkUrlPolicy.validate("hello world"))
        assertEquals(NetworkUrlPolicy.Result.InvalidScheme, NetworkUrlPolicy.validate("http:///a.mp4"))
        assertEquals(NetworkUrlPolicy.Result.InvalidScheme, NetworkUrlPolicy.validate(""))
    }

    @Test
    fun `网盘分享页判为blocked`() {
        assertEquals(
            NetworkUrlPolicy.Result.BlockedHost,
            NetworkUrlPolicy.validate("https://pan.baidu.com/s/1abc"),
        )
        assertEquals(
            NetworkUrlPolicy.Result.BlockedHost,
            NetworkUrlPolicy.validate("https://drive.google.com/file/d/abc"),
        )
    }

    @Test
    fun `自定义blocked列表生效`() {
        assertEquals(
            NetworkUrlPolicy.Result.BlockedHost,
            NetworkUrlPolicy.validate("http://vip.example.com/a.mp4", listOf("vip.example.com")),
        )
    }
}
