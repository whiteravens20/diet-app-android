// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.testing

import android.graphics.Bitmap
import android.icu.text.ListFormatter
import android.os.Bundle
import android.os.Parcel
import android.os.SystemClock
import android.util.Log
import android.view.Choreographer
import android.view.View
import android.view.WindowManager
import android.view.inspector.WindowInspector
import androidx.activity.ComponentActivity
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.isRoot as isComposeRoot
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.printToLog
import androidx.compose.ui.test.swipe
import androidx.compose.ui.text.TextLayoutResult
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.test.espresso.Espresso
import androidx.test.espresso.matcher.ViewMatchers.isRoot
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.services.storage.TestStorage
import kotlinx.coroutines.runBlocking
import net.whiteravens.dietapp.BuildConfig
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.data.auth.KeystoreSealer
import net.whiteravens.dietapp.data.auth.TokenStore
import net.whiteravens.dietapp.data.remote.AuthTokens
import net.whiteravens.dietapp.ui.common.holdLetters
import org.junit.Assert.assertTrue
import java.io.IOException
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import net.whiteravens.dietapp.ui.components.FieldRow

/**
 * A text of the app's, in the language the device runs in, with [args] put in. Without arguments it is read as the
 * app's screens read it, not formatted: a "%" of "Fat (%)" stays as it is shown.
 */
fun text(@StringRes id: Int, vararg args: Any): String {
    val context = InstrumentationRegistry.getInstrumentation().targetContext
    return if (args.isEmpty()) context.getString(id) else context.getString(id, *args)
}

/** [items] joined as the app joins a list of them, in the language the device runs in: "Ala and Ola", "Ala i Ola". */
fun joined(vararg items: String): String =
    ListFormatter.getInstance(InstrumentationRegistry.getInstrumentation().targetContext.resources.configuration.locales[0])
        .format(items.toList())

/**
 * A short figure as the app shows it in a line of figures, `400 kcal`: its words held together by
 * no-break spaces (`held` of the app's line helpers), written here so that no journey calls the
 * app's own code, which the release build renames.
 */
fun heldTogether(figure: String): String = figure.replace(' ', '\u00A0')

/** The dot between the parts of such a line, kept with the part before it. */
const val HELD_DOT = "\u00A0· "

/** A text of the app's that is counted, in the form the language gives [count], with [args] put in. */
fun plural(@PluralsRes id: Int, count: Int, vararg args: Any): String =
    InstrumentationRegistry.getInstrumentation().targetContext.resources.getQuantityString(id, count, *args)

/**
 * Waits until something on the screen shows [sought], or a text holding it where [substring], as a person waits for a
 * screen to load. Looked for as the screen shows it ([hasShownText]).
 */
fun ComposeTestRule.waitForText(sought: String, timeoutMillis: Long = 20_000, substring: Boolean = false) {
    waitUntilInTheApp(timeoutMillis) { onAllNodes(hasShownText(sought, substring)).fetchSemanticsNodes().isNotEmpty() }
}

/**
 * Whether a node shows [text], or a text holding it where [substring], as the eye reads it ([shown]): a no-break space
 * and a plain one alike, since the app lets a no-break space go where the run it holds does not fit a line (at a large
 * font, a run of a narrow column), and a word joiner as nothing. Its text and the text of a field are read, as [hasText]
 * reads them.
 */
fun hasShownText(text: String, substring: Boolean = false): SemanticsMatcher {
    val sought = asRead(shown(text))
    return SemanticsMatcher("shows '$text' as the eye reads it") { node ->
        val texts = node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
            listOfNotNull(node.config.getOrNull(SemanticsProperties.EditableText)?.text)
        texts.any { said -> asRead(said).let { if (substring) sought in it else it == sought } }
    }
}

/** A text as the eye reads it: its no-break spaces as plain ones, its word joiners as nothing ([hasShownText]). */
fun asRead(text: String): String = text.replace('\u00A0', ' ').replace("\u2060", "")

/**
 * Waits until the screen titled [title] is up: the name it is said by as it opens. What a screen is for stands behind
 * its bar's "Jak to działa" and is no sign of it, and the same words on a card or a button elsewhere are no screen's.
 */
