package dev.kevin.kevboulon.ui.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import dev.kevin.kevboulon.domain.model.Blocker
import dev.kevin.kevboulon.domain.model.Bus
import dev.kevin.kevboulon.domain.model.Level
import dev.kevin.kevboulon.domain.rules.Rules
import dev.kevin.kevboulon.domain.session.Hint
import dev.kevin.kevboulon.game.GameUiState
import dev.kevin.kevboulon.scene.BoardGeometry
import dev.kevin.kevboulon.scene.BoardScene
import dev.kevin.kevboulon.scene.BusPhase
import dev.kevin.kevboulon.ui.components.GareIcons
import dev.kevin.kevboulon.ui.components.LocalAnimated
import dev.kevin.kevboulon.ui.text.busLabel
import dev.kevin.kevboulon.ui.theme.Dimens
import dev.kevin.kevboulon.ui.theme.GareColors
import dev.kevin.kevboulon.ui.theme.GareTheme
import org.jetbrains.compose.resources.stringResource
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/** Ce que le dessin d'une image doit savoir en plus de la scène. */
private class Highlights(
    /** Minibus conseillé (indice) ou montré (tutoriel). */
    val advised: Int?,
    /** Minibus qui barre la route de celui qu'on vient de toucher. */
    val culprit: Int?,
    /** Instant du dernier toucher bloqué. */
    val flashAt: Long,
    /** Le tutoriel assombrit tout sauf le minibus à toucher. */
    val spotlight: Boolean,
)

/**
 * Le plateau : quai, file et cour, dessinés d'après la scène à l'instant présent. Il ne redessine en
 * continu que pendant qu'une animation court ; au repos, il ne coûte rien. Chaque minibus de la cour
 * est aussi une cible tactile et un élément lisible par un lecteur d'écran.
 */
@Composable
fun BoardView(
    state: GameUiState,
    scene: BoardScene,
    now: () -> Long,
    onTap: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val level = state.game.level
    val animated = LocalAnimated.current
    val advised = (state.hint as? Hint.Play)?.busId ?: state.pointAt
    var frame by remember { mutableLongStateOf(now()) }
    var flashAt by remember { mutableLongStateOf(LONG_AGO) }
    LaunchedEffect(state.blocked?.stamp) { if (state.blocked != null) flashAt = now() }
    val pulsing = animated && advised != null
    LaunchedEffect(state.game, state.blocked?.stamp, pulsing) {
        do {
            withFrameNanos { }
            val t = now()
            frame = t
        } while (scene.animating(t) || pulsing || (animated && t < flashAt + FLASH_MS))
    }
    val measurer = rememberTextMeasurer()
    val countStyle = GareTheme.type.label
    BoxWithConstraints(modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val g =
            remember(constraints.maxWidth, constraints.maxHeight, level) {
                BoardGeometry(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat(), level)
            }
        val marks =
            Highlights(
                advised = advised,
                culprit = (state.blocked?.by as? Blocker.ByBus)?.busId,
                flashAt = flashAt,
                spotlight = state.pointAt != null,
            )
        Canvas(Modifier.fillMaxSize().testTag("plateau")) {
            drawBoard(g, state, scene, frame, marks, animated, measurer, countStyle)
        }
        level.buses.forEach { bus ->
            if (state.game.inYard(bus.id)) BusTarget(bus, g, state, advised == bus.id, onTap)
        }
        val pointed = state.pointAt?.let { id -> level.buses.firstOrNull { it.id == id } }
        if (pointed != null && state.game.inYard(pointed.id)) {
            val c = g.yardCenter(pointed)
            val bob = if (animated) sin(frame % BOB_MS / BOB_MS.toFloat() * 2 * PI.toFloat()) else 0f
            val hand = with(density) { Dimens.hand.toPx() }
            Icon(
                GareIcons.Hand,
                contentDescription = null,
                tint = GareColors.Ink,
                modifier =
                    Modifier
                        .offset { IntOffset((c.x - hand * HAND_TIP_X).roundToInt(), (c.y - hand * HAND_TIP_Y).roundToInt()) }
                        .size(Dimens.hand)
                        .graphicsLayer { translationY = bob * hand * BOB_AMOUNT },
            )
        }
    }
}

/** Cible tactile d'un minibus garé : toute son emprise dans la cour. */
@Composable
private fun BusTarget(
    bus: Bus,
    g: BoardGeometry,
    state: GameUiState,
    advised: Boolean,
    onTap: (Int) -> Unit,
) {
    val density = LocalDensity.current
    val w = if (bus.dir.horizontal) bus.len else 1
    val h = if (bus.dir.horizontal) 1 else bus.len
    val label = busLabel(bus)
    val status =
        stringResource(
            when {
                advised -> BusStatus.ADVISED
                Rules.canExit(state.game, bus.id) -> BusStatus.FREE
                else -> BusStatus.BLOCKED
            }.label,
        )
    Box(
        Modifier
            .offset { IntOffset((g.yardLeft + bus.x * g.cell).roundToInt(), (g.yardTop + bus.y * g.cell).roundToInt()) }
            .size(with(density) { (w * g.cell).toDp() }, with(density) { (h * g.cell).toDp() })
            .testTag("bus-${bus.id}")
            .semantics {
                contentDescription = label
                stateDescription = status
            }.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
            ) { onTap(bus.id) },
    )
}

