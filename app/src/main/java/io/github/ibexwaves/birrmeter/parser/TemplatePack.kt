package io.github.ibexwaves.birrmeter.parser

import org.json.JSONObject

/**
 * One message layout: a regular expression and the groups that hold the amount and the other party.
 */
class Template(
    val id: String, val type: String, val direction: Direction,
    val regex: Regex, val amountGroup: Int, val partyGroup: Int
)

/** The extractors and templates for the messages of one language. */
class LanguagePack(
    val id: String, val txId: Regex, val balance: Regex, val fee: Regex, val vat: Regex,
    val templates: List<Template>
)

/**
 * Message templates loaded from assets/templates/telebirr.json. Changing a template means editing
 * that file.
 */
class TemplatePack(
    val allowedSenders: Set<String>,
    // Applied before matching: Ethiopic punctuation to ASCII,
    // and one spelling variant to its usual form.
    val replacements: List<Pair<String, String>>,
    // The first line, such as "Dear X", "ውድ X" or "Kabajamoo X". It is removed before matching.
    val greeting: Regex?,
    val languages: List<LanguagePack>
) {
    companion object {
        fun fromJson(json: String): TemplatePack {
            val root = JSONObject(json)
            val senders = root.getJSONArray("allowedSenders").let { a -> (0 until a.length()).map { a.getString(it) }.toSet() }
            val repl = root.getJSONArray("normalize").let { a ->
                (0 until a.length()).map { a.getJSONArray(it).let { p -> p.getString(0) to p.getString(1) } }
            }
            val greeting = root.optString("stripGreeting", "").takeIf { it.isNotEmpty() }?.let { Regex(it) }
            val langs = root.getJSONArray("languages").let { arr ->
                (0 until arr.length()).map { i ->
                    val l = arr.getJSONObject(i)
                    val tpls = l.getJSONArray("templates").let { ta ->
                        (0 until ta.length()).map { j ->
                            val t = ta.getJSONObject(j)
                            val g = t.getJSONObject("groups")
                            Template(
                                t.getString("id"), t.getString("type"), Direction.valueOf(t.getString("direction")),
                                Regex(t.getString("regex")), g.getInt("amount"), g.getInt("party")
                            )
                        }
                    }
                    LanguagePack(
                        l.getString("id"), Regex(l.getString("txId")), Regex(l.getString("balance")),
                        Regex(l.getString("fee")), Regex(l.getString("vat")), tpls
                    )
                }
            }
            return TemplatePack(senders, repl, greeting, langs)
        }
    }
}
