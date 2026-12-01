package dev.kevin.kevboulon.data

import dev.kevin.kevboulon.data.repository.ProgressRepositoryImpl
import dev.kevin.kevboulon.data.repository.SAVE_KEY
import dev.kevin.kevboulon.data.save.ProgressFormat
import dev.kevin.kevboulon.data.time.SystemCalendar
import dev.kevin.kevboulon.domain.model.DailyProgress
import dev.kevin.kevboulon.domain.model.GameSettings
import dev.kevin.kevboulon.domain.model.Move
import dev.kevin.kevboulon.domain.model.Progress
import dev.kevin.kevboulon.domain.session.SavedRun
import dev.kevin.kit.save.MemoryStore
import dev.kevin.kit.save.SaveSource
import dev.kevin.kit.save.VersionedSave
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SaveTest {
    private val full =
        Progress(
            level = 4,
            stars = listOf(3, 2, 1),
            run = SavedRun(listOf(Move(2, 3), Move(0, 1)), undos = 1, hints = 2),
            daily = DailyProgress(runDay = 20_800, run = SavedRun(listOf(Move(5, 7))), lastWin = 20_799, streak = 4, bestStreak = 9),
            settings = GameSettings(music = 0.0, sfx = 0.5, haptics = false),
            writes = 12,
        )

    private fun parse(json: String): JsonObject = VersionedSave.JSON.parseToJsonElement(json).jsonObject

    @Test
    fun `l'aller retour conserve tout`() {
        assertEquals(full, ProgressFormat.sanitize(parse(ProgressFormat.encode(full))))
        assertEquals(Progress(), ProgressFormat.sanitize(parse(ProgressFormat.encode(Progress()))))
    }

    @Test
    fun `le format est stable octet pour octet`() {
        assertEquals(
            """{"version":1,"level":1,"stars":[],"daily":{"runDay":0,"lastWin":-1,"streak":0,"bestStreak":0},""" +
                """"settings":{"music":0.45,"sfx":0.8,"haptics":true},"writes":0}""",
            ProgressFormat.encode(Progress()),
        )
    }

    @Test
    fun `une sauvegarde abimee reprend les valeurs par defaut champ par champ`() {
        val p =
            ProgressFormat.sanitize(
                parse(
                    """{"level":"x","stars":[3,9,"a"],"run":{"moves":[1,"z",-5,5000,2.5],"undos":-4},"daily":7,""" +
                        """"settings":{"music":3,"sfx":"fort","haptics":"oui"},"writes":-1}""",
                ),
            )
        assertEquals(1, p.level)
        assertEquals(emptyList(), p.stars)
        assertEquals(SavedRun(listOf(Move(0, 1)), 0, 0), p.run)
        assertEquals(DailyProgress(), p.daily)
        assertEquals(GameSettings(music = 1.0), p.settings)
        assertEquals(0, p.writes)
    }

    @Test
    fun `les etoiles suivent toujours le nombre de niveaux gagnes`() {
        val missing = ProgressFormat.sanitize(parse("""{"level":5,"stars":[3]}"""))
        assertEquals(listOf(3, 1, 1, 1), missing.stars)
        val extra = ProgressFormat.sanitize(parse("""{"level":2,"stars":[2,3,3]}"""))
        assertEquals(listOf(2), extra.stars)
        assertEquals(1, extra.won)
        assertEquals(2, extra.totalStars)
    }

    @Test
    fun `une partie en cours vide ou trop longue est ignoree`() {
        assertNull(ProgressFormat.sanitize(parse("""{"run":{"moves":[]}}""")).run)
        assertNull(ProgressFormat.sanitize(parse("""{"run":{"moves":[${List(400) { 1 }.joinToString(",")}]}}""")).run)
        assertNull(ProgressFormat.sanitize(parse("""{"run":[1,2]}""")).run)
    }

    @Test
    fun `le depot ecrit a chaque changement et relit au demarrage`() {
        val store = MemoryStore()
        val repo = ProgressRepositoryImpl(store)
        assertEquals(SaveSource.FRESH, repo.source)
        assertTrue(repo.update { it.copy(level = 7, stars = List(6) { 3 }) })
        assertEquals(1, repo.progress.value.writes)
        val again = ProgressRepositoryImpl(store)
        assertEquals(SaveSource.MAIN, again.source)
        assertEquals(7, again.progress.value.level)
        assertEquals(18, again.progress.value.totalStars)
    }

    @Test
    fun `une sauvegarde corrompue retombe sur la copie de secours`() {
        val store = MemoryStore()
        val repo = ProgressRepositoryImpl(store)
        repo.update { it.copy(level = 3, stars = listOf(3, 3)) }
        repo.update { it.copy(level = 4, stars = listOf(3, 3, 2)) }
        store.write(SAVE_KEY, """{"sum":"00000000","data":"{}"}""")
        val again = ProgressRepositoryImpl(store)
        assertEquals(SaveSource.BACKUP, again.source)
        assertEquals(3, again.progress.value.level)
    }

    @Test
    fun `effacer repart de zero`() {
        val store = MemoryStore()
        val repo = ProgressRepositoryImpl(store)
        repo.update { it.copy(level = 3, stars = listOf(3, 3)) }
        repo.reset()
        assertEquals(Progress(), repo.progress.value)
        assertEquals(SaveSource.FRESH, ProgressRepositoryImpl(store).source)
    }

    @Test
    fun `le calendrier du telephone donne un jour plausible`() {
        // Entre 2025 et 2100, en jours depuis 1970.
        assertTrue(SystemCalendar().today() in 20_000L..47_500L)
    }
}
