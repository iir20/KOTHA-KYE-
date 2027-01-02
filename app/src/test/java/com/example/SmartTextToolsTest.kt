package com.example

import com.example.text.SmartTextTools
import com.example.text.ToneRewriteStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartTextToolsTest {

    @Test
    fun sensitiveClipboardFilter_blocksOtpPinPasswordAndLuhnCard() {
        assertTrue(SmartTextTools.isSensitiveClipboardText("Your OTP code is 482910"))
        assertTrue(SmartTextTools.isSensitiveClipboardText("আপনার ওটিপি কোড 123456"))
        assertTrue(SmartTextTools.isSensitiveClipboardText("PIN: 9876"))
        assertTrue(SmartTextTools.isSensitiveClipboardText("password is mysecret"))
        // Valid Luhn test card number (4532 0151 1283 0366)
        assertTrue(SmartTextTools.isSensitiveClipboardText("4532 0151 1283 0366"))

        // Regular messages must NOT be blocked
        assertFalse(SmartTextTools.isSensitiveClipboardText("আজকে বিকেলে দেখা হবে"))
        assertFalse(SmartTextTools.isSensitiveClipboardText("Meeting at 4:30 PM tomorrow"))
        assertFalse(SmartTextTools.isSensitiveClipboardText("রহিম ৫০০ টাকা বাকি"))
    }

    @Test
    fun formatTakaAmounts_formatsBanglaAndEnglishCurrency() {
        assertEquals("মোট ৳৫০০", SmartTextTools.formatTakaAmounts("মোট 500 taka", useBanglaDigits = true))
        assertEquals("দাম ৳১২৫০.৫০", SmartTextTools.formatTakaAmounts("দাম ১২৫০.৫০ টাকা", useBanglaDigits = true))
        assertEquals("Total ৳1200", SmartTextTools.formatTakaAmounts("Total 1200 tk", useBanglaDigits = false))
    }

    @Test
    fun parseHisabEntry_extractsNameAmountAndStatus() {
        val due = SmartTextTools.parseHisabEntry("রহিম ৫০০ টাকা বাকি", dateMs = 1700000000000L)
        assertNotNull(due)
        assertEquals("রহিম", due!!.personName)
        assertEquals("৫০০", due.amount)
        assertEquals("বাকি", due.status)

        val paid = SmartTextTools.parseHisabEntry("Karim 1200 tk paid", dateMs = 1700000000000L)
        assertNotNull(paid)
        assertEquals("Karim", paid!!.personName)
        assertEquals("১২০০", paid.amount)
        assertEquals("পরিশোধিত", paid.status)
    }

    @Test
    fun formatStudentNote_formatsTitleAndBullets() {
        val note = SmartTextTools.formatStudentNote("অধ্যায় ৩। প্রথম পয়েন্ট। দ্বিতীয় পয়েন্ট।")
        assertEquals("অধ্যায় ৩\n\n• প্রথম পয়েন্ট\n• দ্বিতীয় পয়েন্ট", note)
    }

    @Test
    fun banglaToBanglish_transliteratesDeterministically() {
        val out = SmartTextTools.banglaToBanglish("আমি বাংলায় গান গাই।")
        assertTrue(out.startsWith("ami"))
        assertTrue(out.contains("bangla"))
        assertTrue(out.endsWith("."))
    }

    @Test
    fun rewriteTone_supportsAllPreviewStyles() {
        val polite = SmartTextTools.rewriteTone("তুমি এটা দাও", ToneRewriteStyle.POLITE)
        assertTrue(polite.contains("আপনি") && polite.contains("দিন") && polite.contains("দয়া করে"))

        val formal = SmartTextTools.rewriteTone("তুমি তথ্য দাও", ToneRewriteStyle.FORMAL)
        assertTrue(formal.contains("আপনি") && formal.contains("প্রদান করুন") && formal.endsWith("।"))

        val casual = SmartTextTools.rewriteTone("দয়া করে, আপনি আমাকে বলুন", ToneRewriteStyle.CASUAL)
        assertTrue(casual.contains("তুমি") && casual.contains("আমাকে"))

        val short = SmartTextTools.rewriteTone("দয়া করে আসলে আমি মনে করি যে ঠিক আছে", ToneRewriteStyle.SHORT)
        assertEquals("ঠিক আছে", short)
    }
}
