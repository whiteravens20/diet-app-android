// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.RememberObserver
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import net.whiteravens.dietapp.ui.theme.Motion
import kotlin.math.pow

/**
 * A screen of the NavHost: [id] tells it from every other, [visibility] is its coming and going, [coming] how much of that
 * is behind, and [isLast] says whether it is the last one opened of those not closed yet.
 */
class ScreenShown(val id: String, val visibility: AnimatedVisibilityScope, private val coming: State<Float>, internal val isLast: () -> Boolean) {
    /** Whether the screen is there or coming. */
    internal val stays: Boolean get() = visibility.transition.targetState == EnterExitState.Visible

    /** The screen as it grows out of the card it was opened from; null for one that comes from the side. */
    internal var grown: GrowingCard? by mutableStateOf(null)

    /** How much of the screen is there: nothing (0) as it sets off, and all of it (1) in its place. One that grows is there as far as its ground is. */
    internal val share: Float get() = (grown?.motion?.ground ?: coming).value
}

/** The screen being drawn; null outside a NavHost. */
val LocalScreenShown = staticCompositionLocalOf<ScreenShown?> { null }

/** Where a card is drawn on its way into the screen it opens; null outside [GrowingCards]. */
private val LocalStage = staticCompositionLocalOf<Stage?> { null }

/**
 * The screens of a NavHost, which is the [content], and over them a card on its way into the screen it opens, or a screen
 * on its way back into its card.
 *
 * Compose has a layout for this, SharedTransitionLayout, which the app does without: to know where things are going, it
 * measures all it holds twice, here every screen there is. What a component does by its size while it is measured is then
 * done for two sizes in turn: a button of a segmented row sets off towards the one and towards the other, and under a
 * test's clock never stops. Here a screen is laid out once, as it would be with none of this, and what moves over it is
 * what it has drawn.
 */
@Composable
fun GrowingCards(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val stage = remember { Stage() }
    Box(modifier.onPlaced { stage.place = it }) {
        CompositionLocalProvider(LocalStage provides stage, content = content)
        // In a layer of its own: a step of the way draws this anew, and leaves the screens under it as they are.
        Spacer(Modifier.matchParentSize().graphicsLayer().drawBehind { stage.draw(this) })
    }
}

/** The cards that grow, of the screens there are, and the screens grown out of them, by the key the two have in common. */
internal class Stage {
    var place: LayoutCoordinates? by mutableStateOf(null)
    private val cards = mutableStateMapOf<String, GrowingCard>()
    private val screens = mutableStateMapOf<String, GrowingCard>()

    private fun among(side: GrowingCard) = if (side.grown) screens else cards

    fun add(side: GrowingCard) {
        among(side)[side.key] = side
    }

    fun remove(side: GrowingCard) {
        val sides = among(side)
        if (sides[side.key] === side) sides.remove(side.key)
    }

    /** The card and the screen of [key] together; null while one of them is not laid out, or nothing of the card is in sight. */
    fun both(key: String): Way? {
        val screen = screens[key]?.takeIf { it.own.isThere } ?: return null
        val card = cards[key]?.takeIf { it.own.isThere } ?: return null
        val stage = place?.takeIf { it.isAttached } ?: return null
        return Way(stage, card, screen).takeIf { it.isInSight }
    }

    fun draw(scope: DrawScope) {
        screens.keys.forEach { key -> both(key)?.takeIf { it.isOn }?.draw(scope) }
    }
}

/**
 * A card that grows into the screen it opens or, [grown], that screen. [key] is what the two have in common, and of the
 * card's own screen: the same plan has a card on another screen too, and what the one has opened does not go back into the
 * other. [name] is the name on the card, the screen's title from its first moment, before what the screen shows is read.
 */