fun ComposeTestRule.waitForScreen(title: String, timeoutMillis: Long = 20_000) {
    waitUntilInTheApp(timeoutMillis) { screenIsUp(title) }
}

/** Whether the screen titled [title] is up now, by the name it says as it opens. */
fun ComposeTestRule.screenIsUp(title: String): Boolean =
    onAllNodes(SemanticsMatcher("is the screen $title") { it.config.getOrNull(SemanticsProperties.PaneTitle)?.let(::shown) == shown(title) }).fetchSemanticsNodes().isNotEmpty()

/**
 * Waits until [condition] holds, as [waitUntil] does, also through a moment when the application's screen cannot be
 * read: while another activity stands in front of it, as the one a tap on a notification goes through does, or while
 * the activity is paused to take a new intent. Compose counts a screen only while its activity is resumed, and a reading
 * that finds none throws, also when the screen goes between Compose's look for it and the reading; such a moment is a
 * "not yet". Anything else that throws still ends the wait.
 */
fun ComposeTestRule.waitUntilInTheApp(timeoutMillis: Long, condition: () -> Boolean) = tellingWhatIsShown {
    waitUntil(timeoutMillis) {
        try {
            !noScreenNow() && condition()
        } catch (e: IllegalStateException) {
            if (e.message?.startsWith(NO_SCREEN) == true) false else throw e
        }
    }
}

/**
 * Does [wait], and where it ends in vain leaves what there was instead of what it waited for: a picture of the phone among
 * the run's artefacts (`screenshots/in-vain-…`) and, in the log under the tag `ScreenHeld`, each node with a text and what
 * it says and does. The test fails as it would have.
 */
private fun ComposeTestRule.tellingWhatIsShown(wait: () -> Unit) {
    try {
        wait()
    } catch (e: ComposeTimeoutException) {
        runCatching { keep(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot(), "in-vain-${System.currentTimeMillis()}") }
        runCatching {
            val held = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text))
            held.fetchSemanticsNodes().indices.forEach { held[it].printToLog("ScreenHeld", maxDepth = 0) }
        }
        throw e
    }
}

/** How Compose's reading of the screen says that there was none to read. */
private const val NO_SCREEN = "No compose hierarchies found"

/** Whether no screen of the application can be read at this moment. */
private fun ComposeTestRule.noScreenNow(): Boolean =
    onAllNodes(isComposeRoot()).fetchSemanticsNodes(atLeastOneRootRequired = false).isEmpty()

/**
 * Presses the node as a person does: scrolled into sight first where something that scrolls holds it, as a window's
 * content does, which a large font may push below its edge; one that stands where nothing scrolls, as the buttons of an
 * alert do, is pressed as it is.
 */
fun SemanticsNodeInteraction.pressInSight(): SemanticsNodeInteraction {
    val node = fetchSemanticsNode()
    if (generateSequence(node.parent) { it.parent }.any { SemanticsActions.ScrollBy in it.config }) performScrollTo()
    return performClick()
}

/**
 * Scrolls the screen's list until it shows what [sought] matches, once the list has it, as a person
 * scrolls to what they look for: a list composes only what is in view. When it never comes, what the
 * screen shows is kept ([tellingWhatIsShown]). While the test's clock is stopped no list scrolls, and a
 * test that would have one scrolled then fails at once: Compose would go on scrolling it for good.
 */
fun ComposeTestRule.scrollTo(sought: SemanticsMatcher, timeoutMillis: Long = 20_000) = tellingWhatIsShown {
    waitUntil(timeoutMillis) {
        // What stands outside every list, as a screen's bar does, is in view as it is once it is whole: a bar that went
        // up with its list as the list was read on comes back first, the list scrolled back as a finger scrolls it.
        // Read once and judged as read: a window that closes takes what it held away, and that is looked for again.
        val outside = onAllNodes(sought and !hasAnyAncestor(hasScrollToNodeAction())).fetchSemanticsNodes()
        if (outside.isNotEmpty()) {
            val held = outside[0]
            when {
                !held.layoutInfo.isAttached -> false
                wholeAtItsTop(held) -> true
                else -> false.also {
                    runCatching { onAllNodes(hasScrollToNodeAction())[0].performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, -3000f) } }
                }
            }
        } else {
            check(mainClock.autoAdvance) { "While the test's clock is stopped no list scrolls to: ${sought.description}" }
            runCatching { onAllNodes(hasScrollToNodeAction())[0].performScrollToNode(sought) }.isSuccess
        }
    }
}

