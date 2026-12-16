package io.github.vahuaer.vahqq.ui.screen.chat

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink

/** http(s) 链接与裸域名（www. 开头）的粗略匹配，末尾标点会被修剪。 */
private val UrlRegex = Regex(
    """(https?://[^\s<>"“”‘’（）()【】\[\]{}，。！？；：、]+|(?<![\w.])www\.[^\s<>"“”‘’（）()【】\[\]{}，。！？；：、]+)""",
    RegexOption.IGNORE_CASE,
)

/**
 * `@昵称` 的粗略匹配：QQ 的 @ 文本形如「@昵称 」（后面跟一个空格）。
 * 昵称里可能有空格，所以只吃到常见分隔符为止，交给下面的修剪逻辑。
 */
private val MentionRegex = Regex("""@[^\\s@，。！？；：、]{1,40}""")

/**
 * 手机号：11 位大陆手机（可带 +86 / 分隔符），或区号开头的固话（0 开头 10~12 位）。
 * 前后不能紧邻数字，避免把长数字串切一半。
 */
private val PhoneRegex = Regex(
    """(?<!\d)(?:\+?86[-\s]?)?(?:1[3-9]\d{9}|0\d{2,3}[-\s]?\d{7,8})(?!\d)""",
)

/** QQ 号：5~12 位纯数字，首位非 0。 */
private val QqNumberRegex = Regex("""(?<!\d)[1-9]\d{4,11}(?!\d)""")

private val TrailingPunctuation = charArrayOf('.', ',', ';', ':', '!', '?', ')', ']', '}', '。', '，', '；', '：', '！', '？', '、')

/** 文本里被识别出来的片段类型，决定着色和点击行为。 */
internal enum class LinkSpanKind {
    /** http(s) / 裸域名 */
    URL,

    /** `@昵称` */
    MENTION,

    /** 疑似 QQ 号 */
    QQ,

    /** 疑似电话号码 */
    PHONE,
}

private class LinkSpan(val range: IntRange, val kind: LinkSpanKind)

/**
 * 把文本里的 URL 变成可点击链接；点击由 [io.github.vahuaer.vahqq.ui.util.ExternalLink] 处理
 * （非 QQ 链接走系统浏览器，QQ 链接走 QQ 自己的浏览器）。
 * 链接颜色需要与气泡内容色有对比度，否则自己的蓝色气泡上看不见。
 *
 * 另外还会识别 `@昵称` 与「疑似 QQ 号 / 电话号码」：[mentionColor]、[numberColor] 非空时着色，
 * 配合 [onMention]、[onNumber] 才可点。
 */
