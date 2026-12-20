package com.personal.musicapp.data.backup

/**
 * Compact pure-Kotlin strict JSON parser and indented writer.
 * Runs cleanly on both Android and local JVM unit tests without org.json stubs or external deps.
 */
sealed interface JsonValue {
    data class JsonObj(val entries: Map<String, JsonValue>) : JsonValue {
        fun str(key: String): String? = (entries[key] as? JsonStr)?.value
        fun long(key: String): Long? = (entries[key] as? JsonNum)?.toLongOrNull()
        fun int(key: String): Int? = long(key)?.toInt()
        fun float(key: String): Float? = (entries[key] as? JsonNum)?.value?.toFloat()
        fun double(key: String): Double? = (entries[key] as? JsonNum)?.value
        fun bool(key: String): Boolean? = (entries[key] as? JsonBool)?.value
        fun obj(key: String): JsonObj? = entries[key] as? JsonObj
        fun arr(key: String): List<JsonValue>? = (entries[key] as? JsonArr)?.items
        fun isNullOrMissing(key: String): Boolean = entries[key] == null || entries[key] is JsonNull
    }

    data class JsonArr(val items: List<JsonValue>) : JsonValue
    data class JsonStr(val value: String) : JsonValue
    data class JsonNum(val value: Double, val rawLong: Long? = null) : JsonValue {
        fun toLongOrNull(): Long? = rawLong ?: if (value.isFinite() && value % 1.0 == 0.0) {
            value.toLong()
        } else {
            null
        }
    }

    data class JsonBool(val value: Boolean) : JsonValue
    data object JsonNull : JsonValue
}

object MinimalJson {

    fun parse(raw: String): Result<JsonValue> = runCatching {
        if (raw.isBlank()) {
            throw IllegalArgumentException("Arquivo JSON vazio.")
        }
        val parser = Parser(raw)
        val value = parser.parseValue()
        parser.skipWhitespace()
        if (!parser.isAtEnd()) {
            throw IllegalArgumentException("Caracteres inesperados após o fim do JSON na posição ${parser.pos}.")
        }
        value
    }

    fun stringify(value: JsonValue, indentStep: Int = 2): String {
        val sb = StringBuilder(256)
        writeValue(sb, value, depth = 0, indentStep = indentStep)
        return sb.toString()
    }

    fun jsonObjOf(vararg pairs: Pair<String, JsonValue?>): JsonValue.JsonObj {
        val map = LinkedHashMap<String, JsonValue>(pairs.size)
        for ((k, v) in pairs) {
            map[k] = v ?: JsonValue.JsonNull
        }
        return JsonValue.JsonObj(map)
    }

    fun of(value: String?): JsonValue = value?.let { JsonValue.JsonStr(it) } ?: JsonValue.JsonNull
    fun of(value: Long?): JsonValue = value?.let { JsonValue.JsonNum(it.toDouble(), it) } ?: JsonValue.JsonNull
    fun of(value: Int?): JsonValue = value?.let { JsonValue.JsonNum(it.toDouble(), it.toLong()) } ?: JsonValue.JsonNull
    fun of(value: Float?): JsonValue = value?.let {
        if (it.isFinite()) JsonValue.JsonNum(it.toDouble()) else JsonValue.JsonNull
    } ?: JsonValue.JsonNull

    fun of(value: Double?): JsonValue = value?.let {
        if (it.isFinite()) JsonValue.JsonNum(it) else JsonValue.JsonNull
    } ?: JsonValue.JsonNull

    fun of(value: Boolean?): JsonValue = value?.let { JsonValue.JsonBool(it) } ?: JsonValue.JsonNull
    fun arr(items: List<JsonValue>): JsonValue.JsonArr = JsonValue.JsonArr(items)