/** Whether [node] shows whole at its top: a bar gone up with its list cuts off what it holds there, or shows none of it. */
private fun wholeAtItsTop(node: SemanticsNode): Boolean =
    node.boundsInRoot.height > 0f && node.boundsInRoot.top - node.positionInRoot.y < 1f

/** Presses the screen's way back, in its bar or, in a window that holds it, scrolled to first. */
fun ComposeTestRule.pressTheBackArrow() {
    scrollTo(hasContentDescription(text(R.string.common_back)))
    onNodeWithContentDescription(text(R.string.common_back)).performClick()
}

/** Presses the phone's own way back once the window in front, the app's or a dialog's, has the focus ([awaitTheWindowInFront]). */
fun ComposeTestRule.pressBack() {
    awaitTheWindowInFront()
    Espresso.pressBack()
}

/**
 * Puts the keyboard away, as a person does before reaching for what lies under it, and waits until
 * the window in front, the app's or a dialog's, no longer has it. An open keyboard shortens the
 * screen, and its height can change a moment after a field is chosen, which would move what was
 * scrolled to between finding it and tapping it. The keyboard is put away again as often as it comes
 * back: a field that holds the focus when the app returns from a stop asks for it once more, on
 * Android 17 after the first time it was put away.
 */
fun ComposeTestRule.putKeyboardAway() {
    awaitTheWindowInFront()
    Espresso.closeSoftKeyboard()
    waitUntil(10_000) {
        val open = keyboardOpen()
        if (open) Espresso.closeSoftKeyboard()
        !open
    }
}

/**
 * Waits until the last window opened that can have the focus has it: the app's, a dialog's or a menu's. As one dialog
 * closes and another opens no window has it for a moment, and Espresso, asked then, stays for its ten seconds with the
 * window it sees, which is the app's own, under a dialog that has the focus by then.
 */
private fun ComposeTestRule.awaitTheWindowInFront() {
    waitForIdle()
    waitUntil(10_000) {
        var focused = false
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            focused = WindowInspector.getGlobalWindowViews()
                .lastOrNull { it.isAttachedToWindow && it.windowVisibility == View.VISIBLE && it.canHaveTheFocus() }
                ?.hasWindowFocus() == true
        }
        focused
    }
}

/** Whether the window this view is the root of can have the focus, which one that only shows something cannot. */
private fun View.canHaveTheFocus(): Boolean =
    (layoutParams as? WindowManager.LayoutParams)?.let { it.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE == 0 } == true

/**
 * Waits for the keyboard that typing has just called to be over the window in front and to keep one height for
 * [KEYBOARD_SETTLE_MILLIS], before anything there is pressed. On the Android 17 image its insets reach the window up
 * to a second and a half after the keyboard starts (a second for 99 in 100), and its height changes when a field of
 * another kind takes the focus: the window shortens at that moment, and a press worked out before it lands where the
 * button no longer is, so nothing is pressed. Where no keyboard comes, the test goes on after
 * [KEYBOARD_COMES_MILLIS]. What it waited for is written to the log under the tag `Keyboard`.
 */
fun ComposeTestRule.awaitTheKeyboard() {
    val start = SystemClock.uptimeMillis()
    val came = try {
        waitUntil(KEYBOARD_COMES_MILLIS) { keyboardOpen() }
        true
    } catch (e: ComposeTimeoutException) {
        false
    }
    val cameAfter = SystemClock.uptimeMillis() - start
    var height = keyboardHeight()
    var since = SystemClock.uptimeMillis()
    if (came) {
        waitUntil(10_000) {
            val now = keyboardHeight()
            val clock = SystemClock.uptimeMillis()
            if (now != height) {
                height = now
                since = clock
            }
            clock - since >= KEYBOARD_SETTLE_MILLIS
        }
    }
    waitForIdle()
    Log.i(
        "Keyboard",
        if (came) "came after $cameAfter ms, $height px from ${since - start} ms" else "none came in $KEYBOARD_COMES_MILLIS ms",
    )
}

