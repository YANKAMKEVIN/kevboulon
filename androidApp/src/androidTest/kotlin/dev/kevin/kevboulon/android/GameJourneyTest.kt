package dev.kevin.kevboulon.android

import android.content.Intent
import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.kevin.kevboulon.domain.campaign.Campaign
import dev.kevin.kevboulon.domain.model.GameState
import dev.kevin.kevboulon.domain.model.Move
import dev.kevin.kevboulon.domain.model.MoveResult
import dev.kevin.kevboulon.domain.model.Pose
import dev.kevin.kevboulon.domain.model.Status
import dev.kevin.kevboulon.domain.rules.Rules
import dev.kevin.kevboulon.domain.solver.Solver
import dev.kevin.kit.i18n.AppLanguage
import dev.kevin.kit.i18n.LanguagePreference
import dev.kevin.kit.ui.AndroidStore
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Parcours complet sur un vrai Android : accueil, premier niveau gagné en un geste, niveaux suivants,
 * toucher refusé, échec annulé, retour système (pause), reprise après fermeture, carnet et réglages.
 * Mesure le temps jusqu'au premier geste et prend une capture à chaque étape (récupérées par la CI).
 */
@RunWith(AndroidJUnit4::class)
class GameJourneyTest {
    @get:Rule
    val rule = createEmptyComposeRule()

    private lateinit var scenario: ActivityScenario<MainActivity>
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private var launchedAt = 0L

    @Before
    fun launch() {
        context
            .getSharedPreferences("kevboulon", 0)
            .edit()
            .clear()
            .commit()
        // La CI tourne en anglais : le parcours vérifie les textes français.
        LanguagePreference(AndroidStore(context, "kevboulon")).select(AppLanguage.FRENCH)
        launchedAt = SystemClock.elapsedRealtime()
        scenario = ActivityScenario.launch(Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_FAST, true))
    }

    @After
    fun close() = scenario.close()

    private fun ComposeTestRule.exists(tag: String) = onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    private fun ComposeTestRule.waitTag(tag: String) = waitUntil(TIMEOUT) { exists(tag) }

    private fun ComposeTestRule.waitGone(tag: String) = waitUntil(TIMEOUT) { !exists(tag) }

    private fun ComposeTestRule.tap(tag: String) {
        waitTag(tag)
        // Un bouton au bas d'un écran qui défile doit d'abord être amené à l'écran.
        if (onAllNodes(hasTestTag(tag) and hasAnyAncestor(hasScrollAction())).fetchSemanticsNodes().isNotEmpty()) {
            onNodeWithTag(tag).performScrollTo()
        }
        onNodeWithTag(tag).performClick()
        waitForIdle()
    }

    private fun capture(name: String) {
        rule.waitForIdle()
        val shot: Bitmap = instrumentation.uiAutomation.takeScreenshot() ?: return
        val dir = File(context.getExternalFilesDir(null), "captures").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { shot.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it) }
    }

    /** Un coup : toucher le boulon, puis le trou où le revisser. */
    private fun play(move: Move) {
        rule.tap("trou-${move.from}")
        rule.tap("trou-${move.to}")
    }

    private fun win(number: Int) {
        Solver.solve(Rules.initial(Campaign.level(number))).moves.forEach { play(it) }
        rule.waitTag("victoire")
    }

    /** La plus courte suite de coups qui mène à l'échec (recherche en largeur), s'il en existe une. */
    private fun losingLine(start: GameState): List<Move>? {
        val seen = HashSet<Pair<Long, List<Pose?>>>()
        val queue = ArrayDeque(listOf(start to emptyList<Move>()))
        seen += start.bolts to start.poses
        while (queue.isNotEmpty()) {
            val (state, path) = queue.removeFirst()
            if (state.status == Status.LOST) return path
            if (state.status != Status.PLAYING || path.size >= LOSS_DEPTH) continue
            for (move in Rules.moves(state)) {
                val next = (Rules.move(state, move) as MoveResult.Moved).state
                if (seen.add(next.bolts to next.poses)) queue += next to path + move
            }
        }
        return null
    }

    @Test
    fun deLAccueilAuSixiemeNiveau() {
        // Premier geste : accueil, un bouton, le plateau. Moins de dix secondes, deux écrans.
        rule.waitTag("ecran-accueil")
        capture("01-accueil")
        rule.tap("jouer")
        rule.waitTag("trou-0")
        val firstGesture = SystemClock.elapsedRealtime() - launchedAt
        assertTrue("Premier geste possible après $firstGesture ms", firstGesture < FIRST_GESTURE_MS)
        capture("02-niveau-1")
        play(Move(0, 1))
        rule.waitTag("victoire")
        capture("03-victoire")
        rule.tap("suivant")
        rule.waitGone("victoire")

        // Niveau 2 : toucher un trou vide sans boulon en main est refusé, et le bandeau dit pourquoi.
        val two = Rules.initial(Campaign.level(2))
        rule.tap("trou-${two.level.holes.indices.first { !two.hasBolt(it) }}")
        capture("04-bloque")
        win(2)
        rule.tap("suivant")
        rule.waitGone("victoire")
        win(LAST_LESSON - 1)
        rule.tap("suivant")
        rule.waitGone("victoire")
        capture("05-niveau-4")
        win(LAST_LESSON)
        rule.tap("suivant")
        rule.waitGone("victoire")

        // Niveau 5 : échec, expliqué, annulé d'un toucher.
        checkNotNull(losingLine(Rules.initial(Campaign.level(LOSS_LEVEL)))).forEach { play(it) }
        rule.waitTag("echec")
        capture("06-echec")
        rule.tap("annuler-dernier")
        rule.waitGone("echec")
        rule.tap("recommencer")
        win(LOSS_LEVEL)
        rule.tap("suivant")
        rule.waitGone("victoire")

        // Niveau 6 : un coup, retour système (pause), puis l'appli se ferme et reprend la partie.
        val six = Solver.solve(Rules.initial(Campaign.level(LOSS_LEVEL + 1))).moves
        play(six.first())
        scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        rule.waitTag("pause-fenetre")
        capture("07-pause")
        rule.tap("accueil")
        rule.waitTag("ecran-accueil")
        capture("08-accueil-en-cours")
        scenario.recreate()
        rule.waitTag("ecran-accueil")
        rule.tap("jouer")
        rule.waitTag("ecran-partie")
        capture("09-reprise")
        six.drop(1).forEach { play(it) }
        rule.waitTag("victoire")
        rule.tap("victoire-accueil")
        rule.waitTag("ecran-accueil")

        // Carnet d'atelier et réglages.
        rule.tap("carnet")
        rule.waitTag("ecran-carnet")
        capture("10-carnet")
        rule.tap("retour")
        rule.waitTag("ecran-accueil")
        rule.tap("reglages")
        rule.waitTag("ecran-reglages")
        capture("11-reglages")
        rule.tap("retour")
        rule.waitTag("ecran-accueil")
    }

    private companion object {
        const val TIMEOUT = 30_000L
        const val PNG_QUALITY = 100
        const val FIRST_GESTURE_MS = 10_000L
        const val LAST_LESSON = 4
        const val LOSS_LEVEL = 5
        const val LOSS_DEPTH = 8
    }
}
