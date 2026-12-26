package com.xiaojiwei.memao.ai

enum class DiffOp { EQUAL, DELETE, INSERT }

data class DiffChunk(val op: DiffOp, val text: String)

object WordDiff {
    private const val MAX_MYERS_TOKENS = 6000

    fun diff(original: String, revised: String): List<DiffChunk> {
        val left = original.replace("\r\n", "\n").replace("\r", "\n")
        val right = revised.replace("\r\n", "\n").replace("\r", "\n")
        if (left == right) return if (left.isEmpty()) emptyList() else listOf(DiffChunk(DiffOp.EQUAL, left))
        val oldTokens = tokenize(left)
        val newTokens = tokenize(right)
        var prefix = 0
        val minSize = minOf(oldTokens.size, newTokens.size)
        while (prefix < minSize && oldTokens[prefix] == newTokens[prefix]) prefix++
        var suffix = 0
        while (
            suffix < minSize - prefix &&
            oldTokens[oldTokens.size - 1 - suffix] == newTokens[newTokens.size - 1 - suffix]
        ) suffix++
        val middleOld = oldTokens.subList(prefix, oldTokens.size - suffix)
        val middleNew = newTokens.subList(prefix, newTokens.size - suffix)
        val raw = mutableListOf<DiffChunk>()
        if (prefix > 0) raw += DiffChunk(DiffOp.EQUAL, oldTokens.subList(0, prefix).joinToString(""))
        when {
            middleOld.isEmpty() && middleNew.isNotEmpty() ->
                raw += DiffChunk(DiffOp.INSERT, middleNew.joinToString(""))
            middleNew.isEmpty() && middleOld.isNotEmpty() ->
                raw += DiffChunk(DiffOp.DELETE, middleOld.joinToString(""))
            middleOld.size + middleNew.size > MAX_MYERS_TOKENS -> {
                raw += DiffChunk(DiffOp.DELETE, middleOld.joinToString(""))
                raw += DiffChunk(DiffOp.INSERT, middleNew.joinToString(""))
            }
            middleOld.isNotEmpty() && middleNew.isNotEmpty() ->
                raw += myers(middleOld, middleNew)
        }
        if (suffix > 0) {
            raw += DiffChunk(DiffOp.EQUAL, oldTokens.subList(oldTokens.size - suffix, oldTokens.size).joinToString(""))
        }
        return normalize(raw)
    }

    internal fun tokenize(text: String): List<String> {
        val tokens = ArrayList<String>(text.length)
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            when {
                ch == '\n' -> {
                    tokens += "\n"
                    i++
                }
                ch == ' ' || ch == '\t' -> {
                    val start = i
                    while (i < text.length && (text[i] == ' ' || text[i] == '\t')) i++
                    tokens += text.substring(start, i)
                }
                isAsciiWordChar(ch) -> {
                    val start = i
                    while (i < text.length && isAsciiWordChar(text[i])) i++
                    tokens += text.substring(start, i)
                }
                else -> {
                    tokens += ch.toString()
                    i++
                }
            }
        }
        return tokens
    }

    private fun isAsciiWordChar(ch: Char): Boolean =
        ch in 'a'..'z' || ch in 'A'..'Z' || ch in '0'..'9' || ch == '_'

    private fun myers(a: List<String>, b: List<String>): List<DiffChunk> {
        val n = a.size
        val m = b.size
        val max = n + m
        val offset = max
        val v = IntArray(2 * max + 1)
        val trace = ArrayList<IntArray>()
        var foundD = max
        outer@ for (d in 0..max) {
            trace += v.copyOf()
            var k = -d
            while (k <= d) {
                val down = k == -d || (k != d && v[offset + k - 1] < v[offset + k + 1])
                var x = if (down) v[offset + k + 1] else v[offset + k - 1] + 1
                var y = x - k
                while (x < n && y < m && a[x] == b[y]) {
                    x++
                    y++
                }
                v[offset + k] = x
                if (x >= n && y >= m) {
                    foundD = d
                    break@outer
                }
                k += 2
            }
        }
        val reversed = ArrayList<DiffChunk>(n + m)
        var x = n
        var y = m
        for (d in foundD downTo 1) {
            val prevV = trace[d]
            val k = x - y
            val down = k == -d || (k != d && prevV[offset + k - 1] < prevV[offset + k + 1])
            val prevK = if (down) k + 1 else k - 1
            val prevX = prevV[offset + prevK]
            val prevY = prevX - prevK
            while (x > prevX && y > prevY) {
                reversed += DiffChunk(DiffOp.EQUAL, a[x - 1])
                x--
                y--
            }
            if (x == prevX) {
                reversed += DiffChunk(DiffOp.INSERT, b[y - 1])
                y--
            } else {
                reversed += DiffChunk(DiffOp.DELETE, a[x - 1])
                x--
            }
        }
        while (x > 0 && y > 0) {
            reversed += DiffChunk(DiffOp.EQUAL, a[x - 1])
            x--
            y--
        }
        reversed.reverse()
        return reversed
    }

    private fun normalize(chunks: List<DiffChunk>): List<DiffChunk> {
        val merged = mutableListOf<DiffChunk>()
        val deleted = StringBuilder()
        val inserted = StringBuilder()
        fun flushEdits() {
            if (deleted.isNotEmpty()) {
                merged += DiffChunk(DiffOp.DELETE, deleted.toString())
                deleted.clear()
            }
            if (inserted.isNotEmpty()) {
                merged += DiffChunk(DiffOp.INSERT, inserted.toString())
                inserted.clear()
            }
        }
        for (chunk in chunks) {
            if (chunk.text.isEmpty()) continue
            when (chunk.op) {
                DiffOp.EQUAL -> {
                    flushEdits()
                    val last = merged.lastOrNull()
                    if (last != null && last.op == DiffOp.EQUAL) {
                        merged[merged.lastIndex] = DiffChunk(DiffOp.EQUAL, last.text + chunk.text)
                    } else {
                        merged += chunk
                    }
                }
                DiffOp.DELETE -> deleted.append(chunk.text)
                DiffOp.INSERT -> inserted.append(chunk.text)
            }
        }
        flushEdits()
        return merged
    }
}