/** How long a keyboard called by typing is waited for. */
private const val KEYBOARD_COMES_MILLIS = 5_000L

/**
 * How long a keyboard keeps one height before it counts as settled: in 315 showings measured on the Android 17 image,
 * its insets reached the window at most 1.5 s after the keyboard started.
 */
private const val KEYBOARD_SETTLE_MILLIS = 1_500L

/** Whether the keyboard is over the window in front. */
fun keyboardOpen(): Boolean {
    var open = false
    Espresso.onView(isRoot()).check { root, _ ->
        open = ViewCompat.getRootWindowInsets(root)?.isVisible(WindowInsetsCompat.Type.ime()) == true
    }
    return open
}

/** How much of the window in front the keyboard covers, in pixels from the bottom. */
private fun keyboardHeight(): Int {
    var height = 0
    Espresso.onView(isRoot()).check { root, _ ->
        height = ViewCompat.getRootWindowInsets(root)?.getInsets(WindowInsetsCompat.Type.ime())?.bottom ?: 0
    }
    return height
}

/** The height of the window in front, and how much of it the system's navigation bar covers, in pixels. */
fun windowAndNavigationBar(): Pair<Int, Int> {
    var window = 0
    var bar = 0
    Espresso.onView(isRoot()).check { root, _ ->
        window = root.height
        bar = ViewCompat.getRootWindowInsets(root)?.getInsets(WindowInsetsCompat.Type.navigationBars())?.bottom ?: 0
    }
    return window to bar
}

/**
 * What [matcher] finds stands wholly above the system's navigation bar: what goes under the bar at the bottom of a
 * screen cannot be pressed there.
 */
fun ComposeTestRule.assertAboveTheNavigationBar(matcher: SemanticsMatcher) {
    val (window, bar) = windowAndNavigationBar()
    assertTrue("the window shows no navigation bar to stand above", bar > 0)
    val bottom = onNode(matcher).fetchSemanticsNode().boundsInWindow.bottom
    assertTrue("its bottom at $bottom px goes under the navigation bar, from ${window - bar} px", bottom <= window - bar + 0.5f)
}

/** [scrollTo] what shows [sought], or a text holding it where [substring], looked for as the screen shows it ([shown]). */
fun ComposeTestRule.scrollToText(sought: String, substring: Boolean = false, timeoutMillis: Long = 20_000) =
    scrollTo(hasShownText(sought, substring), timeoutMillis)

/** Presses [item] among the options of the day a plan shows, behind the button beside the day's sum. */
fun ComposeTestRule.dayChange(item: String) {
    val options = hasContentDescription("${text(R.string.plans_day_options)}: ", substring = true) and hasClickAction()
    scrollTo(options)
    onNode(options).performClick()
    onNode(hasText(item) and hasAnyAncestor(isPopup())).performScrollTo().performClick()
}

/**
 * What a press opens, by [label], which says what the press does to who hears the screen. A row that opens what can be
 * done with it shows no button of its own that would name it.
 */
fun opening(label: String): SemanticsMatcher = SemanticsMatcher("a press of it is said to do '$label'") { node ->
    node.config.getOrNull(SemanticsActions.OnClick)?.label?.let { asRead(it) == asRead(label) } == true
}

/** What stands in the window that shows [title]: with two windows over the screen, one over the other, a button of the same words may be in both. */
fun inTheWindowOf(title: String): SemanticsMatcher = hasAnyAncestor(isDialog() and hasAnyDescendant(hasShownText(title)))

/** Draws a finger over a row towards its start by [part] of its width, at an even pace, in [millis]. */
fun SemanticsNodeInteraction.swipeToItsStart(part: Float, millis: Long = 1_000): SemanticsNodeInteraction = performTouchInput {
    val from = Offset(width * 0.9f, centerY)
    swipe(from, from - Offset(width * part, 0f), durationMillis = millis)
}

