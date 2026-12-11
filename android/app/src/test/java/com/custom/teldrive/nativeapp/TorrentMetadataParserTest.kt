package com.custom.teldrive.nativeapp

import com.custom.teldrive.nativeapp.data.TorrentMetadataParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class TorrentMetadataParserTest {
    @Test
    fun parsesSingleFileTorrent() {
        val info = bdict(
            "length" to bint(2_048),
            "name.utf-8" to bstr("clip-🎞.mkv"),
        )
        val metadata = TorrentMetadataParser.parse(bdict("info" to info).toByteArray())

        assertEquals("clip-🎞.mkv", metadata.name)
        assertEquals(2_048L, metadata.totalLength)
        assertEquals(listOf("clip-🎞.mkv"), metadata.files.map { it.path })
    }

    @Test
    fun parsesMultiFileTorrentAndSumsSizes() {
        val files = blist(
            bdict("length" to bint(3), "path" to blist(bstr("a.txt"))),
            bdict("length" to bint(7), "path.utf-8" to blist(bstr("sub"), bstr("b.bin"))),
        )
        val metadata = TorrentMetadataParser.parse(
            bdict("info" to bdict("files" to files, "name" to bstr("bundle"))).toByteArray(),
        )

        assertEquals("bundle", metadata.name)
        assertEquals(10L, metadata.totalLength)
        assertEquals(listOf("a.txt", "sub/b.bin"), metadata.files.map { it.path })
    }

    @Test
    fun corruptedAndUnsafeTorrentDataIsRejected() {
        listOf(
            byteArrayOf(),
            "d4:infod4:name4:test6:lengthi-1eee".toByteArray(),
            bdict("info" to bdict("files" to blist(bdict("length" to bint(1), "path" to blist(bstr("..")))), "name" to bstr("x"))).toByteArray(),
            "d4:infod4:name4:test6:lengthi1eeeextra".toByteArray(),
        ).forEach { malformed ->
            assertThrows(IllegalArgumentException::class.java) { TorrentMetadataParser.parse(malformed) }
        }
    }

    private fun bstr(value: String): String = "${value.toByteArray(Charsets.UTF_8).size}:$value"
    private fun bint(value: Long): String = "i${value}e"
    private fun blist(vararg values: String): String = "l${values.joinToString("")}e"
    private fun bdict(vararg values: Pair<String, String>): String =
        "d" + values.sortedBy { it.first }.joinToString("") { bstr(it.first) + it.second } + "e"
}