@Stable
class GrowingCard internal constructor(
    val key: String,
    val name: String,
    internal val grown: Boolean,
    internal val shown: ScreenShown,
    private val stage: Stage,
    context: GraphicsContext,
) : RememberObserver {
    /** All it holds, without what goes from the one to the other. */
    internal val own = Part(context)

    /** The name, where it shows one. */
    internal val title = Part(context)

    /** The words under the name that say what it is of, where it shows them. */
    internal val words = Part(context)

    /** The drawing of what it is of, where it shows one, and the field in its own colour that the drawing lies on. */
    internal val drawing = Part(context)
    internal val field = Part(context)
    internal var fieldColor by mutableStateOf(Color.Unspecified)
    internal var fieldCorner: CornerSize by mutableStateOf(ZeroCornerSize)

    /** Of a screen: what its bar has beside the title, which the title goes past. */
    internal val bar = Part(context)

    /** The inside of [own], which goes where [own] does. */
    internal var inside: LayoutCoordinates? = null

    internal var ground by mutableStateOf(Color.Unspecified)
    internal var corner: CornerSize by mutableStateOf(ZeroCornerSize)

    /** Of a screen: how far each part of the motion is. */
    internal var motion by mutableStateOf(Shares())

    /** The way it is on; null where it is in its own place. */
    internal fun way(): Way? = stage.both(key)?.takeIf { it.isOn }

    /**
     * Whether nothing is seen of it any more: a screen that has gone into its card, or whose list has been left, for
     * another tab or another screen, while it was on its way back there. One let go by the back gesture has, for a frame,
     * gone as well by its transition, and is the last one opened still: it is in its place, and is seen there.
     */
    internal val isGone: Boolean get() = grown && !shown.stays && !shown.isLast() && stage.both(key) != null

    override fun onRemembered() {
        stage.add(this)
        if (grown) shown.grown = this
    }

    override fun onForgotten() {
        stage.remove(this)
        if (shown.grown === this) shown.grown = null
        own.release()
        title.release()
        words.release()
        drawing.release()
        bar.release()
    }

    override fun onAbandoned() = Unit
}

/**
 * What is laid out in its [place] and seen, on the way, in others: what it would draw is its [picture], which the stage
 * draws where it has come to. The picture is drawn once and kept, until what it shows changes: a step of the way moves it,
 * and draws none of what is in it anew. Of a text, in pixels: how high its [letters] are, and how much of it is [above]
 * those of its first line.
 */
internal class Part(private val context: GraphicsContext) {
    /** Null where it is not laid out. */
    var place: LayoutCoordinates? by mutableStateOf(null)
    var letters = 1f
    var above = 0f

    private var made: GraphicsLayer? = null
    val picture: GraphicsLayer
        get() = made ?: context.createGraphicsLayer().also {
            it.compositingStrategy = CompositingStrategy.Offscreen
            made = it
        }

    val isThere: Boolean get() = place?.isAttached == true

    fun release() {
        made?.let(context::releaseGraphicsLayer)
        made = null
    }
}

/** Where something is seen, by its [corner], and in how much of the size it is laid out in. */
internal class Seen(val corner: Offset, val scale: Float) {
    /** The same, told from its [place] within [other], which is seen elsewhere itself. */
    fun within(other: Seen, place: Offset) = Seen((corner - other.corner) / other.scale - place, scale / other.scale)
}

/** A [card] and the [screen] it opens, both laid out under one [stage], and where all of it is seen between the two. */
internal class Way(private val stage: LayoutCoordinates, private val card: GrowingCard, private val screen: GrowingCard) {
    /** Whether the one is on its way into the other. A screen goes back only while its card's own screen is coming back. */
    val isOn: Boolean
        get() {
            val change = screen.shown.visibility.transition
            return change.currentState != change.targetState && (screen.shown.stays || card.shown.stays)
        }

    /** What is in sight of the card, the rest of which may be scrolled out of its list, and of the screen: all of it. */
    private val from = boundsOf(card, cut = true)
    private val to = boundsOf(screen, cut = true)
    val isInSight: Boolean get() = !from.isEmpty && !to.isEmpty

    /** How much of the way is behind, from the card (0) to the screen (1). */
    private val share: Float get() = screen.motion.ground.value

    /** What the two are on: whole all the way, first as large as what is in sight of the card and in the end as the screen. */
    private val ground: Rect get() = lerp(from, to, share)

    private fun boundsOf(side: GrowingCard, cut: Boolean = false): Rect =
        side.own.place?.let { stage.localBoundingBoxOf(it, clipBounds = cut) } ?: Rect.Zero

    /** Whether both sides show what [which] says: it goes from the one to the other. */
    fun has(which: (GrowingCard) -> Part): Boolean = which(card).isThere && which(screen).isThere

    /** On the stage, what [side] holds of its own: as wide as the ground, what is in sight of it from the ground's top on. */
    private fun onStage(side: GrowingCard): Seen {
        val ground = ground
        val inSight = if (side.grown) to else from
        val scale = ground.width / inSight.width
        return Seen(ground.topLeft + (boundsOf(side).topLeft - inSight.topLeft) * scale, scale)
    }

