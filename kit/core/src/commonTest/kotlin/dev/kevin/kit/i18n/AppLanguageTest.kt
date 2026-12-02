package dev.kevin.kit.i18n

import dev.kevin.kit.save.MemoryStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppLanguageTest {
    @Test
    fun `onze langues francais compris et codes uniques`() {
        assertEquals(11, AppLanguage.entries.size)
        val codes = AppLanguage.entries.map { it.code }
        assertEquals(codes.size, codes.toSet().size)
        assertEquals(AppLanguage.FRENCH, AppLanguage.DEFAULT)
    }

    @Test
    fun `seuls arabe et ourdou s ecrivent de droite a gauche`() {
        assertEquals(setOf(AppLanguage.ARABIC, AppLanguage.URDU), AppLanguage.entries.filter { it.isRtl }.toSet())
        assertTrue(AppLanguage.entries.filter { it.isRtl }.none { it.usesLatinScript })
    }

    @Test
    fun `les etiquettes du systeme sont reconnues`() {
        assertEquals(AppLanguage.PORTUGUESE, AppLanguage.fromTag("pt-BR"))
        assertEquals(AppLanguage.MANDARIN, AppLanguage.fromTag("zh_Hans_CN"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromTag("EN"))
        assertEquals(AppLanguage.INDONESIAN, AppLanguage.fromTag("in_ID"))
        assertEquals(AppLanguage.INDONESIAN, AppLanguage.fromTag("id-ID"))
        assertEquals(AppLanguage.ARABIC, AppLanguage.fromTag("ar"))
        assertNull(AppLanguage.fromTag("de-DE"))
        assertNull(AppLanguage.fromTag(""))
        assertNull(AppLanguage.fromTag(null))
    }

    @Test
    fun `le choix du joueur passe avant l appareil et le francais en dernier recours`() {
        assertEquals(AppLanguage.HINDI, AppLanguage.resolve(AppLanguage.HINDI, "en-US"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.resolve(null, "en-US"))
        assertEquals(AppLanguage.FRENCH, AppLanguage.resolve(null, "de-DE"))
        assertEquals(AppLanguage.FRENCH, AppLanguage.resolve(null, null))
    }

    @Test
    fun `le choix est garde puis efface et une valeur inconnue est ignoree`() {
        val store = MemoryStore()
        val pref = LanguagePreference(store)
        assertNull(pref.selected.value)

        pref.select(AppLanguage.URDU)
        assertEquals(AppLanguage.URDU, pref.selected.value)
        assertEquals(AppLanguage.URDU, LanguagePreference(store).selected.value)

        pref.select(null)
        assertNull(pref.selected.value)
        assertNull(store.read(LanguagePreference.KEY))

        store.write(LanguagePreference.KEY, "klingon")
        assertNull(LanguagePreference(store).selected.value)
    }
}
