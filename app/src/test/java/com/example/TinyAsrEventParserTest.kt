package com.example

import com.example.asr.TinyAsrEventParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TinyAsrEventParserTest {

    @Test
    fun parsesOfficialCommitReplacePartialAndEouArray() {
        val json = """
            [
              {"type":"commit","words":[{"text":"আমি","start":0.1,"end":0.4},{"text":"বাংলা"},{"text":"।"}]},
              {"type":"partial","open":[{"text":"বলছি"}],"tail":[{"text":"এখন"}]},
              {"type":"eou","at":1.8,"p":0.95}
            ]
        """.trimIndent()

        val parsed = TinyAsrEventParser.parse(json)
        assertTrue(parsed.hasAnyEvent)
        assertEquals("আমি বাংলা।", parsed.committedWordsText)
        assertEquals("বলছি এখন", parsed.partialText)
        assertNull(parsed.replacementText)
        assertEquals(1, parsed.commitEventCount)
        assertEquals(1, parsed.partialEventCount)
        assertEquals(0, parsed.replaceEventCount)
        assertEquals(1, parsed.eouEventCount)
    }

    @Test
    fun parsesReplaceEvent() {
        val json = """[{"type":"replace","words":[{"text":"আজ"},{"text":"বৃষ্টি"},{"text":"হবে"}]}]"""
        val parsed = TinyAsrEventParser.parse(json)
        assertEquals("আজ বৃষ্টি হবে", parsed.replacementText)
        assertEquals(1, parsed.replaceEventCount)
    }

    @Test
    fun parsesLegacySingleObjectPayload() {
        val json = """{"partial":"কেমন","text":"কেমন আছেন"}"""
        val parsed = TinyAsrEventParser.parse(json)
        assertEquals("কেমন", parsed.partialText)
        assertEquals("কেমন আছেন", parsed.committedWordsText)
        assertEquals(1, parsed.partialEventCount)
        assertEquals(1, parsed.commitEventCount)
    }

    @Test
    fun handlesEmptyAndInvalidJsonSafely() {
        assertFalse(TinyAsrEventParser.parse("").hasAnyEvent)
        assertFalse(TinyAsrEventParser.parse("[]").hasAnyEvent)
        assertFalse(TinyAsrEventParser.parse(null).hasAnyEvent)
        val invalid = TinyAsrEventParser.parse("{not-json")
        assertFalse(invalid.hasAnyEvent)
        assertEquals("{not-json", invalid.rawSnippet)
    }
}
