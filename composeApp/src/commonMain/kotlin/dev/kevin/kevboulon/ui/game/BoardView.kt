package dev.kevin.kevboulon.ui.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntOffset
import dev.kevin.kevboulon.domain.model.GameState
import dev.kevin.kevboulon.domain.rules.Rules
import dev.kevin.kevboulon.domain.session.Hint
import dev.kevin.kevboulon.game.GameEvent
import dev.kevin.kevboulon.game.GameUiState
import dev.kevin.kevboulon.resources.Res
import dev.kevin.kevboulon.resources.hole_advised
import dev.kevin.kevboulon.resources.hole_bolt_hidden
import dev.kevin.kevboulon.resources.hole_bolt_holds
import dev.kevin.kevboulon.resources.hole_bolt_parked
import dev.kevin.kevboulon.resources.hole_covered
import dev.kevin.kevboulon.resources.hole_free
import dev.kevin.kevboulon.resources.hole_held
import dev.kevin.kevboulon.resources.hole_target
import dev.kevin.kevboulon.scene.BoardGeometry
import dev.kevin.kevboulon.scene.BoardScene
import dev.kevin.kevboulon.scene.BoltPlacement
import dev.kevin.kevboulon.scene.PlankPhase
import dev.kevin.kevboulon.scene.Pt
import dev.kevin.kevboulon.ui.components.AtelierIcons
import dev.kevin.kevboulon.ui.components.LocalAnimated
import dev.kevin.kevboulon.ui.text.plankName
import dev.kevin.kevboulon.ui.theme.AtelierColors
import dev.kevin.kevboulon.ui.theme.Dimens
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/** Ce que le dessin d'une image doit savoir en plus de la scène. */
private class Marks(
    /** Trou mis en valeur (indice ou tutoriel) : le boulon à prendre, puis le trou où le visser. */
    val advised: Int?,
    /** Planche conseillée par l'indice. */
    val advisedPlank: Int?,
    /** Planche qui gêne après un toucher refusé. */
    val culprit: Int?,
    /** Instant du dernier toucher refusé. */
    val flashAt: Long,
    /** Boulon tiré du doigt, et où il est. */
    val dragFrom: Int?,
    val dragAt: Offset?,
)

/**
 * Le plateau : le panneau perforé, les planches et les boulons, dessinés d'après la scène à l'instant
 * présent. Il ne redessine en continu que pendant qu'une animation court ; au repos, il ne coûte rien.
 * On joue en deux touchers (le boulon, puis le trou) ou d'un glisser ; chaque trou est aussi une cible
 * tactile d'une case (au moins 44 dp) et un élément lisible par un lecteur d'écran.
 */
@Composable
fun BoardView(
    state: GameUiState,
    scene: BoardScene,
    now: () -> Long,
    onEvent: (GameEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val level = state.game.level
    val animated = LocalAnimated.current
    val hint = state.hint as? Hint.Play
    val advised =
        when {
            hint != null -> if (state.selected == hint.move.from) hint.move.to else hint.move.from
            else -> state.pointAt
        }
    var frame by remember { mutableLongStateOf(now()) }
    var flashAt by remember { mutableLongStateOf(LONG_AGO) }
    val drag = remember { DragState() }
    val current by rememberUpdatedState(state)
    LaunchedEffect(state.blocked?.stamp) { if (state.blocked != null) flashAt = now() }
    val pulsing = animated && (advised != null || state.selected != null)
    LaunchedEffect(state.game, state.blocked?.stamp, pulsing) {
        do {
            withFrameNanos { }
            val t = now()
            frame = t
        } while (scene.animating(t) || pulsing || (animated && t < flashAt + FLASH_MS))
    }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val g =
            remember(constraints.maxWidth, constraints.maxHeight, level) {
                BoardGeometry(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat(), level)
            }
        val marks = Marks(advised, hint?.plank, state.blocked?.plank, flashAt, drag.from, drag.at)
        // Les gestes sont lus par le parent des cibles : un toucher sur un trou va à sa cible, un glisser
        // (repéré après le seuil de déplacement) ou un toucher à côté remonte jusqu'ici.
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(g) {
                    detectTapGestures { if (current.selected != null) onEvent(GameEvent.SelectionCleared) }
                }.boltDrag(g, drag, { current }, onEvent),
        ) {
            Canvas(Modifier.fillMaxSize().testTag("plateau")) {
                drawBoard(g, state, scene, frame, marks, animated)
            }
            level.holes.indices.forEach { hole -> HoleTarget(hole, g, state, advised == hole, onEvent) }
            val pointed = state.pointAt
            if (pointed != null && hint == null && drag.from == null) TutorialHand(g.hole(pointed), frame, animated)
        }
    }
}