/**
 * Asserts that the [fields] stand side by side in one row, in that order: one top, one height, each after the one
 * before. A label that takes two lines makes its field taller than the others, which the top alone does not show.
 */
fun ComposeTestRule.assertInOneRow(vararg fields: SemanticsMatcher) {
    val bounds = fields.map { onNode(it).fetchSemanticsNode().boundsInRoot }
    val inRow = bounds.zipWithNext().all { (one, next) -> abs(one.top - next.top) < 1f && abs(one.height - next.height) < 1f && one.right <= next.left }
    assertTrue("the fields stand in one row, one height: $bounds", inRow)
}

/**
 * Asserts that [fields], a row of short fields [row] lays out (`SideBySide`), stand as it lays them out at the phone's
 * size of text: side by side in one row ([assertInOneRow]) where the row's need at that size fits the width they share,
 * and one under another, each the whole of that width, where it does not.
 */
internal fun ComposeTestRule.assertLaidOutAs(row: FieldRow, vararg fields: SemanticsMatcher) {
    val bounds = fields.map { onNode(it).fetchSemanticsNode().boundsInRoot }
    val shared = bounds.maxOf { it.right } - bounds.minOf { it.left }
    val needs = with(density) { (row.need * fontScale).roundToPx() }
    if (shared >= needs) {
        assertInOneRow(*fields)
    } else {
        val stacked = bounds.zipWithNext().all { (one, next) -> one.bottom <= next.top && abs(one.left - next.left) < 1f && abs(one.width - next.width) < 1f }
        assertTrue("the fields stand one under another, each the whole width, as the row needs $needs px of $shared: $bounds", stacked)
    }
}

/**
 * A button that takes back the last entry of a card ([net.whiteravens.dietapp.ui.components.TakeBackLast]), saying
 * [label] and the entry in brackets as one run of words: one text, which a narrow card wraps as a line of text. Two
 * texts side by side would each keep a column of their own.
 */
fun takingBack(label: String): SemanticsMatcher = SemanticsMatcher("takes back the last entry in one run of words") { node ->
    val texts = node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { asRead(it.text) }
    texts.size == 1 && texts[0].startsWith(asRead(label) + " (") && texts[0].endsWith(")")
}

/** The box that ticks the row of a shopping list named [name]. A press of the row beside it opens what is at home of it. */
fun boxOf(name: String): SemanticsMatcher = isToggleable() and SemanticsMatcher("the box of $name") { node ->
    node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().any { asRead(it).startsWith(asRead(name) + ", ") }
}

/** What the dashboard says was eaten today: [eaten] kilocalories of [target], as the app writes its numbers. */
fun eatenToday(eaten: String, target: String): String = text(R.string.dashboard_eaten_today, eaten, target)

/** Waits until the dashboard shows its profile's day: the words that stand after the day's figures. */
fun ComposeTestRule.waitForTheDay(timeoutMillis: Long = 20_000) =
    waitForText(text(R.string.dashboard_eaten_today).substringAfterLast("s\u00A0"), timeoutMillis, substring = true)

/** Unfolds a card of the dashboard that stands as a line, its water's or its weight's, called [name]. */
fun ComposeTestRule.unfoldOnTheDashboard(name: String) {
    val folded = hasShownText(name) and SemanticsMatcher.keyIsDefined(SemanticsActions.Expand)
    scrollTo(folded)
    onNode(folded).performScrollTo().performClick()
}

/** Opens the fold of the dashboard under which the plan, the seven days, the split a day aims at and the favourite sets stand. */
fun ComposeTestRule.openTheDashboardsMore() {
    // As the screen shows it, a word of one letter held to the next; the bottom bar's "Więcej" has nothing to expand.
    // It names no plan before the profile's first one.
    val named = hasText(shown(text(R.string.dashboard_more))) or hasText(shown(text(R.string.dashboard_more_no_plan)))
    val fold = named and SemanticsMatcher.keyIsDefined(SemanticsActions.Expand)
    scrollTo(fold)
    onNode(fold).performScrollTo().performClick()
}

