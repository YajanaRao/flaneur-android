package com.yajanarao.flaneur.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class OtpExtractorTest {

    @Test
    fun `extracts standard 6-digit bank OTP`() {
        val match = OtpExtractor.extract("HDFC Bank", "Your HDFC OTP is 482910. Valid for 10 mins.")
        assertNotNull(match)
        assertEquals("482910", match!!.code)
        assertEquals("482 910", match.formattedCode)
    }

    @Test
    fun `extracts spaced 6-digit verification code`() {
        val match = OtpExtractor.extract("482 910 is your verification code for GitHub")
        assertNotNull(match)
        assertEquals("482910", match!!.code)
        assertEquals("482 910", match.formattedCode)
    }

    @Test
    fun `extracts hyphenated 6-digit login code`() {
        val match = OtpExtractor.extract("482-910 is your login code. Do not share.")
        assertNotNull(match)
        assertEquals("482910", match!!.code)
        assertEquals("482 910", match.formattedCode)
    }

    @Test
    fun `extracts Google G-prefixed code`() {
        val match = OtpExtractor.extract("G-591024 is your Google verification code.")
        assertNotNull(match)
        assertEquals("591024", match!!.code)
        assertEquals("591 024", match.formattedCode)
    }

    @Test
    fun `extracts 4-digit and 8-digit OTPs`() {
        val four = OtpExtractor.extract("Use 7391 to verify your account.")
        assertNotNull(four)
        assertEquals("7391", four!!.code)
        assertEquals("7391", four.formattedCode)

        val eight = OtpExtractor.extract("One-Time Password: 84920134 for login")
        assertNotNull(eight)
        assertEquals("84920134", eight!!.code)
        assertEquals("8492 0134", eight.formattedCode)
    }

    @Test
    fun `extracts OTP while ignoring price and timestamp in same notification`() {
        val match = OtpExtractor.extract(
            "HDFC Bank",
            "Your OTP for Rs 2400 at Swiggy at 14:30 is 592841. Do not share.",
        )
        assertNotNull(match)
        assertEquals("592841", match!!.code)
    }

    @Test
    fun `rejects currency amounts and debit alerts without OTP`() {
        assertNull(OtpExtractor.extract("Debited Rs 2400 from A/c XX4829 on 28/12/2026"))
        assertNull(OtpExtractor.extract("Verification successful: Rs 2400 credited to your wallet"))
        assertNull(OtpExtractor.extract("Paid INR 1850.00 at Uber. Verify receipt in app."))
    }

    @Test
    fun `rejects dates, years, and timestamps`() {
        assertNull(OtpExtractor.extract("Account verification completed on 28/12/2026"))
        assertNull(OtpExtractor.extract("Annual security verify report for 2026 is ready"))
        assertNull(OtpExtractor.extract("Login alert on 2026-12-28 at 14:30"))
    }

    @Test
    fun `rejects phone numbers`() {
        assertNull(OtpExtractor.extract("Need to verify? Call +91 98201 44120"))
        assertNull(OtpExtractor.extract("For login support dial 1800-200-4000"))
        assertNull(OtpExtractor.extract("Contact helpline 98201 44120 to verify account"))
    }

    @Test
    fun `rejects promo codes, pincodes, and masked account numbers`() {
        assertNull(OtpExtractor.extract("Use promo code 482910 for 20% off"))
        assertNull(OtpExtractor.extract("Delivery available for pincode 560001"))
        assertNull(OtpExtractor.extract("Verify card ending in 4829"))
        assertNull(OtpExtractor.extract("Order #482910 shipped"))
    }
}
