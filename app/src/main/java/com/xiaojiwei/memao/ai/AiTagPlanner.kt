package com.xiaojiwei.memao.ai

import com.xiaojiwei.memao.domain.DomainRules
import com.xiaojiwei.memao.model.TagCount
import org.commonmark.ext.task.list.items.TaskListItemsExtension
import org.commonmark.node.Code
import org.commonmark.node.FencedCodeBlock
import org.commonmark.node.Heading
import org.commonmark.node.HtmlBlock
import org.commonmark.node.HtmlInline
import org.commonmark.node.Image
import org.commonmark.node.IndentedCodeBlock
import org.commonmark.node.Link
import org.commonmark.node.Node
import org.commonmark.node.Text
import org.commonmark.parser.IncludeSourceSpans
import org.commonmark.parser.Parser

data class TagInsertion(
    val id: String,
    val tag: String,
    val range: IntRange,
    val originalSlice: String,
    val addLeadingSpace: Boolean,
    val addTrailingSpace: Boolean,
)

object AiTagPlanner {
    private const val MAX_EXISTING_TAGS_FOR_PROMPT = 50
    private const val MAX_SUGGESTED_TAGS = 5
    private const val MAX_TAG_LENGTH = 30

    private val SINGLE_LEVEL_TAG = Regex("""^[\p{L}\p{N}_-]+$""")
    private val EXISTING_TAG_TOKEN = Regex("""(?<![\p{L}\p{N}_/#])#([\p{L}\p{N}_/-]+)(?=$|[^\p{L}\p{N}_/-])""")
    private val SETEXT_UNDERLINE = Regex("""=+|-+""")
    private val markdownParser = Parser.builder()
        .extensions(listOf(TaskListItemsExtension.create()))
        .includeSourceSpans(IncludeSourceSpans.BLOCKS_AND_INLINES)
        .build()

    fun prepareExistingTags(
        source: String,
        existingTags: List<TagCount>,
        limit: Int = MAX_EXISTING_TAGS_FOR_PROMPT,
    ): List<String> {
        if (limit <= 0 || existingTags.isEmpty()) return emptyList()
        val normalizedSource = normalizeLineEndings(source)
        val presentInSource = extractFoldedTags(normalizedSource)
        val candidates = existingTags
            .sortedWith(compareByDescending<TagCount> { it.count }.thenBy { it.tag })
            .map { it.tag.trim().removePrefix("#") }
            .filter { isValidSingleLevelTag(it) && DomainRules.asciiFold(it) !in presentInSource }
            .distinctBy { DomainRules.asciiFold(it) }
        if (candidates.isEmpty()) return emptyList()

        val safeRanges = collectNonHeadingSafeRanges(normalizedSource)
        val matchedInBody = mutableListOf<String>()
        val others = mutableListOf<String>()
        for (tag in candidates) {
            if (findFirstMatch(normalizedSource, safeRanges, emptyList(), tag) != null) {
                matchedInBody += tag
            } else {
                others += tag
            }
        }
        return (matchedInBody + others).take(limit)
    }

    fun plan(
        body: String,
        suggestedTags: List<String>,
        existingTags: List<String>,
    ): List<TagInsertion> {
        val normalizedBody = normalizeLineEndings(body)
        if (normalizedBody.isBlank() || suggestedTags.isEmpty()) return emptyList()

        val existingByFolded = LinkedHashMap<String, String>()
        for (raw in existingTags) {
            val cleaned = cleanTag(raw) ?: continue
            existingByFolded.putIfAbsent(DomainRules.asciiFold(cleaned), cleaned)
        }

        val usedFolded = extractFoldedTags(normalizedBody).toMutableSet()
        val cleanedSuggestions = suggestedTags
            .mapNotNull(::cleanTag)
            .map { existingByFolded[DomainRules.asciiFold(it)] ?: it }
            .distinctBy { DomainRules.asciiFold(it) }
            .filter { DomainRules.asciiFold(it) !in usedFolded }
            .take(MAX_SUGGESTED_TAGS)
        if (cleanedSuggestions.isEmpty()) return emptyList()

        val safeRanges = collectNonHeadingSafeRanges(normalizedBody)
        if (safeRanges.isEmpty()) return emptyList()

        val occupied = mutableListOf<IntRange>()
        val planned = mutableListOf<TagInsertion>()
        for (tag in cleanedSuggestions.sortedByDescending { it.length }) {
            val folded = DomainRules.asciiFold(tag)
            if (folded in usedFolded) continue
            val match = findFirstMatch(normalizedBody, safeRanges, occupied, tag) ?: continue
            val start = match.first
            val endExclusive = match.last + 1
            occupied += match
            usedFolded += folded
            planned += TagInsertion(
                id = "",
                tag = tag,
                range = match,
                originalSlice = normalizedBody.substring(start, endExclusive),
                addLeadingSpace = start > 0 && !normalizedBody[start - 1].isWhitespace(),
                addTrailingSpace = endExclusive < normalizedBody.length && isTagContinuationChar(normalizedBody[endExclusive]),
            )
        }

        return planned
            .sortedBy { it.range.first }
            .mapIndexed { index, item -> item.copy(id = "ai_tag:$index:${item.tag}") }
    }

    fun render(
        body: String,
        insertions: List<TagInsertion>,
        dismissedIds: Set<String> = emptySet(),
    ): String {
        val active = insertions
            .filter { it.id !in dismissedIds }
            .sortedByDescending { it.range.first }
        if (active.isEmpty()) return body
        val result = StringBuilder(body)
        for (item in active) {
            val replacement = buildString {
                if (item.addLeadingSpace) append(' ')
                append('#')
                append(item.tag)
                if (item.addTrailingSpace) append(' ')
            }
            result.replace(item.range.first, item.range.last + 1, replacement)
        }
        return result.toString()
    }