    /**
     * On the stage, the text [which] says as [side] has it. What goes from the one place to the other, and from the one size
     * to the other, is the letters of its first line: a name of one line on the card and of three on the screen would
     * otherwise be as wide as it was, in letters of another size.
     */
    private fun onStage(side: GrowingCard, which: (GrowingCard) -> Part): Seen {
        val text = which(side)
        val letters = which(card).letters + (which(screen).letters - which(card).letters) * share
        val scale = letters / text.letters
        return Seen(lerp(lettersOf(card, which(card)), lettersOf(screen, which(screen)), share) - Offset(0f, text.above * scale), scale)
    }

    private fun lettersOf(side: GrowingCard, text: Part): Offset = placeOf(side, text).topLeft + Offset(0f, text.above)

    /** On the stage, where [part] of [side] is laid out. */
    private fun placeOf(side: GrowingCard, part: Part): Rect =
        Rect(boundsOf(side).topLeft + within(side, part), part.place?.size?.toSize() ?: Size.Zero)

    /**
     * On the stage, the field both have a drawing on. On the ground it goes down first and widens after: straight from its
     * place on the card, before the name, to its place on the screen, under the name, it would take the drawing through the
     * name's letters. With [IS_UNDER_THE_NAME] of the way behind, it is under all the lines the name has on the screen.
     */
    private fun fieldOnStage(): Rect {
        val here = placeOf(card, card.field).translate(-from.topLeft)
        val there = placeOf(screen, screen.field).translate(-to.topLeft)
        val down = lerp(here.top, there.top, 1 - (1 - share).pow(2))
        val under = if (has(GrowingCard::title)) underTheName() - ground.top else down
        val top = lerp(down, maxOf(down, under), (share / IS_UNDER_THE_NAME).coerceAtMost(1f))
        val right = lerp(here.right, there.right, share.pow(2.5f))
        return Rect(lerp(here.left, there.left, share), top, right, top + lerp(here.height, there.height, share)).translate(ground.topLeft)
    }

    /** On the stage, the line under the name as the screen has it, as far from the name as its share of the field's own distance there. */
    private fun underTheName(): Float {
        val name = onStage(screen, GrowingCard::title)
        val high = placeOf(screen, screen.title)
        return name.corner.y + high.height * name.scale + (placeOf(screen, screen.field).top - high.bottom) * share
    }

    /** Where [part] is laid out in what [side] holds. */
    private fun within(side: GrowingCard, part: Part): Offset {
        val inside = side.inside?.takeIf { it.isAttached }
        return part.place?.let { inside?.localPositionOf(it, Offset.Zero) } ?: Offset.Zero
    }

    /** Where [side] is seen, told from its own place. */
    fun inPlace(side: GrowingCard): Seen = onStage(side).within(Seen(Offset.Zero, 1f), boundsOf(side).topLeft)

    /** What is seen of [side], which is what the ground holds of it, told from its own corner. */
    fun inSightOf(side: GrowingCard): Rect = onStage(side).let { Rect((ground.topLeft - it.corner) / it.scale, ground.size / it.scale) }

    /** Where the text [which] says is seen, told from its place in [side], which is on its way itself. */
    fun inPlace(side: GrowingCard, which: (GrowingCard) -> Part): Seen = onStage(side, which).within(onStage(side), within(side, which(side)))

    /**
     * The ground passes from the card's colour to the screen's, and its corners from the card's to none; where its list cuts
     * the card there are none from the start. What each side holds of its own is drawn on it, over them a drawing both have,
     * in the middle of its field, and the texts both have, in the lines of the one or of the other. A title that goes passes
     * what the screen's bar has beside it, which is seen only while the title is clear of it.
     */
    fun draw(scope: DrawScope) = with(scope) {
        val whole = boundsOf(card)
        val round = CornerRadius(card.corner.toPx(whole.size, this) * (1 - share))
        val above = if (from.top > whole.top) CornerRadius.Zero else round
        val below = if (from.bottom < whole.bottom) CornerRadius.Zero else round
        clipPath(Path().apply { addRoundRect(RoundRect(ground, above, above, below, below)) }) {
            val motion = screen.motion
            val named = has(GrowingCard::title)
            val opened = onStage(screen)
            drawRect(screen.ground.copy(alpha = share).compositeOver(card.ground))
            draw(card.own, onStage(card), 1 - motion.card.value)
            draw(screen.own, opened, motion.screen.value)
            draw(screen.bar, Seen(opened.corner + within(screen, screen.bar) * opened.scale, opened.scale), (if (named) motion.bar else motion.screen).value)
            if (has(GrowingCard::drawing)) drawTheDrawing()
            listOf(GrowingCard::title, GrowingCard::words).filter { has(it) }.forEach { which ->
                draw(which(card), onStage(card, which), 1 - motion.lines.value)
                draw(which(screen), onStage(screen, which), motion.lines.value)
            }
        }
    }

