package com.dsh.notes.ai

/**
 * 本地 Markdown 格式规范处理。
 *
 * 模型偶尔会写出「##标题」「-内容」这类**标记后缺空格**的写法 ——
 * 渲染器要求标记后必须有空格，于是整行会被当成普通段落，标题和列表都丢了。
 *
 * 这里在拿到模型响应之后、写入笔记之前做一次确定性的修补：
 *  - 逐行处理，跟踪围栏代码块状态，代码块里的内容一个字都不动；
 *  - 只补「明确缺失的必需空格」，不重组段落、不删正文、不补标题、不润色；
 *  - 幂等：已经规范的行不会被再改一次，重复处理结果完全一致。
 *
 * 刻意**不做**的事：不发第二次请求、不让模型自查、不改 title / summary /
 * key_points / action_items / tags。
 */
object MarkdownNormalizer {

    /** ATX 标题：行首最多 3 个空格 + 1~6 个 # + 紧接着一个非 # 非空白字符 */
    private val headingRegex = Regex("^([ ]{0,3})(#{1,6})([^#\\s].*)$")

    /** 待办：- 后面可能缺空格、方括号里可能空着、] 后面可能缺空格 */
    private val todoRegex = Regex("^(\\s*)-( *)\\[([ xX]?)](\\S.*)$")

    /** 无序列表：- 或 + 后面直接跟内容（没有空格） */
    private val bulletRegex = Regex("^(\\s*)([-+])([^\\s].*)$")

    fun normalize(source: String): String {
        if (source.isEmpty()) return source

        val lines = source.replace("\r\n", "\n").split("\n")
        val out = ArrayList<String>(lines.size)
        // 当前围栏的标记（``` 或 ~~~）；null 表示不在代码块里
        var fence: String? = null

        for (line in lines) {
            val trimmed = line.trimStart()
            val marker = when {
                trimmed.startsWith("```") -> "```"
                trimmed.startsWith("~~~") -> "~~~"
                else -> null
            }

            if (fence == null) {
                if (marker != null) {
                    // 围栏开始：这一行本身原样保留
                    fence = marker
                    out += line
                    continue
                }
                out += normalizeLine(line)
            } else {
                // 代码块内部：一律原样保留，只有同一种围栏才收尾
                if (marker == fence) fence = null
                out += line
            }
        }
        return out.joinToString("\n")
    }

    private fun normalizeLine(line: String): String {
        // 1) 标题标记后缺空格：##标题 → ## 标题
        headingRegex.find(line)?.let { match ->
            return match.groupValues[1] + match.groupValues[2] + " " + match.groupValues[3]
        }

        // 2) 待办标记缺空格：-[ ]内容 / - [ ]内容 / -[]内容 → - [ ] 内容
        todoRegex.find(line)?.let { match ->
            val mark = match.groupValues[3].ifBlank { " " }
            return match.groupValues[1] + "- [" + mark + "] " + match.groupValues[4]
        }

        // 3) 无序列表标记后缺空格：-内容 → - 内容
        bulletRegex.find(line)?.let { match ->
            val marker = match.groupValues[2]
            val rest = match.groupValues[3]
            if (isUnambiguousBullet(marker, rest)) {
                return match.groupValues[1] + marker + " " + rest
            }
        }

        return line
    }

    /**
     * 这一行到底是不是「漏了空格的列表项」，只认没有歧义的情况。
     *
     * 放过的写法（都不是列表，或者拿不准）：
     *  - `---` / `--` 这类分隔线与强调（下一个字符还是标记本身）；
     *  - `-5 度` 这种行首负数（补空格会把它变成列表项，改变语义）；
     *  - `-[…]`（方括号开头的留给待办规则，或者本来就是链接）。
     */
    private fun isUnambiguousBullet(marker: String, rest: String): Boolean {
        val next = rest.first()
        if (next == marker.first()) return false
        if (next.isDigit()) return false
        if (next == '[') return false
        return true
    }
}
