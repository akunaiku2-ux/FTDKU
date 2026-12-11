package com.custom.teldrive.nativeapp.data

import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

@androidx.annotation.Keep
data class TorrentFileEntry(val path: String, val length: Long)

@androidx.annotation.Keep
data class TorrentMetadata(
    val name: String,
    val totalLength: Long,
    val files: List<TorrentFileEntry>,
)

/** Bounded bencode reader for metadata previews; it never extracts or writes torrent payloads. */
object TorrentMetadataParser {
    private const val MAX_INPUT_BYTES = 16 * 1024 * 1024
    private const val MAX_DEPTH = 64
    private const val MAX_NODES = 200_000

    fun parse(input: ByteArray): TorrentMetadata {
        require(input.isNotEmpty() && input.size <= MAX_INPUT_BYTES) { "Torrent metadata size is invalid" }
        val parser = Parser(input)
        val root = parser.readValue(0) as? BDictionary ?: error("Torrent root must be a dictionary")
        require(parser.isAtEnd()) { "Trailing data after torrent metadata" }
        val info = root.getDictionary("info") ?: error("Torrent is missing the info dictionary")
        val name = info.getString("name.utf-8") ?: info.getString("name") ?: error("Torrent has no name")
        require(name.isNotBlank() && name != "." && name != ".." && '/' !in name && '\\' !in name) {
            "Torrent name is empty or unsafe"
        }

        val files = info.getList("files")?.mapIndexed { index, value ->
            val file = value as? BDictionary ?: error("Invalid torrent file entry at index $index")
            val length = file.getInteger("length") ?: error("Torrent file entry has no length")
            require(length >= 0) { "Torrent file length cannot be negative" }
            val pathParts = file.getList("path.utf-8") ?: file.getList("path")
                ?: error("Torrent file entry has no path")
            require(pathParts.isNotEmpty()) { "Torrent file path is empty" }
            val path = pathParts.joinToString("/") { part ->
                val component = (part as? BString)?.utf8() ?: error("Invalid torrent path component")
                require(component.isNotBlank() && component != "." && component != ".." && '/' !in component && '\\' !in component) {
                    "Unsafe torrent path component"
                }
                component
            }
            TorrentFileEntry(path, length)
        } ?: run {
            val length = info.getInteger("length") ?: error("Torrent info has neither files nor length")
            require(length >= 0) { "Torrent file length cannot be negative" }
            listOf(TorrentFileEntry(name, length))
        }

        val total = files.fold(0L) { accumulator, file -> Math.addExact(accumulator, file.length) }
        return TorrentMetadata(name, total, files)
    }

    private sealed interface BValue
    private data class BString(val bytes: ByteArray) : BValue {
        fun utf8(): String = try {
            StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(java.nio.ByteBuffer.wrap(bytes))
                .toString()
        } catch (_: CharacterCodingException) {
            throw IllegalArgumentException("Torrent contains invalid UTF-8 text")
        }
    }
    private data class BInteger(val value: Long) : BValue
    private data class BList(val values: List<BValue>) : BValue
    private data class BDictionary(val values: Map<String, BValue>) : BValue {
        fun getDictionary(key: String) = values[key] as? BDictionary
        fun getList(key: String) = (values[key] as? BList)?.values
        fun getInteger(key: String) = (values[key] as? BInteger)?.value
        fun getString(key: String) = (values[key] as? BString)?.utf8()
    }

    private class Parser(private val bytes: ByteArray) {
        private var position = 0
        private var nodes = 0

        fun isAtEnd(): Boolean = position == bytes.size

        fun readValue(depth: Int): BValue {
            require(depth <= MAX_DEPTH) { "Torrent nesting limit exceeded" }
            nodes++
            require(nodes <= MAX_NODES) { "Torrent item limit exceeded" }
            require(position < bytes.size) { "Unexpected end of torrent metadata" }
            return when (bytes[position].toInt().toChar()) {
                'i' -> readInteger()
                'l' -> readList(depth)
                'd' -> readDictionary(depth)
                in '0'..'9' -> readString()
                else -> error("Invalid bencode marker")
            }
        }

        private fun readInteger(): BInteger {
            position++
            val end = findByte('e'.code.toByte())
            require(end > position) { "Empty bencode integer" }
            val text = bytes.copyOfRange(position, end).toString(Charsets.US_ASCII)
            require(text.matches(Regex("-?(0|[1-9][0-9]*)")) && text != "-0") { "Non-canonical bencode integer" }
            val value = text.toLongOrNull() ?: error("Bencode integer is out of range")
            position = end + 1
            return BInteger(value)
        }

        private fun readList(depth: Int): BList {
            position++
            val values = mutableListOf<BValue>()
            while (peek() != 'e'.code.toByte()) {
                require(position < bytes.size) { "Unterminated bencode list" }
                values += readValue(depth + 1)
            }
            position++
            return BList(values)
        }

        private fun readDictionary(depth: Int): BDictionary {
            position++
            val values = linkedMapOf<String, BValue>()
            while (peek() != 'e'.code.toByte()) {
                require(position < bytes.size) { "Unterminated bencode dictionary" }
                require(peek().toInt().toChar() in '0'..'9') { "Bencode dictionary key must be a byte string" }
                val key = readString().utf8()
                require(key !in values) { "Duplicate bencode dictionary key" }
                values[key] = readValue(depth + 1)
            }
            position++
            return BDictionary(values)
        }

        private fun readString(): BString {
            val colon = findByte(':'.code.toByte())
            require(colon > position) { "Bencode byte string has no length" }
            val lengthText = bytes.copyOfRange(position, colon).toString(Charsets.US_ASCII)
            require(lengthText == "0" || (lengthText.firstOrNull() != '0' && lengthText.all(Char::isDigit))) {
                "Invalid bencode byte string length"
            }
            val length = lengthText.toLongOrNull() ?: error("Bencode byte string length is out of range")
            require(length in 0..MAX_INPUT_BYTES.toLong()) { "Bencode byte string is too large" }
            val start = colon + 1
            val end = start.toLong() + length
            require(end <= bytes.size) { "Bencode byte string exceeds input" }
            position = end.toInt()
            return BString(bytes.copyOfRange(start, position))
        }

        private fun findByte(value: Byte): Int {
            var index = position
            while (index < bytes.size && bytes[index] != value) index++
            require(index < bytes.size) { "Unterminated bencode value" }
            return index
        }

        private fun peek(): Byte = if (position >= bytes.size) 0 else bytes[position]
    }
}