/** Le boulon qu'on tire du doigt : d'où il vient et où il est. */
private class DragState {
    var from by mutableStateOf<Int?>(null)
    var at by mutableStateOf<Offset?>(null)

    fun clear() {
        from = null
        at = null
    }
}

/** Glisser un boulon : on le prend au début du geste, on le revisse là où le doigt se lève. */
private fun Modifier.boltDrag(
    g: BoardGeometry,
    drag: DragState,
    current: () -> GameUiState,
    onEvent: (GameEvent) -> Unit,
): Modifier =
    pointerInput(g) {
        detectDragGestures(
            onDragStart = { at ->
                val hole = g.holeAt(at.x, at.y)
                if (hole != null && current().game.hasBolt(hole)) {
                    drag.from = hole
                    drag.at = at
                    onEvent(GameEvent.BoltPicked(hole))
                }
            },
            onDrag = { change, amount ->
                drag.at?.let {
                    change.consume()
                    drag.at = it + amount
                }
            },
            onDragEnd = {
                val from = drag.from
                val to = drag.at?.let { g.holeAt(it.x, it.y) }
                drag.clear()
                if (from != null && to != null && to != from && current().selected == from) onEvent(GameEvent.HoleTapped(to))
            },
            onDragCancel = { drag.clear() },
        )
    }

/** La main du tutoriel, qui se balance au-dessus du trou à toucher. */
@Composable
private fun TutorialHand(
    at: Pt,
    frame: Long,
    animated: Boolean,
) {
    val density = LocalDensity.current
    val bob = if (animated) sin(frame % BOB_MS / BOB_MS.toFloat() * 2 * PI.toFloat()) else 0f
    val hand = with(density) { Dimens.hand.toPx() }
    Icon(
        AtelierIcons.Hand,
        contentDescription = null,
        tint = AtelierColors.Ink,
        modifier =
            Modifier
                .offset { IntOffset((at.x - hand * HAND_TIP_X).roundToInt(), (at.y - hand * HAND_TIP_Y).roundToInt()) }
                .size(Dimens.hand)
                .graphicsLayer { translationY = bob * hand * BOB_AMOUNT },
    )
}

/** Cible tactile d'un trou : une case entière, centrée sur le trou. */
@Composable
private fun HoleTarget(
    hole: Int,
    g: BoardGeometry,
    state: GameUiState,
    advised: Boolean,
    onEvent: (GameEvent) -> Unit,
) {
    val density = LocalDensity.current
    val c = g.hole(hole)
    val label = holeLabel(state.game, hole)
    val status =
        when {
            state.selected == hole -> stringResource(Res.string.hole_held)
            hole in state.targets -> stringResource(Res.string.hole_target)
            advised -> stringResource(Res.string.hole_advised)
            else -> ""
        }
    Box(
        Modifier
            .offset { IntOffset((c.x - g.cell / 2).roundToInt(), (c.y - g.cell / 2).roundToInt()) }
            .size(with(density) { g.cell.toDp() })
            .testTag("trou-$hole")
            .semantics {
                contentDescription = label
                stateDescription = status
            }.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
            ) { onEvent(GameEvent.HoleTapped(hole)) },
    )
}

/** Ce qu'il y a dans le trou, dit à voix haute : boulon qui tient, rangé, caché, ou trou libre ou couvert. */
@Composable
private fun holeLabel(
    game: GameState,
    hole: Int,
): String {
    val level = game.level
    val hider = Rules.hider(game, hole)
    val cover = Rules.cover(game, hole)
    val holds = game.infos.count { it != null && it.pinHoles and (1L shl hole) != 0L }
    return when {
        game.hasBolt(hole) && hider != null -> stringResource(Res.string.hole_bolt_hidden, plankName(level, hider))
        game.hasBolt(hole) && holds > 0 -> pluralStringResource(Res.plurals.hole_bolt_holds, holds, holds)
        game.hasBolt(hole) -> stringResource(Res.string.hole_bolt_parked)
        cover != null -> stringResource(Res.string.hole_covered, plankName(level, cover))
        else -> stringResource(Res.string.hole_free)
    }
}

/**
 * Une image du plateau. Ordre d'empilement : le panneau, les boulons rangés, puis chaque planche suivie des
 * boulons qui la tiennent (un boulon passe au-dessus de sa planche, sous celles posées par-dessus), les
 * planches en mouvement, l'aperçu du boulon en main, les repères, et enfin le boulon qui vole ou qu'on tire.
 */