internal fun linkifyContent(
    text: String,
    linkColor: Color,
    /** 非 null 时把 `@昵称` 也着色（一般传气泡里的强调色）；配合 [onMention] 才可点。 */
    mentionColor: Color? = null,
    /** 点击 `@昵称` 的回调，参数是去掉 `@` 的昵称。 */
    onMention: ((String) -> Unit)? = null,
    /**
     * 消息元素里带的 `@昵称` 原文（可能含空格，如 `@[X7p长续航] meowjiao`）。
     * 非空时以它为准做精确匹配，正则在它之外兜底。
     */
    mentionDisplays: List<String> = emptyList(),
    /** 非 null 时把疑似 QQ 号 / 电话号码着色；配合 [onNumber] 才可点。 */
    numberColor: Color? = null,
    /** 点击数字的回调，参数是数字本身（去掉空格与分隔符）与识别出的类型。 */
    onNumber: ((String, LinkSpanKind) -> Unit)? = null,
): AnnotatedString {
    if (text.isEmpty()) return AnnotatedString(text)
    val spans = ArrayList<LinkSpan>()
    // 1) @ 昵称（优先占位，URL/数字都不能跨过它）
    if (mentionColor != null && onMention != null) {
        // 先按元素里的原文精确匹配（昵称可能带空格），再让正则兜底补漏。
        val exact = ArrayList<IntRange>()
        for (display in mentionDisplays) {
            if (display.isBlank()) continue
            var from = 0
            while (true) {
                val idx = text.indexOf(display, from)
                if (idx < 0) break
                exact.add(idx until idx + display.length)
                from = idx + display.length
            }
        }
        exact.forEach { spans.add(LinkSpan(it, LinkSpanKind.MENTION)) }
        MentionRegex.findAll(text).forEach { match ->
            val overlaps = exact.any { it.first <= match.range.last && match.range.first <= it.last }
            if (!overlaps) spans.add(LinkSpan(match.range, LinkSpanKind.MENTION))
        }
    }
    // 2) URL
    UrlRegex.findAll(text).forEach { spans.add(LinkSpan(it.range, LinkSpanKind.URL)) }
    // 3) 数字（电话优先，再 QQ 号），跳过与已有片段重叠的部分
    val numberEnabled = numberColor != null && onNumber != null
    if (numberEnabled) {
        fun overlapsExisting(range: IntRange) =
            spans.any { it.range.first <= range.last && range.first <= it.range.last }
        val phones = ArrayList<IntRange>()
        PhoneRegex.findAll(text).forEach { match ->
            if (!overlapsExisting(match.range)) {
                phones.add(match.range)
                spans.add(LinkSpan(match.range, LinkSpanKind.PHONE))
            }
        }
        QqNumberRegex.findAll(text).forEach { match ->
            val inPhone = phones.any { it.first <= match.range.last && match.range.first <= it.last }
            if (!inPhone && !overlapsExisting(match.range)) {
                spans.add(LinkSpan(match.range, LinkSpanKind.QQ))
            }
        }
    }
    spans.sortBy { it.range.first }
    return buildAnnotatedString {
        var cursor = 0
        for (span in spans) {
            val range = span.range
            if (range.first < cursor) continue
            if (range.last >= text.length) continue
            if (range.first > cursor) append(text.substring(cursor, range.first))
            val raw = text.substring(range.first, range.last + 1)
            when (span.kind) {
                LinkSpanKind.MENTION -> withLink(
                    LinkAnnotation.Clickable(
                        tag = raw,
                        styles = TextLinkStyles(
                            style = SpanStyle(
                                color = mentionColor!!,
                                fontWeight = FontWeight.Medium,
                            ),
                        ),
                        linkInteractionListener = { onMention?.invoke(raw.removePrefix("@")) },
                    ),
                ) {
                    append(raw)
                }

                LinkSpanKind.QQ, LinkSpanKind.PHONE -> {
                    val kind = span.kind
                    withLink(
                        LinkAnnotation.Clickable(
                            tag = raw,
                            styles = TextLinkStyles(
                                style = SpanStyle(
                                    color = numberColor!!,
                                    fontWeight = FontWeight.Medium,
                                    // 自己的蓝气泡上只有浅色不够显眼，加下划线提示可点。
                                    textDecoration = TextDecoration.Underline,
                                ),
                            ),
                            linkInteractionListener = {
                                onNumber?.invoke(raw.filter { it.isDigit() || it == '+' }, kind)
                            },
                        ),
                    ) {
                        append(raw)
                    }
                }

                LinkSpanKind.URL -> {
                    val trimmed = raw.trimEnd(*TrailingPunctuation)
                    if (trimmed.isEmpty()) {
                        append(raw)
                    } else {
                        val url = if (trimmed.startsWith("http", ignoreCase = true)) {
                            trimmed
                        } else {
                            "https://$trimmed"
                        }
                        withLink(
                            LinkAnnotation.Url(
                                url = url,
                                styles = TextLinkStyles(
                                    style = SpanStyle(
                                        color = linkColor,
                                        fontWeight = FontWeight.Medium,
                                        textDecoration = TextDecoration.Underline,
                                    ),
                                ),
                            ),
                        ) {
                            append(trimmed)
                        }
                        if (trimmed.length < raw.length) append(raw.substring(trimmed.length))
                    }
                }
            }
            cursor = range.last + 1
        }
        if (cursor < text.length) append(text.substring(cursor))
    }
}

/** 让 Text 里的 LinkAnnotation 点击走 [io.github.vahuaer.vahqq.ui.util.ExternalLink]。 */
internal fun openLinkHandler(context: android.content.Context): androidx.compose.ui.platform.UriHandler =
    object : androidx.compose.ui.platform.UriHandler {
        override fun openUri(uri: String) {
            io.github.vahuaer.vahqq.ui.util.ExternalLink.open(context, uri)
        }
    }