    private fun writeValue(sb: StringBuilder, value: JsonValue, depth: Int, indentStep: Int) {
        when (value) {
            is JsonValue.JsonNull -> sb.append("null")
            is JsonValue.JsonBool -> sb.append(if (value.value) "true" else "false")
            is JsonValue.JsonNum -> {
                if (value.rawLong != null) {
                    sb.append(value.rawLong)
                } else if (value.value.isFinite()) {
                    sb.append(value.value)
                } else {
                    sb.append("null")
                }
            }
            is JsonValue.JsonStr -> writeEscapedString(sb, value.value)
            is JsonValue.JsonArr -> {
                if (value.items.isEmpty()) {
                    sb.append("[]")
                    return
                }
                val pretty = indentStep > 0
                sb.append('[')
                value.items.forEachIndexed { idx, item ->
                    if (pretty) {
                        sb.append('\n')
                        appendIndent(sb, (depth + 1) * indentStep)
                    }
                    writeValue(sb, item, depth + 1, indentStep)
                    if (idx < value.items.lastIndex) sb.append(',')
                }
                if (pretty) {
                    sb.append('\n')
                    appendIndent(sb, depth * indentStep)
                }
                sb.append(']')
            }
            is JsonValue.JsonObj -> {
                if (value.entries.isEmpty()) {
                    sb.append("{}")
                    return
                }
                val pretty = indentStep > 0
                sb.append('{')
                val iter = value.entries.entries.iterator()
                while (iter.hasNext()) {
                    val (k, v) = iter.next()
                    if (pretty) {
                        sb.append('\n')
                        appendIndent(sb, (depth + 1) * indentStep)
                    }
                    writeEscapedString(sb, k)
                    sb.append(if (pretty) ": " else ":")
                    writeValue(sb, v, depth + 1, indentStep)
                    if (iter.hasNext()) sb.append(',')
                }
                if (pretty) {
                    sb.append('\n')
                    appendIndent(sb, depth * indentStep)
                }
                sb.append('}')
            }
        }
    }

    private fun appendIndent(sb: StringBuilder, spaces: Int) {
        repeat(spaces) { sb.append(' ') }
    }