@Suppress("LongParameterList", "LongMethod", "CyclomaticComplexMethod")
private fun DrawScope.drawBoard(
    g: BoardGeometry,
    state: GameUiState,
    scene: BoardScene,
    t: Long,
    marks: Marks,
    animated: Boolean,
) {
    val game = state.game
    val level = game.level
    val c = g.cell
    drawPanel(g, level)
    drawFreeHoles(g, Rules.freeHoles(game).let { mask -> level.holes.indices.filter { mask and (1L shl it) != 0L } })
    val beat = if (animated) (sin(t % GLOW_MS / GLOW_MS.toFloat() * 2 * PI.toFloat()) + 1f) / 2f else 1f
    val flash = if (animated) (1f - (t - marks.flashAt).toFloat() / FLASH_MS).coerceIn(0f, 1f) else 0f
    state.targets.forEach { drawRing(g.hole(it).offset(), c, AtelierColors.Action, GLOW_MIN + (1f - GLOW_MIN) * beat) }

    // Pour chaque boulon : la plus haute planche qu'il tient (-1 s'il est rangé).
    val top =
        level.holes.indices.map { hole ->
            if (!game.hasBolt(hole)) NONE else game.infos.indexOfLast { it != null && it.pinHoles and (1L shl hole) != 0L }
        }
    val frames = level.planks.map { scene.plank(it.id, t) }
    val moving = level.planks.filter { frames[it.id].phase == PlankPhase.SWINGING || frames[it.id].phase == PlankPhase.FALLING }

    fun bolt(hole: Int) {
        if (!game.hasBolt(hole) || hole == marks.dragFrom) return
        val flight = scene.flight(hole, t)
        if (flight != null) return
        val look =
            when {
                state.selected == hole -> BoltLook.HELD
                top[hole] < 0 -> BoltLook.PARKED
                else -> BoltLook.HOLDING
            }
        if (state.selected == hole) drawRing(g.hole(hole).offset(), c, AtelierColors.Action, 1f, grow = 0.04f)
        drawBolt(g.bolt(hole, null, scene.shake(hole, t)), c, look)
    }

    level.holes.indices
        .filter { top[it] < 0 }
        .forEach { bolt(it) }
    level.planks.forEach { plank ->
        val frame = frames[plank.id]
        if (frame.phase == PlankPhase.STILL) {
            val glow = if (plank.id == marks.advisedPlank) GLOW_MIN + (1f - GLOW_MIN) * beat else 0f
            g.placement(plank, frame)?.let { drawPlank(plank, it, glow, if (plank.id == marks.culprit) flash else 0f) }
        }
        if (moving.none { it.id == plank.id }) {
            level.holes.indices
                .filter { top[it] == plank.id }
                .forEach { bolt(it) }
        }
    }
    moving.forEach { plank -> g.placement(plank, frames[plank.id])?.let { drawPlank(plank, it) } }
    moving.forEach { plank ->
        level.holes.indices
            .filter { top[it] == plank.id }
            .forEach { bolt(it) }
    }

    // Aperçu du boulon en main : ce qui pivoterait (en pointillé) et ce qui tomberait (flèche).
    val preview = state.preview
    if (state.selected != null && preview != null) {
        preview.swings.forEach { (id, pose) -> drawPlank(level.planks[id], g.still(pose), ghost = true) }
        preview.falls.forEach { id ->
            val pose = game.poses[id] ?: return@forEach
            val (a, b) = g.ends(level.planks[id], g.still(pose))
            drawFallMark(Offset((a.x + b.x) / 2, (a.y + b.y) / 2), c)
        }
    }
    marks.advised?.let { drawRing(g.hole(it).offset(), c, AtelierColors.Sun, GLOW_MIN + (1f - GLOW_MIN) * beat, grow = 0.08f * beat) }
    if (flash > 0f) state.blocked?.let { drawRing(g.hole(it.hole).offset(), c, AtelierColors.Danger, flash) }

    // Boulons en vol, puis celui qu'on tire du doigt.
    level.holes.indices.forEach { hole ->
        val flight = scene.flight(hole, t) ?: return@forEach
        drawBolt(g.bolt(hole, flight, -1f), c, BoltLook.HOLDING)
    }
    val from = marks.dragFrom
    val at = marks.dragAt
    if (from != null && at != null && state.selected == from) {
        g
            .holeAt(
                at.x,
                at.y,
            )?.takeIf { it in state.targets }
            ?.let { drawRing(g.hole(it).offset(), c, AtelierColors.Action, 1f, grow = 0.1f) }
        drawBolt(BoltPlacement(at.x, at.y, 1f, 0f), c, BoltLook.HELD)
    }
}

private fun Pt.offset(): Offset = Offset(x, y)

private const val NONE = -1
private const val LONG_AGO = -100_000L
private const val FLASH_MS = 700L
private const val GLOW_MS = 1100L
private const val GLOW_MIN = 0.35f
private const val BOB_MS = 900L
private const val BOB_AMOUNT = 0.14f
private const val HAND_TIP_X = 0.38f
private const val HAND_TIP_Y = 0.12f