    private fun DrawScope.drawTheDrawing() {
        val field = fieldOnStage()
        val round = lerp(card.fieldCorner.toPx(placeOf(card, card.field).size, this), screen.fieldCorner.toPx(placeOf(screen, screen.field).size, this), share)
        drawRoundRect(lerp(card.fieldColor, screen.fieldColor, share), field.topLeft, field.size, CornerRadius(round))
        val (small, large) = placeOf(card, card.drawing).size to placeOf(screen, screen.drawing).size
        listOf(Triple(card, small, 1 - screen.motion.lines.value), Triple(screen, large, screen.motion.lines.value)).forEach { (side, size, much) ->
            val scale = lerp(small.height, large.height, share) / size.height
            draw(side.drawing, Seen(field.center - size.center * scale, scale), much)
        }
    }

    private fun DrawScope.draw(part: Part, seen: Seen, much: Float) {
        val picture = part.picture
        picture.pivotOffset = Offset.Zero
        picture.scaleX = seen.scale
        picture.scaleY = seen.scale
        picture.translationX = seen.corner.x
        picture.translationY = seen.corner.y
        picture.alpha = much
        drawLayer(picture)
    }
}

/**
 * How far each part of the motion is, from the card (0) to its screen (1): the [ground] in its place and its size, what
 * the [card] holds of its own out of sight, what the [screen] holds of its own in sight, with what stands beside a title
 * that goes ([bar]), and the [lines] of the texts both have in the screen's.
 */
internal data class Shares(
    val ground: State<Float> = AtTheCard,
    val card: State<Float> = AtTheCard,
    val screen: State<Float> = AtTheCard,
    val bar: State<Float> = AtTheCard,
    val lines: State<Float> = AtTheCard,
)

private val AtTheCard: State<Float> = mutableFloatStateOf(0f)

/** The share of the way from which a drawing is under the name it was beside on the card: by then a frame or two have passed. */
private const val IS_UNDER_THE_NAME = 0.35f

/**
 * The shares of this change of screens: all in the time of every screen, the ground on its curve too, with no spring. The
 * motion is quick to start and slow to settle: half of the way in 50 ms, two thirds in 90 and four fifths in 120.
 *
 * What the screen holds of its own passes into the card's at once, and stays for as long as the ground has room for it: a
 * card has little but what goes, and the one of a plan on the dashboard none of that, so that the ground would be seen
 * empty in between.
 */
@Composable
private fun Transition<EnterExitState>.shares(): Shares = Shares(
    ground = share(out = Motion.screen(), back = Motion.screen()),
    card = share(out = linear(60), back = linear(60, after = 150)),
    // In sight as the ground opens, and until little of its way is left, by then going into what the card holds.
    screen = share(out = linear(60, after = 15), back = linear(60, after = 130)),
    // Seen only while the title is clear of it.
    bar = share(out = linear(75, after = 75), back = linear(45)),
    // Changed near the card: in the letters of the screen's bar a line of the card would be longer than the bar.
    lines = share(out = linear(30, after = 15), back = linear(30, after = 120)),
)

/** One of them: as [out] says into the screen, and as [back] does into the card. */
@Composable
private fun Transition<EnterExitState>.share(out: FiniteAnimationSpec<Float>, back: FiniteAnimationSpec<Float>): State<Float> =
    animateFloat({ if (targetState == EnterExitState.Visible) out else back }, label = "share") { if (it == EnterExitState.Visible) 1f else 0f }

private fun linear(millis: Int, after: Int = 0): FiniteAnimationSpec<Float> = tween(millis, delayMillis = after, easing = LinearEasing)