    private fun normalizeLineEndings(value: String): String =
        value.replace("\r\n", "\n").replace("\r", "\n")

    private fun cleanTag(raw: String): String? {
        val candidate = raw.trim().removePrefix("#").trim()
        return candidate.takeIf(::isValidSingleLevelTag)
    }

    private fun isValidSingleLevelTag(tag: String): Boolean =
        tag.isNotEmpty() && tag.length <= MAX_TAG_LENGTH && SINGLE_LEVEL_TAG.matches(tag)

    private fun extractFoldedTags(text: String): Set<String> {
        val result = mutableSetOf<String>()
        DomainRules.extractTags(text).forEach { result += DomainRules.asciiFold(it) }
        EXISTING_TAG_TOKEN.findAll(text).forEach { result += DomainRules.asciiFold(it.groupValues[1]) }
        return result
    }

    private fun collectNonHeadingSafeRanges(body: String): List<IntRange> {
        val lines = body.split('\n')
        val lineStarts = IntArray(lines.size)
        var offset = 0
        for (i in lines.indices) {
            lineStarts[i] = offset
            offset += lines[i].length + 1
        }
        val excludedTagRanges = EXISTING_TAG_TOKEN.findAll(body).map { it.range }.toList()
        val rawRanges = mutableListOf<IntRange>()

        fun visit(node: Node) {
            when (node) {
                is FencedCodeBlock, is IndentedCodeBlock, is HtmlBlock, is Code, is HtmlInline, is Link, is Image -> return
                is Heading -> {
                    val raw = sourceOf(node, lines)
                    val isSetext = raw.lines().drop(1).any { SETEXT_UNDERLINE.matches(it.trim()) }
                    if (!isSetext) return
                }
                is Text -> {
                    for (span in node.sourceSpans) {
                        val lineStart = lineStarts.getOrNull(span.lineIndex) ?: continue
                        val start = (lineStart + span.columnIndex).coerceIn(0, body.length)
                        val endExclusive = (start + span.length).coerceIn(start, body.length)
                        if (endExclusive > start) {
                            rawRanges += start until endExclusive
                        }
                    }
                    return
                }
            }
            var child = node.firstChild
            while (child != null) {
                visit(child)
                child = child.next
            }
        }

        visit(markdownParser.parse(body))
        val merged = mergeRanges(rawRanges)
        return subtractRanges(merged, excludedTagRanges)
    }

    private fun sourceOf(node: Node, lines: List<String>): String = node.sourceSpans.joinToString("\n") { span ->
        lines.getOrNull(span.lineIndex)?.let { line ->
            val start = span.columnIndex.coerceIn(0, line.length)
            line.substring(start, (start + span.length).coerceAtMost(line.length))
        }.orEmpty()
    }

    private fun mergeRanges(ranges: List<IntRange>): List<IntRange> {
        if (ranges.isEmpty()) return emptyList()
        val sorted = ranges.sortedBy { it.first }
        val merged = mutableListOf(sorted.first())
        for (i in 1 until sorted.size) {
            val current = sorted[i]
            val previous = merged.last()
            if (current.first <= previous.last + 1) {
                merged[merged.lastIndex] = previous.first..maxOf(previous.last, current.last)
            } else {
                merged += current
            }
        }
        return merged
    }

    private fun subtractRanges(base: List<IntRange>, exclusions: List<IntRange>): List<IntRange> {
        if (base.isEmpty() || exclusions.isEmpty()) return base
        var current = base
        for (exclude in exclusions) {
            val next = mutableListOf<IntRange>()
            for (range in current) {
                if (exclude.last < range.first || exclude.first > range.last) {
                    next += range
                } else {
                    if (range.first < exclude.first) next += range.first until exclude.first
                    if (exclude.last < range.last) next += (exclude.last + 1)..range.last
                }
            }
            current = next
        }
        return current
    }

    private fun findFirstMatch(
        body: String,
        safeRanges: List<IntRange>,
        occupied: List<IntRange>,
        tag: String,
    ): IntRange? {
        val foldedTag = DomainRules.asciiFold(tag)
        val length = foldedTag.length
        if (length == 0) return null
        val requireLeftAsciiBoundary = isAsciiIdentifierChar(tag.first())
        val requireRightAsciiBoundary = isAsciiIdentifierChar(tag.last())

        for (safe in safeRanges) {
            val maxStart = safe.last - length + 1
            if (maxStart < safe.first) continue
            var start = safe.first
            while (start <= maxStart) {
                val endExclusive = start + length
                val slice = body.substring(start, endExclusive)
                if (DomainRules.asciiFold(slice) == foldedTag) {
                    val leftOk = !requireLeftAsciiBoundary || start == 0 || !isAsciiIdentifierChar(body[start - 1])
                    val rightOk = !requireRightAsciiBoundary || endExclusive == body.length || !isAsciiIdentifierChar(body[endExclusive])
                    val candidate = start until endExclusive
                    val overlaps = occupied.any { candidate.first <= it.last && it.first <= candidate.last }
                    if (leftOk && rightOk && !overlaps) {
                        return candidate
                    }
                }
                start++
            }
        }
        return null
    }

    private fun isAsciiIdentifierChar(ch: Char): Boolean =
        ch in 'a'..'z' || ch in 'A'..'Z' || ch in '0'..'9' || ch == '_'

    private fun isTagContinuationChar(ch: Char): Boolean =
        ch.isLetterOrDigit() || ch == '_' || ch == '-' || ch == '/'
}