/** Keeps a picture of the whole screen, dialogs included, among the run's artefacts, as [keep] does. */
fun ComposeTestRule.keepScreenshot(name: String) {
    keep(picture(), name)
    assertNoLooseLetters(name)
}

/**
 * Keeps [picture] among the run's artefacts, under `screenshots/`. One the device did not give, or that cannot be
 * written, is left out with a line in the log: it is a record of the run, not something the test checks.
 */
private fun keep(picture: Bitmap?, name: String) {
    if (picture == null) {
        println("No screenshot for $name: the device gave none")
    } else {
        try {
            TestStorage().openOutputFile("screenshots/$name.png").use { out -> picture.compress(Bitmap.CompressFormat.PNG, 100, out) }
        } catch (e: IOException) {
            println("No screenshot for $name: ${e.message}")
        }
    }
}

/** The whole screen as the device shows it now, dialogs included; null where the device gives no picture of it. */
fun ComposeTestRule.picture(): Bitmap? {
    waitForIdle()
    awaitCommittedFrames()
    awaitDrawnFrames()
    return InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
}

/**
 * A Polish word of one letter with a plain space after it: a narrow screen may leave it alone at a line's end. Before a
 * long word it may stand loose: the two are let go where they have no line together, so that the word is not cut.
 */
private val LOOSE_LETTER = Regex("""(?:^|[\s(„"»\u00A0])[wziaouWZIAOU] (?=\S)(?!\p{L}{13})""")

/**
 * On a device in Polish, every text a screen shows holds its words of one letter to the next: the app's own words,
 * the names from the data and the lists it joins alike. Checked wherever a journey keeps a picture of the screen, the
 * picture kept first.
 */
private fun ComposeTestRule.assertNoLooseLetters(name: String) {
    if (Locale.getDefault().language != "pl") return
    // A screen of the system in front, such as the print preview, holds none of the app's: nothing to check there.
    val nodes = runCatching {
        onAllNodes(SemanticsMatcher("shows a text") { SemanticsProperties.Text in it.config }, useUnmergedTree = true).fetchSemanticsNodes()
    }.getOrElse { if (it is IllegalStateException) return else throw it }
    val shown = nodes.flatMap { node -> node.config[SemanticsProperties.Text].map { it.text } }
    val loose = shown.filter { LOOSE_LETTER.containsMatchIn(it) }.distinct()
    check(loose.isEmpty()) { "$name: a word of one letter left loose in ${loose.joinToString(" | ")}" }
}

/** A text from the data as the app shows it: in Polish its words of one letter held to the next, as [holdLetters] holds them. */
fun shown(text: String): String = holdLetters(text, Locale.getDefault())

/**
 * Waits until every window of the app on the screen has drawn what it holds now and handed the frame
 * to the display. An emulator that draws without a graphics card can take most of a second over a
 * frame, the more so while the system is busy, as it is when airplane mode goes on or off: frames
 * counted on the main thread pass long before the one with what the screen holds now is drawn.
 */
private fun awaitCommittedFrames() {
    var committed = CountDownLatch(0)
    InstrumentationRegistry.getInstrumentation().runOnMainSync {
        val shown = WindowInspector.getGlobalWindowViews().filter { it.isAttachedToWindow && it.windowVisibility == View.VISIBLE }
        committed = CountDownLatch(shown.size)
        shown.forEach { window ->
            window.viewTreeObserver.registerFrameCommitCallback { committed.countDown() }
            window.invalidate()
        }
    }
    committed.await(5, TimeUnit.SECONDS)
}

/**
 * Waits for the window to draw three frames. What Compose has laid out is on the screen only once a
 * frame has drawn it, and a picture taken at once after a scroll the test's clock ran through can
 * show the frame before it; a frame handed to the display is on it from the display's next frame.
 */
private fun awaitDrawnFrames() {
    val drawn = CountDownLatch(3)
    fun next() {
        Choreographer.getInstance().postFrameCallback {
            drawn.countDown()
            if (drawn.count > 0) next()
        }
    }
    InstrumentationRegistry.getInstrumentation().runOnMainSync { next() }
    drawn.await(2, TimeUnit.SECONDS)
}

