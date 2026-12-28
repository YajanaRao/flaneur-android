package com.yajanarao.flaneur.core

data class OtpMatch(
    val code: String,
    val formattedCode: String,
)

/**
 * Extracts 4–8 digit OTP / verification codes from incoming notifications,
 * rejecting currency amounts, dates, timestamps, phone numbers, and masked account/order IDs.
 */
object OtpExtractor {
    private val strongContextRegex = Regex(
        pattern = """\b(otp|one[\s-]?time[\s-]?(?:password|passcode|code|pin)|verification\s+code|verify\s+(?:code|your|account|login|identity)|passcode|security\s+code|login\s+code|sign[\s-]?in\s+code|auth(?:entication)?\s+code|confirmation\s+code|access\s+code|2fa|mfa|secret\s+code|mpin|tpin|verification\s+pin)\b""",
        option = RegexOption.IGNORE_CASE,
    )

    private val generalContextRegex = Regex(
        pattern = """\b(verify|verification|authenticate|login|sign[\s-]?in|passcode|otp|code|pin)\b""",
        option = RegexOption.IGNORE_CASE,
    )

    private val nonOtpCodeContextRegex = Regex(
        pattern = """\b(promo|coupon|discount|voucher|referral|zip|postal|pin\s*code|pincode|area|country|error|status|hs|ifsc|swift|branch|flight|gate|seat)\s+code\b|\bpincode\b""",
        option = RegexOption.IGNORE_CASE,
    )

    // Matches:
    // - Google-style G-123456
    // - Contiguous 4..8 digits
    // - Grouped 6-digit (123 456 / 123-456) or 8-digit (1234 5678 / 1234-5678)
    private val candidateRegex = Regex(
        """(?<![\dA-Za-z])(?:G-(\d{6})|(\d{3}[\s-]\d{3})|(\d{4}[\s-]\d{4})|(\d{4,8}))(?![\dA-Za-z])"""
    )

    private val currencyBeforeRegex = Regex(
        """(?i)(?:rs\.?|inr|usd|eur|gbp|cad|aud|aed|₹|\$|€|£|amount|amt\.?|paid|debited|credited|spent|price|total|balance|bal\.?|worth|of)\s*:?\s*$"""
    )

    private val currencyOrUnitAfterRegex = Regex(
        """(?i)^(?:\.\d{1,2}|/-|\s*(?:rs\.?|inr|usd|eur|gbp|₹|\$|€|£|%|am|pm|hrs?|hours?|mins?|minutes?|secs?|seconds?|kb|mb|gb|km|kg|ml)\b)"""
    )

    private val phoneBeforeRegex = Regex(
        """(?i)(?:\+\d{1,3}[\s-]?|\b(?:call|tel|phone|mobile|mob|contact|helpline|support|toll[\s-]?free|dial|whatsapp)\b[^.\n]{0,14}|\(\d{2,4}\)\s*|\b\d{3,6}[\s-])$"""
    )

    private val phoneAfterRegex = Regex(
        """^[\s-]\d{3,6}\b"""
    )

    private val dateOrTimeBeforeRegex = Regex(
        """(?i)(?:\d{1,4}[/:.-]$|\b(?:jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)\s*,?\s*$|\b(?:on|dated|date|year|since|until|till|before|after|expires?(?:\s+at|\s+on)?|valid\s+(?:till|until))\s*[:,-]?\s*$)"""
    )

    private val dateOrTimeAfterRegex = Regex(
        """(?i)^(?:[/:]\d{1,4}|-\d{1,2}(?:-\d{2,4})?|\s*(?:jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)\b)"""
    )

    private val accountOrRefBeforeRegex = Regex(
        """(?i)(?:(?:x{2,}|[*]{2,})\s*$|\b(?:a/c|ac|acct|account|card|ending(?:\s+in|\s+with)?|ended|order|ref(?:erence)?|txn|transaction|utr|rrn|invoice|ticket|booking|awb|tracking|id|no\.?|number|folio|policy|loan|emi|cvv)\s*(?:no\.?|#|id|:|is)?\s*$)"""
    )

    private val explicitOtpLabelBeforeRegex = Regex(
        """(?i)\b(?:otp|code|pin|passcode|password|use|enter)\b[^.\n]{0,16}$"""
    )