/** The card of [id], called [name], on the screen being drawn; null outside a NavHost, where no card grows. */
@Composable
fun growingCard(id: String, name: String): GrowingCard? = LocalScreenShown.current?.let { side("${it.id}/$id", name, grown = false) }

/**
 * The screen being drawn, grown out of the card of [key], called [name], and with it its motion; null where it was not
 * opened from a card.
 *
 * The time of a change of screens is counted from before the screen that comes is laid out, and on a slow phone that one
 * frame takes a good part of it: what begins with the change is first seen well on its way. What is begun in the frame
 * after it goes the whole of its way from there, and so the motion is begun anew in that frame. The change, which could end
 * within the one before, is kept from it until then ([LONGEST_FRAME]).
 *
 * A motion turned on its way goes on from where it is. So does one under the back gesture, told by the screen that goes
 * being still the last one opened, and the one that comes not yet: the finger is at a share of the change, which would be
 * further on in a longer one.
 */
@Composable
fun grownCard(key: String?, name: String?): GrowingCard? {
    val screen = key?.let { side(it, name.orEmpty(), grown = true) } ?: return null
    val change = screen.shown.visibility.transition
    val to = change.targetState
    var begun by remember(screen, to) {
        val waits = Snapshot.withoutReadObservation {
            val rests = screen.motion.ground.value == if (change.currentState == EnterExitState.Visible) 1f else 0f
            change.currentState != to && rests && screen.shown.isLast() == (to == EnterExitState.Visible)
        }
        mutableStateOf(!waits)
    }
    var beginnings by remember(screen) { mutableIntStateOf(0) }
    if (!begun) {
        change.share(out = tween(LONGEST_FRAME), back = tween(LONGEST_FRAME))
        LaunchedEffect(screen, to) {
            withFrameNanos {
                begun = true
                beginnings++
            }
        }
    }
    key(beginnings) { screen.motion = change.shares() }
    return screen
}

/** In milliseconds, longer than any phone takes to lay a screen out. */
private const val LONGEST_FRAME = 10_000

/**
 * What [screen], grown out of its card, shows of what it has [read]: what it set off with until it is in its place, and as
 * read from then on. What the server answers on the way would be laid out between two steps of it, and hold the next one up
 * for as long as that takes. A screen that did not grow, null, shows all as it is read.
 */
@Composable
fun <T> onceInPlace(screen: GrowingCard?, read: T): State<T> {
    val inPlace by remember(screen) { derivedStateOf { screen == null || screen.motion.ground.value == 1f } }
    return remember(screen) { mutableStateOf(read) }.apply { if (inPlace) value = read }
}

@Composable
private fun side(key: String, name: String, grown: Boolean): GrowingCard? {
    val stage = LocalStage.current
    val shown = LocalScreenShown.current
    val context = LocalGraphicsContext.current
    return if (stage == null || shown == null) null else remember(key, name, stage, shown, context) { GrowingCard(key, name, grown, shown, stage, context) }
}

/**
 * Of a [card] or of the screen it opens, on its [ground]: the card grows into the screen, and the screen goes back into the
 * card, a step at a time under the back gesture. On the way the stage has it, and nothing of it is drawn in its place.
 */
fun Modifier.grows(card: GrowingCard?, ground: Color): Modifier = if (card == null) this else composed {
    val corner = MaterialTheme.shapes.large.topStart
    SideEffect {
        card.ground = ground
        card.corner = corner
    }
    remember(card) {
        Modifier
            .onPlaced { card.own.place = it }
            .layout { measurable, constraints ->
                val whole = measurable.measure(constraints)
                layout(whole.width, whole.height) { put(whole, card::way, inSight = { it.inSightOf(card) }) { it.inPlace(card) } }
            }
            .onPlaced { card.inside = it }
            .drawWithContent {
                when {
                    card.way() != null -> card.own.picture.record { this@drawWithContent.drawContent() }
                    !card.isGone -> drawContent()
                }
            }
    }
}

/** Of the name of [card], in its own [style], on the card and as the title of the screen: it goes, as [goes] says. */
fun Modifier.nameOf(card: GrowingCard?, style: TextStyle): Modifier = goes(card, style, GrowingCard::title)

/** Of the words under the name of [card] that say what it is of, in their own [style], on the card and on the screen: they go, as [goes] says. */
fun Modifier.wordsOf(card: GrowingCard?, style: TextStyle): Modifier = goes(card, style, GrowingCard::words)