/**
 * Clicks the first node [matcher] finds, once there is one. A list read anew while the test waits,
 * as a search is once typing pauses, can take the node away between finding it and the click: a
 * click that found no node is tried again.
 */
fun ComposeTestRule.clickFirst(matcher: SemanticsMatcher, timeoutMillis: Long = 20_000) {
    waitUntilInTheApp(timeoutMillis) {
        onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() && runCatching { onAllNodes(matcher)[0].performClick() }.isSuccess
    }
}

/**
 * Waits until [condition], which asks the API, holds. It is asked at most once a second, so that a
 * wait stays well within what the instance lets one account ask of a route in a minute (120 by
 * default), beside the app's own asking; the screen runs on between the askings.
 */
fun ComposeTestRule.waitForTheApi(timeoutMillis: Long = 20_000, condition: () -> Boolean) {
    var askedAt = 0L
    var holds = false
    waitUntil(timeoutMillis) {
        val now = System.currentTimeMillis()
        if (now - askedAt >= API_PAUSE_MILLIS) {
            askedAt = now
            holds = condition()
        }
        holds
    }
}

/** The least time between two askings of the API while a test waits on it. */
private const val API_PAUSE_MILLIS = 1_000L

/** Waits until a button reading [label] can be pressed. */
fun ComposeTestRule.waitForEnabled(label: String, timeoutMillis: Long = 20_000) {
    waitUntilInTheApp(timeoutMillis) { onAllNodes(hasText(label) and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
}

/**
 * Whether the activity's saved state, which the system may write to disk, holds [text] anywhere:
 * the state is written out as the system writes it, and the bytes are searched. Saving marks the
 * activity as stopped, so it is then taken through a stop and back, as when a person leaves the
 * app and returns to it, and the screen can be used on.
 */
fun <A : ComponentActivity> AndroidComposeTestRule<ActivityScenarioRule<A>, A>.savedStateHolds(text: String): Boolean {
    waitForIdle()
    val saved = Bundle()
    runOnUiThread { InstrumentationRegistry.getInstrumentation().callActivityOnSaveInstanceState(activity, saved) }
    activityRule.scenario.moveToState(Lifecycle.State.CREATED)
    activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
    val parcel = Parcel.obtain()
    try {
        saved.writeToParcel(parcel, 0)
        val written = parcel.marshall()
        return listOf(Charsets.UTF_16LE, Charsets.UTF_8).any { charset -> written.contains(text.toByteArray(charset)) }
    } finally {
        parcel.recycle()
    }
}

private fun ByteArray.contains(part: ByteArray): Boolean =
    (0..size - part.size).any { start -> part.indices.all { this[start + it] == part[it] } }

/**
 * Starts the app signed in to the session [account]'s sign-up opened, as a sign-in leaves it, and
 * waits for the signed-in shell, asking the API for nothing: the instance lets one address sign in
 * thirty times a quarter of an hour, and every screens' test runs from the emulator's one. A test of
 * signing in, or of the session a sign-in on the phone opens, signs in on the screen instead ([signIn]).
 */
fun ComposeTestRule.startSignedIn(account: Account) {
    val context = InstrumentationRegistry.getInstrumentation().targetContext
    runBlocking {
        TokenStore(context, KeystoreSealer()).save(AuthTokens(account.accessToken, account.refreshToken, ACCESS_TOKEN_SECONDS), account.sessionId)
    }
    waitForTheShell()
}

/**
 * Waits for the signed-in shell: the bar's first tab, which every dashboard has, with profiles or
 * without. The dashboard's title is not on an empty one, which welcomes the account instead.
 */
fun ComposeTestRule.waitForTheShell() {
    waitUntilInTheApp(20_000) {
        onAllNodes(hasText(text(R.string.tab_dashboard)) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
            .fetchSemanticsNodes().isNotEmpty()
    }
}

/** The app's own server as the app shows it and it is typed: its name, with its port and a scheme other than `https`. */
val shownAddress: String = BuildConfig.API_BASE_URL.removeSuffix("/api/").removePrefix("https://")

/** How long an access token of the instance holds, as its sign-up answers it. */
private const val ACCESS_TOKEN_SECONDS = 900.0

/** Opens the account's settings from the bar's "More", and waits for the account to be read. */
fun ComposeTestRule.openAccountSettings(account: Account) {
    openTab(text(R.string.nav_more))
    onNodeWithText(text(R.string.account_title)).performClick()
    waitForText(account.email)
}

/**
 * Opens the account's settings at the section named [name], from the row of their list that says it; the list's
 * groups are gone once its own screen stands.
 */
fun ComposeTestRule.openAccountSection(account: Account, @StringRes name: Int) {
    openAccountSettings(account)
    val row = hasText(text(name)) and hasClickAction()
    onNode(row).performScrollTo().performClick()
    waitUntilInTheApp(20_000) { onAllNodes(hasText(text(R.string.account_group_general))).fetchSemanticsNodes().isEmpty() }
}

/** Opens the section of a profile's form headed [title], where it stands folded to one line; an open one stays open. */
fun ComposeTestRule.openProfileSection(@StringRes title: Int) {
    val folded = hasText(text(title)) and SemanticsMatcher.keyIsDefined(SemanticsActions.Expand)
    if (onAllNodes(folded).fetchSemanticsNodes().isNotEmpty()) onNode(folded).performScrollTo().performClick()
    waitUntilInTheApp(5_000) { onAllNodes(folded).fetchSemanticsNodes().isEmpty() }
}

/** The button of the sign-in screen, whose title says the same words. */
fun ComposeTestRule.pressToSignIn() {
    // Waited for, not taken as there: on Android 17 the form is out of the tree for a moment while the keyboard's
    // insets settle, after the app comes back to the front or the keyboard is put away (a press there found no button).
    val press = hasText(text(R.string.auth_sign_in_button)) and hasClickAction()
    waitUntilInTheApp(20_000) { onAllNodes(press).fetchSemanticsNodes().isNotEmpty() }
    onNode(press).performScrollTo().performClick()
}

/** Signs [account] in on the sign-in screen, as a person would, and waits for the signed-in shell. */
fun ComposeTestRule.signIn(account: Account) {
    onNodeWithText(text(R.string.auth_email)).performTextInput(account.email)
    onNodeWithText(text(R.string.auth_password)).performTextInput(account.password)
    putKeyboardAway()
    pressToSignIn()
    waitForTheShell()
}

/**
 * Opens the screen of the bottom bar's item called [label]: the bar's own item, which a text of the
 * same name on the screen above it, a figure or a heading, is not.
 */
fun ComposeTestRule.openTab(label: String) {
    onNode(hasText(label) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)).performClick()
}

/** The box a screen is pulled down in to read it anew: it offers a screen reader the same as an action. */
val pullable: SemanticsMatcher = SemanticsMatcher("can be pulled down to read anew") { node ->
    node.config.getOrNull(SemanticsActions.CustomActions)?.any { it.label == text(R.string.pull_to_read) } == true
}

/**
 * Presses the words [link] in the text the node of [shown] holds, where a link of the text stands,
 * as a finger does: in the middle of the words, as the text lays them out.
 */
fun ComposeTestRule.pressLink(shown: SemanticsMatcher, link: String) {
    val node = onNode(shown).performScrollTo()
    val layouts = mutableListOf<TextLayoutResult>()
    node.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts)
    val layout = layouts.single()
    val start = layout.layoutInput.text.text.indexOf(link)
    check(start >= 0) { "\"$link\" is not in the text" }
    val words = layout.getBoundingBox(start + link.length / 2)
    node.performTouchInput { click(words.center) }
}

/**
 * Pulls the screen down from near its top, as a finger does, to read it anew: below the top edge,
 * which the system takes for the pull of its notifications.
 */
fun ComposeTestRule.pullDown() {
    onNode(pullable).performTouchInput {
        swipe(start = Offset(centerX, height * 0.3f), end = Offset(centerX, height * 0.9f), durationMillis = 400)
    }
}

