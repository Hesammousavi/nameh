package org.fossify.messages.classifier

import java.io.File
import java.util.Base64
import org.junit.Assume.assumeNotNull
import org.junit.Test

/**
 * Developer tool, not a real test: runs [SmsClassifier] over your own exported SMS and writes a report that is safe
 * to read and share, because digits, amounts and links are masked and personal numbers are never included.
 *
 * It does nothing unless both environment variables are set:
 *   NAMEH_SMS_TSV     input, one message per line: address TAB base64(utf-8 body) TAB date
 *   NAMEH_REPORT_PATH output report
 * Never commit the input file.
 */
class CorpusReportTest {
    private data class Row(val address: String, val body: String, val result: ClassificationResult)

    @Test
    fun writeReport() {
        val input = System.getenv("NAMEH_SMS_TSV")
        val output = System.getenv("NAMEH_REPORT_PATH")
        assumeNotNull(input, output)

        val rows = File(input).readLines().mapNotNull { line ->
            val parts = line.split('\t')
            if (parts.size < 2) return@mapNotNull null
            val body = String(Base64.getDecoder().decode(parts[1]), Charsets.UTF_8)
            Row(parts[0], body, SmsClassifier.classify(parts[0], body))
        }
        File(output).writeText(buildReport(rows))
    }

    private fun buildReport(rows: List<Row>): String = buildString {
        appendLine("TOTAL automated messages: ${rows.size}")
        appendLine()
        appendLine("== by outcome")
        rows.groupingBy { label(it.result) }.eachCount().entries.sortedByDescending { it.value }
            .forEach { appendLine("${it.value}\t${it.key}") }

        appendLine()
        appendLine("== top senders (masked): count | outcome mix")
        rows.groupBy { maskSender(it.address) }.entries.sortedByDescending { it.value.size }.take(SENDERS)
            .forEach { (sender, list) ->
                val mix = list.groupingBy { label(it.result) }.eachCount().entries.sortedByDescending { it.value }
                    .joinToString(", ") { "${it.key}=${it.value}" }
                appendLine("${list.size}\t$sender\t$mix")
            }

        section("PROMO sample (one per sender)") { rows.filter { it.result.category == SmsCategory.PROMO } }
        appendLine()
        appendLine("== PROMO via opt-out that also mention service words (tail of text)")
        val serviceWords = listOf("رمز", "کد", "با موفقیت", "واریز", "برداشت", "مانده", "صورتحساب", "قبض")
        val optOutButService = rows.filter {
            val text = TextNormalizer.normalize(it.body)
            it.result.reasons.firstOrNull() == "opt_out" && serviceWords.any { w -> text.contains(w) }
        }
        appendLine("(${optOutButService.size} messages)")
        optOutButService.distinctBy { maskSender(it.address) }.take(SAMPLE).forEach {
            appendLine("[${maskSender(it.address)}] ...${mask(it.body).takeLast(TAIL)}")
        }

        section("OTP sample") { rows.filter { it.result.subtype == SmsSubtype.OTP } }
        section("TRANSACTION sample") { rows.filter { it.result.subtype == SmsSubtype.TRANSACTION } }
        section("SUSPECT: SERVICE only because the sender looks automated (possible missed promos)", SUSPECT_SAMPLE) {
            rows.filter { it.result.category == SmsCategory.SERVICE && it.result.reasons.firstOrNull() == "sender" }
        }
        section("BORDERLINE promos (score below $BORDERLINE_SCORE)", SUSPECT_SAMPLE) {
            rows.filter { it.result.category == SmsCategory.PROMO && it.result.score < BORDERLINE_SCORE }
        }
    }

    private fun StringBuilder.section(title: String, limit: Int = SAMPLE, pick: () -> List<Row>) {
        appendLine()
        appendLine("== $title")
        val picked = pick()
        appendLine("(${picked.size} messages)")
        picked.distinctBy { maskSender(it.address) + mask(it.body).take(DEDUPE_PREFIX) }
            .distinctBy { maskSender(it.address) }
            .let { perSender ->
                if (perSender.size >= limit) perSender else picked.distinctBy { mask(it.body).take(DEDUPE_PREFIX) }
            }
            .take(limit)
            .forEach { appendLine("[${maskSender(it.address)}] ${mask(it.body).take(MAX_TEXT)}") }
    }

    private fun label(result: ClassificationResult): String =
        if (result.subtype != SmsSubtype.NONE) "${result.category}/${result.subtype}" else result.category.name

    /** Numeric sender ids keep their first four digits, alphanumeric ids are kept as they are. */
    private fun maskSender(address: String): String {
        if (address.any { it.isLetter() }) return address
        return address.take(KEEP_DIGITS) + "#".repeat((address.length - KEEP_DIGITS).coerceAtLeast(0))
    }

    /** Names appear next to greetings and titles; mask the words around those so the report stays shareable. */
    private fun maskNames(text: String): String {
        return text
            .replace(Regex("(\\S+(?:\\s+\\S+){0,2})\\s+(عزیز|گرامی|جان|محترم)"), "<N> $2")
            .replace(
                Regex(
                    "(آقای|خانم|جناب|دکتر|مودی|سهامدار|شهروند|نام)" +
                        "\\s*(گرامی|محترم)?\\s*[،؛:]?\\s*(\\S+(?:\\s+\\S+){0,2})"
                ),
                "$1 <N>"
            )
    }

    private fun mask(text: String): String {
        return maskNames(text)
            .replace(URL_PATTERN, "<URL>")
            .replace(Regex("[0-9\\u06F0-\\u06F9\\u0660-\\u0669]"), "#")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private companion object {
        val URL_PATTERN = Regex(
            "(https?://|www\\.)\\S+|\\b[\\w-]+\\.(ir|com|app|me|link|net|org)\\S*",
            RegexOption.IGNORE_CASE
        )
        const val SENDERS = 40
        const val SAMPLE = 30
        const val SUSPECT_SAMPLE = 80
        const val BORDERLINE_SCORE = 5
        const val MAX_TEXT = 150
        const val DEDUPE_PREFIX = 40
        const val KEEP_DIGITS = 4
        const val TAIL = 110
    }
}
