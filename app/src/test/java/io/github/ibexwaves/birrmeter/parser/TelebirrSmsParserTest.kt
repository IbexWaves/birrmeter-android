package io.github.ibexwaves.birrmeter.parser

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Runs every sample in src/test/resources/sms_samples.json.
 * To cover a new message, add a sample there.
 */
class TelebirrSmsParserTest {
    private val parser = TelebirrSmsParser(
        TemplatePack.fromJson(File("src/main/assets/templates/telebirr.json").readText())
    )
    private val data = JSONObject(File("src/test/resources/sms_samples.json").readText())

    @Test fun positiveSamplesParse() {
        val arr = data.getJSONArray("positive")
        for (i in 0 until arr.length()) {
            val s = arr.getJSONObject(i); val e = s.getJSONObject("expect")
            val r = parser.parse(s.getString("sender"), s.getString("body"))
            assertTrue("${s.getString("name")} rejected", r is ParseResult.Ok)
            val tx = (r as ParseResult.Ok).tx
            assertEquals(s.getString("name"), e.getString("direction"), tx.direction.name)
            assertEquals(e.getLong("amountCents"), tx.amountCents)
            assertEquals(e.getLong("feeVatCents"), tx.feeCents + tx.vatCents)
            assertEquals(e.getLong("balanceCents"), tx.balanceCents)
            assertEquals(e.getString("txId"), tx.txId)
        }
    }

    @Test fun negativeSamplesAreRejected() {
        val arr = data.getJSONArray("negative")
        for (i in 0 until arr.length()) {
            val s = arr.getJSONObject(i)
            assertTrue(s.getString("name"), parser.parse(s.getString("sender"), s.getString("body")) is ParseResult.Rejected)
        }
    }

    @Test fun everyTemplateExampleMatchesItsPattern() {
        val languages = JSONObject(File("src/main/assets/templates/telebirr.json").readText()).getJSONArray("languages")
        for (i in 0 until languages.length()) {
            val templates = languages.getJSONObject(i).getJSONArray("templates")
            for (j in 0 until templates.length()) {
                val t = templates.getJSONObject(j)
                assertTrue(t.getString("id"), Regex(t.getString("regex")).containsMatchIn(t.getString("example")))
            }
        }
    }
}
