package dev.kevin.kevboulon.i18n

import dev.kevin.kit.i18n.AppLanguage
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Traductions complètes et sûres : chaque langue a toutes les clés du français, les mêmes paramètres
 * (`%1$d`, `%2$s`…), les formes du pluriel qu'exige sa grammaire, et aucun texte vide.
 */
class TranslationsTest {
    private val root = File("src/commonMain/composeResources")

    /** Un texte, ou les formes d'un pluriel (quantité -> texte). */
    private data class Entry(
        val forms: Map<String, String>,
        val isPlural: Boolean,
    ) {
        val texts get() = forms.values
    }

    private fun read(dir: String): Map<String, Entry> {
        val file = File(root, "$dir/strings.xml")
        assertTrue(file.isFile, "Fichier manquant : ${file.path}")
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val out = mutableMapOf<String, Entry>()
        val strings = doc.getElementsByTagName("string")
        for (i in 0 until strings.length) {
            val e = strings.item(i) as Element
            if (e.getAttribute("translatable") == "false") continue
            out[e.getAttribute("name")] = Entry(mapOf("" to e.textContent), isPlural = false)
        }
        val plurals = doc.getElementsByTagName("plurals")
        for (i in 0 until plurals.length) {
            val e = plurals.item(i) as Element
            val items = e.getElementsByTagName("item")
            val forms = (0 until items.length).map { items.item(it) as Element }
            out[e.getAttribute("name")] = Entry(forms.associate { it.getAttribute("quantity") to it.textContent }, isPlural = true)
        }
        return out
    }

    private val source by lazy { read("values") }

    private val untranslatable: Set<String> by lazy {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(root, "values/strings.xml"))
        val strings = doc.getElementsByTagName("string")
        (0 until strings.length)
            .map { strings.item(it) as Element }
            .filter { it.getAttribute("translatable") == "false" }
            .map { it.getAttribute("name") }
            .toSet()
    }

    private val placeholder = Regex("%(\\d+\\$)?[-#+ 0,(]*\\d*(\\.\\d+)?[sdfx%]")

    private fun params(text: String): List<String> =
        placeholder
            .findAll(text)
            .map { it.value }
            .filter { it != "%%" }
            .sorted()
            .toList()

    /** Formes du pluriel exigées (règles CLDR) ; « other » partout. */
    private fun requiredQuantities(language: AppLanguage): Set<String> =
        when (language) {
            AppLanguage.ARABIC -> setOf("zero", "one", "two", "few", "many", "other")
            AppLanguage.RUSSIAN -> setOf("one", "few", "many", "other")
            AppLanguage.MANDARIN, AppLanguage.INDONESIAN -> setOf("other")
            else -> setOf("one", "other")
        }

    private val foreign = AppLanguage.entries.filter { it != AppLanguage.DEFAULT }

    @Test
    fun `chaque langue a toutes les cles du francais, et rien de plus`() {
        foreign.forEach { language ->
            val translated = read("values-${language.code}")
            val missing = source.keys - translated.keys
            val extra = translated.keys - source.keys - untranslatable
            assertTrue(missing.isEmpty(), "${language.code} : clés manquantes $missing")
            assertTrue(extra.isEmpty(), "${language.code} : clés inconnues $extra")
        }
    }

    @Test
    fun `memes parametres, aucun texte vide`() {
        foreign.forEach { language ->
            val translated = read("values-${language.code}")
            source.forEach { (key, entry) ->
                val other = translated[key] ?: return@forEach
                val expected = params(entry.forms["other"] ?: entry.texts.single())
                other.forms.forEach { (quantity, text) ->
                    assertTrue(text.isNotBlank(), "${language.code}/$key : texte vide")
                    val got = params(text)
                    // Une forme du pluriel peut taire le nombre (« un pont ») mais n'ajoute jamais de paramètre ;
                    // la forme « other » le garde toujours.
                    val ok = if (!entry.isPlural || quantity == "other") got == expected else expected.containsAll(got)
                    if (!ok) fail("${language.code}/$key[$quantity] : paramètres $got au lieu de $expected")
                }
            }
        }
    }

    @Test
    fun `les pluriels ont les formes qu'exige chaque grammaire`() {
        foreign.forEach { language ->
            val translated = read("values-${language.code}")
            source.filterValues { it.isPlural }.keys.forEach { key ->
                val got = translated.getValue(key).forms.keys
                val required = requiredQuantities(language)
                assertTrue(got.containsAll(required), "${language.code}/$key : formes $got, attendues $required")
            }
        }
    }

    @Test
    fun `l'indonesien existe sous ses deux codes (Android renvoie encore « in »)`() {
        val id = File(root, "values-id/strings.xml").readText()
        val legacy = File(root, "values-in/strings.xml").readText()
        assertEquals(id, legacy, "values-in doit être une copie exacte de values-id")
    }
}