@Suppress("LongParameterList")
private fun DrawScope.drawBoard(
    g: BoardGeometry,
    state: GameUiState,
    scene: BoardScene,
    t: Long,
    marks: Highlights,
    animated: Boolean,
    measurer: TextMeasurer,
    countStyle: TextStyle,
) {
    val level = state.game.level
    drawStation(g, level)
    drawFreeBays(
        g,
        state.game.quay.indices
            .filter { state.game.quay[it] == null },
    )
    val beat = if (animated) (sin(t % GLOW_MS / GLOW_MS.toFloat() * 2 * PI.toFloat()) + 1f) / 2f else 1f
    val flash = if (animated) (1f - (t - marks.flashAt).toFloat() / FLASH_MS).coerceIn(0f, 1f) else 0f
    val (parked, moving) = level.buses.partition { scene.busPose(it.id, t).phase == BusPhase.YARD }
    parked.forEach { bus ->
        if (marks.spotlight && bus.id == marks.advised) return@forEach
        val pose = scene.busPose(bus.id, t)
        val glow = if (bus.id == marks.advised) GLOW_MIN + (1f - GLOW_MIN) * beat else 0f
        drawBus(bus, g.placement(bus, pose), pose.boarded, glow, if (bus.id == marks.culprit) flash else 0f)
    }
    if (marks.spotlight) {
        // Tutoriel : la cour s'assombrit, seul le minibus à toucher reste en pleine lumière.
        drawRect(GareColors.Scrim.copy(alpha = SPOT_DIM), Offset(0f, g.yardTopLimit), Size(g.width, g.height - g.yardTopLimit))
        parked.firstOrNull { it.id == marks.advised }?.let { bus ->
            val pose = scene.busPose(bus.id, t)
            drawBus(bus, g.placement(bus, pose), pose.boarded, GLOW_MIN + (1f - GLOW_MIN) * beat)
        }
    }
    drawQueue(g, level, scene, t, measurer, countStyle)
    moving.forEach { bus ->
        val pose = scene.busPose(bus.id, t)
        drawBus(bus, g.placement(bus, pose), pose.boarded)
    }
    scene.hops(t).forEach { hop ->
        val bus = level.buses[hop.busId]
        val from = g.queuePoint(0f)
        val to = g.seat(bus, scene.busPose(bus.id, t).slot, hop.seat)
        val p = BoardGeometry.easeOut(hop.progress)
        val arc = sin(hop.progress * PI.toFloat()) * g.token * HOP_ARC
        val scale = 1f - HOP_SHRINK * p
        drawTraveler(level.queue[hop.traveler], Offset(from.x + (to.x - from.x) * p, from.y + (to.y - from.y) * p - arc), g.token * scale)
    }
}

/** La file : les voyageurs avancent en serpentin ; au-delà de ce qui tient à l'écran, ils sont comptés. */
private fun DrawScope.drawQueue(
    g: BoardGeometry,
    level: Level,
    scene: BoardScene,
    t: Long,
    measurer: TextMeasurer,
    countStyle: TextStyle,
) {
    val offset = scene.queueOffset(t)
    val first = scene.hops(t).maxOfOrNull { it.traveler + 1 } ?: offset.roundToInt()
    var drawn = 0
    for (i in first until level.queue.size) {
        val rank = i - offset
        if (rank > g.visible - 1) break
        val hidden = level.mystery && rank >= Level.MYSTERY_VISIBLE - HALF
        val p = g.queuePoint(rank)
        val head = if (i == first) HEAD_GROW else 1f
        drawTraveler(if (hidden) null else level.queue[i], Offset(p.x, p.y), g.token * head)
        drawn++
    }
    val more = level.queue.size - first - drawn
    if (more > 0) {
        val text = measurer.measure("+$more", countStyle)
        drawText(
            text,
            topLeft = Offset(g.width - text.size.width - g.token * COUNT_PAD, g.yardTopLimit - text.size.height - g.token * COUNT_LIFT),
        )
    }
}

private const val LONG_AGO = -100_000L
private const val FLASH_MS = 700L
private const val GLOW_MS = 1100L
private const val GLOW_MIN = 0.35f
private const val BOB_MS = 900L
private const val BOB_AMOUNT = 0.14f
private const val HAND_TIP_X = 0.38f
private const val HAND_TIP_Y = 0.12f
private const val SPOT_DIM = 0.42f
private const val HOP_ARC = 0.9f
private const val HOP_SHRINK = 0.45f
private const val HEAD_GROW = 1.12f
private const val HALF = 0.5f
private const val COUNT_PAD = 0.5f
private const val COUNT_LIFT = 0.05f