    private fun writeEscapedString(sb: StringBuilder, s: String) {
        sb.append('"')
        for (ch in s) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (ch.code < 0x20) {
                    sb.append(String.format("\\u%04x", ch.code))
                } else {
                    sb.append(ch)
                }
            }
        }
        sb.append('"')
    }

    private class Parser(private val src: String) {
        var pos: Int = 0
            private set

        fun isAtEnd(): Boolean = pos >= src.length

        fun skipWhitespace() {
            while (pos < src.length) {
                when (src[pos]) {
                    ' ', '\t', '\n', '\r' -> pos++
                    else -> return
                }
            }
        }

        fun parseValue(): JsonValue {
            skipWhitespace()
            if (isAtEnd()) throw IllegalArgumentException("JSON truncado na posição $pos.")
            return when (val ch = src[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> JsonValue.JsonStr(parseString())
                't' -> {
                    expectLiteral("true")
                    JsonValue.JsonBool(true)
                }
                'f' -> {
                    expectLiteral("false")
                    JsonValue.JsonBool(false)
                }
                'n' -> {
                    expectLiteral("null")
                    JsonValue.JsonNull
                }
                '-', in '0'..'9' -> parseNumber()
                else -> throw IllegalArgumentException("Token inválido '$ch' na posição $pos.")
            }
        }

        private fun parseObject(): JsonValue.JsonObj {
            pos++ // '{'
            skipWhitespace()
            val map = LinkedHashMap<String, JsonValue>()
            if (!isAtEnd() && src[pos] == '}') {
                pos++
                return JsonValue.JsonObj(map)
            }
            while (true) {
                skipWhitespace()
                if (isAtEnd() || src[pos] != '"') {
                    throw IllegalArgumentException("Esperada chave string no objeto na posição $pos.")
                }
                val key = parseString()
                skipWhitespace()
                if (isAtEnd() || src[pos] != ':') {
                    throw IllegalArgumentException("Esperado ':' após chave '$key' na posição $pos.")
                }
                pos++
                val value = parseValue()
                map[key] = value
                skipWhitespace()
                if (isAtEnd()) throw IllegalArgumentException("Objeto JSON não fechado.")
                when (src[pos]) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return JsonValue.JsonObj(map)
                    }
                    else -> throw IllegalArgumentException("Esperado ',' ou '}' na posição $pos.")
                }
            }
        }

        private fun parseArray(): JsonValue.JsonArr {
            pos++ // '['
            skipWhitespace()
            val list = ArrayList<JsonValue>()
            if (!isAtEnd() && src[pos] == ']') {
                pos++
                return JsonValue.JsonArr(list)
            }
            while (true) {
                list.add(parseValue())
                skipWhitespace()
                if (isAtEnd()) throw IllegalArgumentException("Array JSON não fechado.")
                when (src[pos]) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return JsonValue.JsonArr(list)
                    }
                    else -> throw IllegalArgumentException("Esperado ',' ou ']' na posição $pos.")
                }
            }
        }

        private fun parseString(): String {
            pos++ // '"'
            val sb = StringBuilder()
            while (pos < src.length) {
                val ch = src[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= src.length) throw IllegalArgumentException("Escape incompleto no fim da string.")
                        when (val esc = src[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > src.length) throw IllegalArgumentException("Escape unicode incompleto na posição $pos.")
                                val hex = src.substring(pos, pos + 4)
                                pos += 4
                                val code = hex.toIntOrNull(16)
                                    ?: throw IllegalArgumentException("Unicode inválido '\\u$hex'.")
                                sb.append(code.toChar())
                            }
                            else -> throw IllegalArgumentException("Escape inválido '\\$esc' na posição $pos.")
                        }
                    }
                    else -> {
                        if (ch.code < 0x20) {
                            throw IllegalArgumentException("Caractere de controle não escapado na posição ${pos - 1}.")
                        }
                        sb.append(ch)
                    }
                }
            }
            throw IllegalArgumentException("String JSON não fechada.")
        }

        private fun parseNumber(): JsonValue.JsonNum {
            val start = pos
            if (src[pos] == '-') pos++
            if (pos >= src.length) throw IllegalArgumentException("Número inválido na posição $start.")
            if (src[pos] == '0') {
                pos++
            } else if (src[pos] in '1'..'9') {
                while (pos < src.length && src[pos] in '0'..'9') pos++
            } else {
                throw IllegalArgumentException("Número inválido na posição $pos.")
            }

            var isFloat = false
            if (pos < src.length && src[pos] == '.') {
                isFloat = true
                pos++
                val fracStart = pos
                while (pos < src.length && src[pos] in '0'..'9') pos++
                if (pos == fracStart) throw IllegalArgumentException("Fração decimal inválida na posição $pos.")
            }
            if (pos < src.length && (src[pos] == 'e' || src[pos] == 'E')) {
                isFloat = true
                pos++
                if (pos < src.length && (src[pos] == '+' || src[pos] == '-')) pos++
                val expStart = pos
                while (pos < src.length && src[pos] in '0'..'9') pos++
                if (pos == expStart) throw IllegalArgumentException("Expoente numérico inválido na posição $pos.")
            }

            val token = src.substring(start, pos)
            return if (!isFloat) {
                val asLong = token.toLongOrNull()
                val asDouble = token.toDoubleOrNull()
                    ?: throw IllegalArgumentException("Número inválido '$token'.")
                JsonValue.JsonNum(asDouble, asLong)
            } else {
                val asDouble = token.toDoubleOrNull()
                    ?: throw IllegalArgumentException("Número inválido '$token'.")
                if (!asDouble.isFinite()) throw IllegalArgumentException("Número fora do intervalo '$token'.")
                JsonValue.JsonNum(asDouble, null)
            }
        }

        private fun expectLiteral(lit: String) {
            if (!src.startsWith(lit, pos)) {
                throw IllegalArgumentException("Esperado '$lit' na posição $pos.")
            }
            pos += lit.length
        }
    }
}