/**
 * Of the drawing of what [card] is of, laid out no larger than it is drawn and in the middle of its [field][fieldOf], on the
 * card and on the screen: it goes with the field, and takes its size on the way.
 */
fun Modifier.drawingOf(card: GrowingCard?): Modifier = if (card == null) this else composed {
    DisposableEffect(card) { onDispose { card.drawing.place = null } }
    remember(card) {
        Modifier
            .onPlaced { card.drawing.place = it }
            .drawWithContent { if (card.takesTheDrawing()) card.drawing.picture.record { this@drawWithContent.drawContent() } else drawContent() }
    }
}

/**
 * Of the field in [color] and of [shape] that the [drawing][drawingOf] of [card] lies on, on the card and on the screen: it
 * goes from its place on the one to its place on the other, and takes its size and its corners on the way.
 */
fun Modifier.fieldOf(card: GrowingCard?, color: Color, shape: CornerBasedShape): Modifier = if (card == null) background(color, shape) else composed {
    SideEffect {
        card.fieldColor = color
        card.fieldCorner = shape.topStart
    }
    DisposableEffect(card) { onDispose { card.field.place = null } }
    remember(card, color, shape) {
        Modifier
            .onPlaced { card.field.place = it }
            .drawBehind { if (!card.takesTheDrawing()) drawRoundRect(color, cornerRadius = CornerRadius(shape.topStart.toPx(size, this))) }
    }
}

/** Whether it is on a way that both sides have a drawing on: the stage has the drawing then, and its field. */
private fun GrowingCard.takesTheDrawing(): Boolean = way()?.has(GrowingCard::drawing) == true

/**
 * Of the row the title of [screen] stands in, with the way back before it and the buttons after it. They stay in their
 * places on the ground, but come and go by themselves, for a title on its way to the card passes them.
 */
fun Modifier.barOf(screen: GrowingCard?): Modifier = if (screen == null) this else composed {
    DisposableEffect(screen) { onDispose { screen.bar.place = null } }
    remember(screen) {
        Modifier
            .onPlaced { screen.bar.place = it }
            .drawWithContent { if (screen.way() != null) screen.bar.picture.record { this@drawWithContent.drawContent() } else drawContent() }
    }
}

/**
 * A text that the [card] and the screen both show, [which] of theirs, in its own [style] on each: it goes from its place on
 * the card to its place on the screen, in letters that pass from the one size to the other, and in the screen's lines except
 * near the card. Where only one of the two shows it, it belongs to what that one holds of its own.
 */
private fun Modifier.goes(card: GrowingCard?, style: TextStyle, which: (GrowingCard) -> Part): Modifier = if (card == null) this else composed {
    val text = which(card)
    DisposableEffect(text) { onDispose { text.place = null } }
    remember(card, style) {
        val way = { card.way()?.takeIf { it.has(which) } }
        Modifier
            .onPlaced { text.place = it }
            .layout { measurable, constraints ->
                val lines = measurable.measure(constraints)
                text.letters = style.fontSize.toPx()
                text.above = lines[FirstBaseline] - text.letters
                layout(lines.width, lines.height) { put(lines, way) { it.inPlace(card, which) } }
            }
            .drawWithContent { if (way() != null) text.picture.record { this@drawWithContent.drawContent() } else drawContent() }
    }
}

/**
 * Puts [what] in its place or, on a [way], where it is [seen] by then, so that a finger and a reader of the screen find it
 * there. Where no more than a part of it is [inSight], a finger beside that part finds what is seen there: a tab, or another
 * card of the list. A step of the way moves it without laying anything out.
 */
private fun Placeable.PlacementScope.put(what: Placeable, way: () -> Way?, inSight: ((Way) -> Rect)? = null, seen: (Way) -> Seen) {
    if (way() == null) {
        what.place(0, 0)
    } else {
        what.placeWithLayer(0, 0) {
            way()?.let { by ->
                val it = seen(by)
                transformOrigin = TransformOrigin(0f, 0f)
                scaleX = it.scale
                scaleY = it.scale
                translationX = it.corner.x
                translationY = it.corner.y
                if (inSight != null) {
                    clip = true
                    shape = PartOf(inSight(by))
                }
            }
        }
    }
}

/** A [part] of what has it for its shape. */
private class PartOf(private val part: Rect) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = Outline.Rectangle(part)
}
