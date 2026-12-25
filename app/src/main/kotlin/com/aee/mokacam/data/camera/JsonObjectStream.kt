package com.aee.mokacam.data.camera

/**
 * The camera answers with plain, delimiter-less UTF-8 JSON objects. This scanner finds complete
 * top-level objects even when one response is split across reads or several are concatenated.
 */
class JsonObjectStream {
    private val buffer = StringBuilder()
    private var depth = 0
    private var collecting = false
    private var inString = false
    private var escaped = false

    fun append(chars: CharArray, offset: Int = 0, length: Int = chars.size): List<String> {
        val result = mutableListOf<String>()
        val end = offset + length
        for (index in offset until end) {
            val char = chars[index]
            if (!collecting) {
                if (char == '{') {
                    collecting = true
                    depth = 1
                    inString = false
                    escaped = false
                    buffer.setLength(0)
                    buffer.append(char)
                }
                continue
            }
            buffer.append(char)
            if (inString) {
                when {
                    escaped -> escaped = false
                    char == '\\' -> escaped = true
                    char == '"' -> inString = false
                }
                continue
            }
            when (char) {
                '"' -> inString = true
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) {
                        result += buffer.toString()
                        buffer.setLength(0)
                        collecting = false
                    }
                }
            }
        }
        return result
    }

    fun append(text: String): List<String> = append(text.toCharArray())
}