    private val explicitOtpLabelAfterRegex = Regex(
        """(?i)^\s*(?:is\s+(?:your|the)\s+(?:otp|verification|one[\s-]?time|login|sign[\s-]?in|security|auth|confirmation|secret|access|passcode|code|pin))"""
    )

    fun extract(title: String?, body: String?): OtpMatch? {
        val combined = listOfNotNull(
            title?.trim()?.takeIf { it.isNotEmpty() },
            body?.trim()?.takeIf { it.isNotEmpty() },
        ).joinToString(" ")
        return extract(combined)
    }

    fun extract(text: String): OtpMatch? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null

        val hasStrongContext = strongContextRegex.containsMatchIn(trimmed)
        if (!hasStrongContext) {
            if (!generalContextRegex.containsMatchIn(trimmed)) return null
            // If the only keyword was something like "promo code" or "pincode", reject.
            val cleaned = nonOtpCodeContextRegex.replace(trimmed, "")
            if (!generalContextRegex.containsMatchIn(cleaned)) return null
        }

        val keywordPositions = generalContextRegex.findAll(trimmed).map { it.range.first }.toList()

        data class ScoredCandidate(val digits: String, val score: Int, val index: Int)
        val candidates = ArrayList<ScoredCandidate>()

        for (match in candidateRegex.findAll(trimmed)) {
            val isGoogleStyle = match.groupValues[1].isNotEmpty()
            val raw = match.groupValues[1].ifEmpty {
                match.groupValues[2].ifEmpty {
                    match.groupValues[3].ifEmpty { match.groupValues[4] }
                }
            }
            val digits = raw.filter { it.isDigit() }
            if (digits.length !in 4..8) continue

            val start = match.range.first
            val end = match.range.last + 1
            val before = trimmed.substring((start - 36).coerceAtLeast(0), start)
            val after = trimmed.substring(end, (end + 28).coerceAtMost(trimmed.length))

            if (!isGoogleStyle) {
                if (currencyBeforeRegex.containsMatchIn(before)) continue
                if (currencyOrUnitAfterRegex.containsMatchIn(after)) continue
                if (phoneBeforeRegex.containsMatchIn(before)) continue
                if (phoneAfterRegex.containsMatchIn(after)) continue
                if (dateOrTimeBeforeRegex.containsMatchIn(before)) continue
                if (dateOrTimeAfterRegex.containsMatchIn(after)) continue
                if (accountOrRefBeforeRegex.containsMatchIn(before)) continue
                // Reject hyphen-separated numbers that look like 10-digit phone tails or date parts
                if (start > 0 && trimmed[start - 1] == '-' && start >= 2 && trimmed[start - 2].isDigit()) continue
                if (end < trimmed.length && trimmed[end] == '-' && end + 1 < trimmed.length && trimmed[end + 1].isDigit()) continue
                // Reject standalone 4-digit year unless explicitly labeled as OTP/code
                val numericValue = digits.toIntOrNull()
                if (digits.length == 4 && numericValue != null && numericValue in 1900..2099) {
                    val explicitlyLabeled = explicitOtpLabelBeforeRegex.containsMatchIn(before) ||
                        explicitOtpLabelAfterRegex.containsMatchIn(after)
                    if (!explicitlyLabeled) continue
                }
            }

            var score = 0
            if (isGoogleStyle) score += 40
            if (explicitOtpLabelBeforeRegex.containsMatchIn(before)) score += 30
            if (explicitOtpLabelAfterRegex.containsMatchIn(after)) score += 30
            if (digits.length == 6) score += 12 else if (digits.length in 4..8) score += 6
            val nearestKeywordDist = keywordPositions.minOfOrNull { kotlin.math.abs(it - start) } ?: 100
            score += (30 - nearestKeywordDist / 3).coerceAtLeast(0)

            candidates.add(ScoredCandidate(digits = digits, score = score, index = start))
        }

        val best = candidates.maxWithOrNull(compareBy<ScoredCandidate> { it.score }.thenByDescending { -it.index })
            ?: return null

        return OtpMatch(
            code = best.digits,
            formattedCode = formatCode(best.digits),
        )
    }

    private fun formatCode(digits: String): String = when (digits.length) {
        6 -> "${digits.substring(0, 3)} ${digits.substring(3, 6)}"
        8 -> "${digits.substring(0, 4)} ${digits.substring(4, 8)}"
        else -> digits
    }
}
