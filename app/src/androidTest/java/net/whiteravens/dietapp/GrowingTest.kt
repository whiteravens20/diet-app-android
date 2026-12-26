// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import android.graphics.Bitmap
import android.graphics.Color
import android.os.SystemClock
import androidx.activity.BackEventCompat
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.whiteravens.dietapp.testing.Instance
import net.whiteravens.dietapp.testing.clickFirst
import net.whiteravens.dietapp.testing.keepScreenshot
import net.whiteravens.dietapp.testing.openTab
import net.whiteravens.dietapp.testing.openTheDashboardsMore
import net.whiteravens.dietapp.testing.picture
import net.whiteravens.dietapp.testing.plural
import net.whiteravens.dietapp.testing.pressTheBackArrow
import net.whiteravens.dietapp.testing.putKeyboardAway
import net.whiteravens.dietapp.testing.screenIsUp
import net.whiteravens.dietapp.testing.scrollTo
import net.whiteravens.dietapp.testing.scrollToText
import net.whiteravens.dietapp.testing.shown
import net.whiteravens.dietapp.testing.startSignedIn
import net.whiteravens.dietapp.testing.text
import net.whiteravens.dietapp.testing.waitForScreen
import net.whiteravens.dietapp.testing.waitForText
import net.whiteravens.dietapp.testing.windowAndNavigationBar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.Timeout
import org.junit.runner.RunWith
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * A card grows into the screen it opens, and the screen goes back into its card, under the back gesture a step at a time.
 *
 * A test's clock runs a change of screens through before anything on it can be read. These journeys stop the clock and
 * take the motion frame by frame: where the words that go from the card to the screen stand in each, where the screen's
 * way back does, which goes with the ground that grows, and where the list keeps standing under it. Where things stand does
 * not tell whether the ground is whole, or whether the list is seen as it was: that is read off a picture of the phone in
 * the middle of the way.
 */
@RunWith(AndroidJUnit4::class)
class GrowingTest {
    /** How long the motion takes, of the time it is written with: the shorter, the more of it goes by in one frame. */
    private val pace = object : MotionDurationScale {
        override var scaleFactor = 1f
    }

    /** A journey that hangs, as one could with the clock stopped, fails within minutes and says where it stood; those after it still run. */
    @get:Rule(order = 0)
    val limit: Timeout = Timeout.builder().withTimeout(4, TimeUnit.MINUTES).withLookingForStuckThread(true).build()

    @get:Rule(order = 1)
    val screen = createAndroidComposeRule<MainActivity>(pace)

    private val heading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)
    private val arrow = hasContentDescription(text(R.string.common_back))
    private val onACard = hasAnyAncestor(hasClickAction())

    /** A screen of the app, all that its ground holds. */
    private val aScreen = SemanticsMatcher.keyIsDefined(SemanticsProperties.PaneTitle)

    /** What stands at the other end of a recipe's bar from its way back: how far apart they are tells in what size the screen is seen. */
    private val share = hasContentDescription(text(R.string.recipe_share_chooser))

    /** The heading of a recipe's method, under all that its screen says of the account's profiles. */
    private val theMethod = hasText(text(R.string.recipes_steps))

    /** [words] a reader of the screen is told of: what is laid out unseen, to have its place before it is read, is in a test's tree as well. */
    private fun said(words: String) = hasText(words) and SemanticsMatcher("is said") { node -> generateSequence(node.parent) { it.parent }.none { it.config.isClearingSemantics } }

    /** A name or words as a list's card holds them. */
    private fun ofTheCard(words: String) = hasText(shown(words)) and onACard

    /** A name as the title of its screen. */
    private fun title(name: String) = hasText(shown(name)) and heading

    /** The tab called [name]. */
    private fun tab(name: String) = hasText(name) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

    @Test
    fun aRecipesCardGrowsIntoTheRecipeWithItsNameAndItsDrawingAndTheRecipeGoesBackIntoIt() {
        val account = Instance.newAccount()
        // Two of names so long that their marks take a row each on a phone.
        for (name in listOf("Katarzyna who cooks for all of the house", "Krzysztof who comes home for the weekend")) Instance.newProfile(account, name = name)
        val name = Instance.recipes(account, 1, text(R.string.api_language)).single().second
        screen.startSignedIn(account)
        screen.openTab(text(R.string.nav_recipes))
        val card = theCard(name)
        screen.waitUntil(30_000) { screen.onAllNodes(card).fetchSemanticsNodes().isNotEmpty() }
        // By then the list has the account's profiles as well, which nothing on it says.
        SystemClock.sleep(ANSWERED)
        val listTitle = title(text(R.string.nav_recipes))

        val before = still(ofTheCard(name), listTitle)
        val bounds = boundsOf(card)
        val titled = boundsOf(listTitle)
        val was = phone()
        val listWas = coloursIn(was, titled)
        val colour = was.getPixel((bounds.left + IN_THE_FIELD.px).toInt(), bounds.center.y.toInt())
        val fieldWas = fieldIn(was, colour, bounds, bounds.top, bounds.bottom)
        // Within the card's bounds and outside its round corner.
        val outside = Offset(bounds.left + 2, bounds.bottom - 3)
        var onTheWay: Pair<Rect, Bitmap>? = null
        // The fifth place of the name, half of its way behind it: what only the card holds is gone.
        val look = inItsPlace(5) {
            onTheWay = boundsOf(title(name)) to phone()
            SystemClock.sleep(ANSWERED)
        }
        val marks = said(text(R.string.recipe_save_to_favorites))
        val there = motion(title(name), arrow, listTitle, marks, theMethod, share, look = look) { screen.onAllNodes(card)[0].performClick() }
        val opened = still(title(name), arrow)
        // The drawing of the recipe is the first under its name.
        val fieldIs = { boundsOf(title(name)).bottom.let { fieldIn(phone(), colour, bounds, it, it + UNDER_THE_NAME.px) } }
        val fieldThen = fieldIs()
        val nameWay = before[0]!! to opened[0]!!
        val arrowWay = onTheCard(opened[1]!!, bounds) to opened[1]!!

        assertGoes("The name", there[0], from = nameWay.first, to = nameWay.second)
        assertGoes("The way back", there[1], from = arrowWay.first, to = arrowWay.second)
        assertTogether("The name and the way back", there[0], nameWay, there[1], arrowWay)
        val (nameThen, seen) = checkNotNull(onTheWay) { "The recipe was seen on its way" }
        assertOneColour(coloursDown(seen, bounds))
        assertTheDrawingGoes("The drawing", seen, bounds, nameThen, fieldWas, fieldThen)
        assertAsItWas("The list under the recipe", listWas, coloursIn(seen, titled))
        assertEquals("The list stands still under the recipe", setOf(before[1]), there[2].filterNotNull().toSet())
        assertTrue("The list stays until the recipe covers it", there[2].count { it != null } >= there[0].filterNotNull().toSet().size)
        assertWaits("What the server says of the recipe", there[3], there[0], opened[0])
        // Read by itself, with the profiles' marks after it, the recipe has its name and its drawing where they came to.
        screen.waitForText(text(R.string.recipe_save_to_favorites))
        assertEquals(opened, still(title(name), arrow))
        assertEquals(fieldThen, fieldIs())
        assertKeepsItsPlace("What is under all that the profiles say", there[4], there[1], there[5], still(theMethod, arrow, share))

        // What is seen outside the card's round corner in the last steps of the way, and from the end of it on.
        val nearly = mutableListOf<Int>()
        val corners = mutableListOf<Int>()
        val round: (List<Offset?>) -> Unit = { places ->
            val left = places[0]?.let { (it - before[0]!!).getDistance() }
            if (left != null && left <= with(screen.density) { A_STEP.toPx() }) {
                (if (left > 0f) nearly else corners) += phone().getPixel(outside.x.toInt(), outside.y.toInt())
            }
        }
        var onTheWayBack: Pair<Rect, Bitmap>? = null
        // The name is seen in the screen's lines until it is near its card.
        val lookBack = inItsPlace(5) { onTheWayBack = boundsOf(title(name)) to phone() }
        val back = motion(ofTheCard(name), arrow, listTitle, look = { round(it); lookBack(it) }) { screen.pressTheBackArrow() }
        assertGoes("The name back", back[0], from = nameWay.second, to = nameWay.first)
        val (nameBack, seenBack) = checkNotNull(onTheWayBack) { "The recipe was seen on its way back" }
        assertTheDrawingGoes("The drawing back", seenBack, bounds, nameBack, fieldWas, fieldThen)
        // Once the card has its name again, the recipe is gone: faded out, it is in the tree for one frame more, in a place of its own.
        val gone = back[0].indexOf(before[0])
        assertGoes("The way back itself", back[1].take(gone), from = arrowWay.second, to = arrowWay.first)
        assertTogether("The name and the way back, going back", back[0].take(gone), nameWay, back[1].take(gone), arrowWay)
        assertEquals("The list stands still under the recipe", setOf(before[1]), back[2].filterNotNull().toSet())
        val ofTheList = setOf(was.getPixel(outside.x.toInt(), outside.y.toInt()))
        assertEquals("A step before its place, the card has its corners round", ofTheList, nearly.toSet())
        assertEquals("Back in its place, the card has its corners round in every frame", ofTheList, corners.toSet())
        assertEquals(before, still(ofTheCard(name), listTitle))
        assertEquals(fieldWas, fieldIn(phone(), colour, bounds, bounds.top, bounds.bottom))
    }

    @Test
    fun aRecipeOfAnAccountWithoutAProfileKeepsNoPlaceForWhatOneWouldSay() {
        val account = Instance.newAccount()
        val name = Instance.recipes(account, 1, text(R.string.api_language)).single().second
        screen.startSignedIn(account)
        screen.openTab(text(R.string.nav_recipes))
        val card = theCard(name)
        screen.waitUntil(30_000) { screen.onAllNodes(card).fetchSemanticsNodes().isNotEmpty() }
        // By then the list knows that the account has no profile, which nothing on it says.
        SystemClock.sleep(ANSWERED)

        val answered = inItsPlace(5) { SystemClock.sleep(ANSWERED) }
        val there = motion(title(name), theMethod, arrow, share, look = answered) { screen.onAllNodes(card)[0].performClick() }
        assertKeepsItsPlace("What is under where they would say it", there[1], there[2], there[3], still(theMethod, arrow, share))
    }

    @Test
    fun aRecipeIsSeenAtItsCardHoweverLongThePhoneTakesToLayItOut() {
        val account = Instance.newAccount()
        val name = Instance.recipes(account, 1, text(R.string.api_language)).single().second
        screen.startSignedIn(account)
        screen.openTab(text(R.string.nav_recipes))
        val card = theCard(name)
        screen.waitUntil(30_000) { screen.onAllNodes(card).fetchSemanticsNodes().isNotEmpty() }

        // The one frame that lays a screen out is longer than the whole of the change: its time is up with it.
        pace.scaleFactor = LONG_FRAMES
        val before = still(ofTheCard(name))[0]
        val there = motion(title(name)) { screen.onAllNodes(card)[0].performClick() }
        val opened = still(title(name))[0]
        assertGoes("The name", there[0], from = before, to = opened, steps = 2)
        val back = motion(ofTheCard(name)) { screen.pressTheBackArrow() }
        assertGoes("The name back", back[0], from = opened, to = before, steps = 2)
    }

    @Test
    fun aRecipeTurnedBackBeforeItIsOpenGoesBackIntoItsCardFromWhereItIs() {
        val account = Instance.newAccount()
        val name = Instance.recipes(account, 1, text(R.string.api_language)).single().second
        screen.startSignedIn(account)
        screen.openTab(text(R.string.nav_recipes))
        val card = theCard(name)
        screen.waitUntil(30_000) { screen.onAllNodes(card).fetchSemanticsNodes().isNotEmpty() }

        val before = still(ofTheCard(name))
        val bounds = boundsOf(card)
        var turned = emptyList<Offset?>()
        val back = motion(title(name), arrow, ofTheCard(name)) {
            screen.onAllNodes(card)[0].performClick()
            repeat(TURNED_AFTER) { screen.mainClock.advanceTimeByFrame() }
            turned = places(listOf(title(name), arrow))
            screen.runOnUiThread { screen.activity.onBackPressedDispatcher.onBackPressed() }
        }
        assertEquals("The list is as it was", before, still(ofTheCard(name)))
        assertTrue("The recipe is closed", !screen.screenIsUp(name))

        // Opened after all, the recipe has its name and the way back beside each other as they were to be on the way.
        screen.onAllNodes(card)[0].performClick()
        val opened = still(title(name), arrow)
        assertNotEquals("The recipe was not open when it was turned back", opened, turned)
        // Until the card has its name again: after that the recipe is in the tree for a frame more, in a place of its own.
        val (names, arrows) = back.map { it.take(back[2].indexOf(before[0])) }
        val arrowWay = onTheCard(opened[1]!!, bounds) to opened[1]!!
        assertGoes("The name", names, from = turned[0], to = before[0], near = ON_THE_GROUND)
        assertGoes("The way back", arrows, from = turned[1], to = arrowWay.first, near = ON_THE_GROUND)
        assertTogether("The name and the way back", names, before[0]!! to opened[0]!!, arrows, arrowWay)
    }

    @Test
    fun theBackGestureTakesARecipeBackIntoItsCardAsFarAsTheFingerGoesAndLetsItGo() {
        val (above, opening) = twoRecipesInSight()
        val name = ofTheCard(opening)
        val inTheList = checkNotNull(still(name)[0])
        val card = boundsOf(theCard(opening))
        val listTitle = boundsOf(title(text(R.string.nav_recipes)))
        val aTab = boundsOf(tab(text(R.string.nav_shopping)))
        val (listWas, tabWas) = phone().let { coloursIn(it, listTitle) to coloursIn(it, aTab) }

        // Nothing else opens while the card grows: not the card above, pressed by a screen reader, nor what a finger finds
        // around the one that grows, a button of the list and a tab.
        val screens = listOf(opening, above, text(R.string.own_recipe_new_title), text(R.string.nav_shopping))
        screen.mainClock.autoAdvance = false
        screen.onAllNodes(theCard(opening))[0].performClick()
        repeat(2) { screen.mainClock.advanceTimeByFrame() }
        screen.onAllNodes(theCard(above))[0].performSemanticsAction(SemanticsActions.OnClick)
        screen.onNodeWithText(text(R.string.recipes_write)).performClick()
        screen.openTab(text(R.string.nav_shopping))
        screen.mainClock.autoAdvance = true
        screen.waitUntil(20_000) { screens.any { screen.screenIsUp(it) } }
        screen.waitForIdle()
        assertEquals("The recipe of the card pressed first alone is open", listOf(opening), screens.filter { screen.screenIsUp(it) })
        screen.onNode(tab(text(R.string.nav_shopping))).assertDoesNotExist()
        val (inTheBar, wayBack) = still(title(opening), arrow).map { checkNotNull(it) }
        val arrowWay = onTheCard(wayBack, card) to wayBack
        val titled = boundsOf(title(opening))
        val titleWas = coloursIn(phone(), titled)

        // Held on the way, the recipe is as far on its own as the finger; let go, back in its place, and seen there from then on.
        val dispatcher = screen.activity.onBackPressedDispatcher
        screen.mainClock.autoAdvance = false
        screen.runOnUiThread { dispatcher.dispatchOnBackStarted(finger(0f)) }
        // The finger has gone a little by when the list is laid out under the recipe.
        screen.runOnUiThread { dispatcher.dispatchOnBackProgressed(finger(0.03f)) }
        repeat(4) { screen.mainClock.advanceTimeByFrame() }
        listOf(0.2f, 0.4f, 0.7f).forEach { gone ->
            screen.runOnUiThread { dispatcher.dispatchOnBackProgressed(finger(gone)) }
            repeat(4) { screen.mainClock.advanceTimeByFrame() }
            if (gone == 0.2f) assertAsItWas("The list under the recipe held at $gone", listWas, coloursIn(phone(), listTitle))
            // The tabs come back with the list, and not once the finger has let go: held this far, all but whole.
            if (gone == 0.7f) assertAsItWas("The tabs under the recipe held at $gone", tabWas, coloursIn(phone(), aTab))
            val (held, arrowHeld) = places(listOf(name, arrow)).map { checkNotNull(it) { "The card's name and the way back are on their way at $gone" } }
            assertTogether("The name and the way back held at $gone", listOf(held), inTheList to inTheBar, listOf(arrowHeld), arrowWay, laidOut = 0)
            val behind = (held - inTheBar).getDistance() / (inTheList - inTheBar).getDistance()
            assertEquals("The recipe goes with the finger, held at $gone", CURVE.transform(gone), behind, WITH_THE_FINGER)
        }
        val seen: (List<Offset?>) -> Unit = { places -> if (places[0] == inTheBar) assertAsItWas("The recipe let go", titleWas, coloursIn(phone(), titled)) }
        val letGo = motion(title(opening), look = seen) { screen.runOnUiThread { dispatcher.dispatchOnBackCancelled() } }
        assertTrue("Let go, the recipe is open", screen.screenIsUp(opening))
        assertEquals("Let go, the recipe is back in its place", inTheBar, letGo[0].last())
        screen.onNode(tab(text(R.string.nav_shopping))).assertDoesNotExist()

        // Gone through with, it ends in its card.
        screen.runOnUiThread { dispatcher.dispatchOnBackStarted(finger(0f)) }
        screen.runOnUiThread { dispatcher.dispatchOnBackProgressed(finger(0.5f)) }
        screen.runOnUiThread { dispatcher.onBackPressed() }
        screen.waitForScreen(text(R.string.nav_recipes))
        screen.waitForIdle()
        assertTrue("One step back is the list", !screen.screenIsUp(opening) && screen.screenIsUp(text(R.string.nav_recipes)))
        assertEquals(inTheList, still(name)[0])
    }

    @Test
    fun aRecipeOnItsWayBackIsGoneOnceTheListIsLeftForAnotherTabOrAnotherRecipe() {
        val (above, opening) = twoRecipesInSight()
        val listTitle = boundsOf(title(text(R.string.nav_recipes)))
        val listWas = coloursIn(phone(), listTitle)
        val belowIt = boundsOf(theCard(above)).bottom
        val open = { name: String ->
            screen.waitUntil(20_000) { screen.onAllNodes(theCard(name)).fetchSemanticsNodes().isNotEmpty() }
            screen.onAllNodes(theCard(name))[0].performClick()
            screen.waitForScreen(name)
            screen.waitForIdle()
        }

        // The recipe has gone by the tabs already, and is over a part of the list still.
        open(opening)
        screen.mainClock.autoAdvance = false
        screen.pressTheBackArrow()
        repeat(LEFT_AFTER) { screen.mainClock.advanceTimeByFrame() }
        screen.openTab(text(R.string.nav_shopping))
        // In the second frame the tab's screen is laid out, and nothing of the list has gone yet.
        repeat(2) { screen.mainClock.advanceTimeByFrame() }
        assertAsItWas("The list with no recipe over it", listWas, coloursIn(phone(), listTitle))
        screen.mainClock.autoAdvance = true
        screen.waitForScreen(text(R.string.nav_shopping))
        screen.waitForIdle()

        // The card above can be tapped once the recipe has gone by it. Its own recipe comes from the side: grown while the
        // other is on its way, it would have its words a frame behind its ground.
        screen.openTab(text(R.string.nav_recipes))
        open(opening)
        screen.mainClock.autoAdvance = false
        screen.pressTheBackArrow()
        var frames = 0
        while ((places(listOf(arrow))[0]?.y ?: 0f) <= belowIt && frames < FRAMES) {
            screen.mainClock.advanceTimeByFrame()
            frames++
        }
        assertTrue("The recipe goes by the card above its own", frames < FRAMES)
        val out = motion(title(above)) { screen.onAllNodes(theCard(above))[0].performClick() }
        val opened = checkNotNull(still(title(above))[0])
        assertEquals("The other recipe comes from the side", setOf(opened.y), out[0].filterNotNull().map { it.y }.toSet())
        assertTrue("The recipe tapped last alone is open", !screen.screenIsUp(opening))
        screen.pressTheBackArrow()
        screen.waitForScreen(text(R.string.nav_recipes))
        screen.waitForIdle()
        assertTrue("One step back is the list", !screen.screenIsUp(above) && !screen.screenIsUp(opening))

        // So can a card below, as soon as the recipe has uncovered some of it. The finger is put right under the recipe's end, read
        // off the picture: how tall the cards are, and so in which frame it is, goes by the language. It lies on the phone for
        // longer than a frame, and lifted once the recipe has gone it opens the card too. The motion takes its time here: at
        // its own pace one frame can have the recipe over all of the card, and the next over none of it.
        pace.scaleFactor = SLOWER.toFloat()
        val card = boundsOf(theCard(opening))
        val sideWas = coloursAtTheSide(phone(), card)
        val under = with(screen.density) { RIGHT_UNDER.roundToPx() }
        val aPart = 1..sideWas.size - 2 * under
        for (held in listOf(1, SLOWER * FRAMES)) {
            open(above)
            screen.mainClock.autoAdvance = false
            screen.pressTheBackArrow()
            frames = 0
            var covered = 0
            while (covered !in aPart && frames < SLOWER * FRAMES) {
                screen.mainClock.advanceTimeByFrame()
                frames++
                covered = coloursAtTheSide(phone(), card).zip(sideWas).indexOfLast { (now, was) -> apart(listOf(now), listOf(was)) > A_SHADE } + 1
            }
            val stood = "$frames frames after the way back was pressed, with $covered of the ${sideWas.size} pixels down the card at $card covered"
            assertTrue("The recipe is over a part of the card below: $stood", covered in aPart)
            val finger = Offset(card.center.x, card.top + covered + under) - cornerOf(theCard(opening))
            screen.onAllNodes(theCard(opening))[0].performTouchInput { down(finger) }
            repeat(held) { screen.mainClock.advanceTimeByFrame() }
            screen.onAllNodes(theCard(opening))[0].performTouchInput { up() }
            repeat(COMES_WITHIN) { screen.mainClock.advanceTimeByFrame() }
            assertTrue("A finger put down $stood and lifted $held later opens the card", screen.screenIsUp(opening))
            screen.mainClock.autoAdvance = true
            screen.waitForIdle()
            assertTrue("The recipe tapped last alone is open", screen.screenIsUp(opening) && !screen.screenIsUp(above))
            screen.pressTheBackArrow()
            screen.waitForScreen(text(R.string.nav_recipes))
            screen.waitForIdle()
        }
    }

    @Test
    fun aListReadToItsEndStandsStillUnderTheRecipeThatGrowsOutOfItAndGoesBack() {
        val account = Instance.newAccount()
        // A word of both languages, which finds a handful: a list longer than the screen, and soon at its end.
        val names = Instance.recipes(account, 20, text(R.string.api_language), found = FEW).map { it.second }
        screen.startSignedIn(account)
        screen.openTab(text(R.string.nav_recipes))
        screen.onNodeWithText(text(R.string.recipes_search_placeholder)).performTextInput(FEW)
        screen.putKeyboardAway()
        val card = theCard(names.last())
        screen.scrollTo(card)
        repeat(2) {
            screen.onNode(hasScrollToNodeAction()).performTouchInput { swipeUp() }
            screen.waitForIdle()
        }

        // With the tabs' bar gone there is more room under the list: at its end it would come down into it.
        val name = ofTheCard(names.last())
        val above = ofTheCard(names[names.size - 2])
        val before = still(name, above)
        val there = motion(title(names.last()), above) { screen.onAllNodes(card)[0].performClick() }
        val opened = still(title(names.last()))
        assertGoes("The name", there[0], from = before[0], to = opened[0])
        assertEquals("The list stands still under the recipe", setOf(before[1]), there[1].filterNotNull().toSet())
        val back = motion(name, above) { screen.pressTheBackArrow() }
        assertGoes("The name back", back[0], from = opened[0], to = before[0])
        assertEquals("The list stands still as the recipe goes back", setOf(before[1]), back[1].filterNotNull().toSet())
        assertEquals("The list is where it was read to", before, still(name, above))
    }

    @Test
    fun aPlansCardGrowsIntoTheWholePlanWhichStaysOnItsGroundUntilItIsBackInTheCard() {
        val account = Instance.newAccount()
        val profile = Instance.newProfile(account)
        // The dashboard has the plan under way ready, and that one alone: a plan that is over is its own card's to make ready.
        Instance.newPlan(account, profile)
        val plan = Instance.newPlan(account, profile, days = 3, start = LocalDate.now().minusDays(10))
        val (breakfast, dish) = Instance.mealAt(account, plan, 0, "breakfast")
        screen.startSignedIn(account)
        screen.openTheDashboardsMore()
        screen.scrollToText(text(R.string.overview_title_active))
        screen.openTab(text(R.string.tab_meal_plans))
        val name = plural(R.plurals.plans_plan_summary, 3, 3, text(R.string.diet_balanced))
        val card = theCard(name)
        screen.waitUntil(30_000) { screen.onAllNodes(card).fetchSemanticsNodes().isNotEmpty() }
        screen.keepScreenshot("plans-a-plans-card")
        // With its card in sight, the plan is made ready.
        SystemClock.sleep(ANSWERED)
        // The card says the plan's name first and what the plan is second.
        val words = screen.onAllNodes(card)[0].fetchSemanticsNode().config[SemanticsProperties.Text][1].text
        val wordsOfTheScreen = hasText(shown(words)) and !onACard
        val options = hasContentDescription(text(R.string.plans_options))
        val meal = hasContentDescription(text(R.string.plans_action_for, text(R.string.plans_mark_eaten), dish))
        val eaten = meal and isOn()

        val before = still(ofTheCard(name), ofTheCard(words))
        val bounds = boundsOf(card)
        val high = screen.onAllNodes(ofTheCard(words), useUnmergedTree = true)[0].fetchSemanticsNode().size.height
        val end = windowAndNavigationBar().let { (window, bar) -> (window - bar).toFloat() }
        // What stands under the words on the ground, which has as much of its way behind it as they have of theirs.
        val underTheWords = { way: Pair<Offset, Offset>, from: Float, to: Float ->
            { places: List<Offset?> ->
                places[1]?.let { it.y + high to from + (to - from) * behind(it, way) - A_SIDE.px }?.takeIf { (top, bottom) -> bottom - top >= A_SHEET.px }
            }
        }
        // Eaten elsewhere since the phone read the plan: the server says so while the plan is on its way.
        Instance.markEaten(account, plan, breakfast)
        val coming = mutableListOf<Step>()
        val seen = seen(coming, bounds.left + A_SIDE.px, bounds.right - A_SIDE.px)
        val answered = inItsPlace(5) { SystemClock.sleep(ANSWERED) }
        val there = motion(title(name), wordsOfTheScreen, arrow, options, meal, eaten, look = { seen(it); answered(it) }) {
            screen.onAllNodes(card)[0].performClick()
        }
        screen.waitUntil(20_000) { places(listOf(eaten))[0] != null }
        val opened = still(title(name), wordsOfTheScreen, arrow)
        assertGoes("The plan's name", there[0], from = before[0], to = opened[0])
        assertGoes("What the plan is", there[1], from = before[1], to = opened[1])
        assertTogether("The plan's name and what it is", there[0], before[0]!! to opened[0]!!, there[1], before[1]!! to opened[1]!!)
        val arrowWay = onTheCard(opened[2]!!, bounds) to opened[2]!!
        assertGoes("The way back", there[2], from = arrowWay.first, to = arrowWay.second)
        assertTogether("The plan's name and the way back", there[0], before[0]!! to opened[0]!!, there[2], arrowWay)
        // As the phone had it, the plan is on its screen from the first frame there is of it; as the server has it by now, it
        // is there once the screen is in its place, in the frames after the way.
        assertWaits("What was eaten elsewhere", there[5], there[0], opened[0])
        val newer = there[5].indexOfFirst { it != null }
        assertTrue("What was eaten elsewhere is said once the plan is in its place", newer > 0)
        assertComesWith("A meal of the plan", there[4], there[2])
        val (arrows, buttons, meals) = listOf(2, 3, 4).map { there[it].take(newer) }
        assertKeepsItsPlace("A meal of the plan", meals, arrows, buttons, listOf(meals.last(), arrows.last(), buttons.last()))
        assertWritten("The plan's ground", coming, underTheWords(before[1]!! to opened[1]!!, bounds.bottom, end))

        val going = mutableListOf<Step>()
        val back = motion(ofTheCard(name), ofTheCard(words), look = seen(going, bounds.left + A_SIDE.px, bounds.right - A_SIDE.px)) { screen.pressTheBackArrow() }
        assertGoes("The plan's name back", back[0], from = opened[0], to = before[0])
        assertGoes("What the plan is, back", back[1], from = opened[1], to = before[1])
        assertWritten("The plan's ground on the way back", going, underTheWords(opened[1]!! to before[1]!!, end, bounds.bottom))

        // Read since, the plan is at hand as it is now: opened again, it has the mark from its first frame.
        val again = motion(arrow, eaten) { screen.onAllNodes(card)[0].performClick() }
        assertComesWith("What is eaten", again[1], again[0])
    }

    @Test
    fun theDashboardsPlanPassesIntoItsScreenAndBackIntoItsOwnCard() {
        val account = Instance.newAccount()
        Instance.newPlan(account, Instance.newProfile(account))
        val name = plural(R.plurals.plans_plan_summary, 2, 2, text(R.string.diet_balanced))
        screen.startSignedIn(account)
        screen.openTheDashboardsMore()
        screen.scrollToText(text(R.string.overview_title_active))
        val open = screen.onNode(hasText(text(R.string.overview_open)) and hasClickAction()).performScrollTo()
        // With its card in sight, the plan is made ready.
        SystemClock.sleep(ANSWERED)
        val cardsTitle = checkNotNull(still(hasText(shown(text(R.string.overview_title_active))))[0])
        val window = screen.onAllNodes(isRoot())[0].fetchSemanticsNode().size.width

        // The card has no name to go with it: what the two hold passes into each other's place, the title with it.
        val underTheTitle = { places: List<Offset?> -> places[1]?.let { it.y + A_TITLE.px to it.y + A_TITLE.px + A_CARD.px } }
        var onTheWay: Bitmap? = null
        val coming = mutableListOf<Step>()
        val everyOther = seen(coming, cardsTitle.x, window - cardsTitle.x)
        val seenOnce = inItsPlace(3) { onTheWay = phone() }
        val out = motion(arrow, title(name), look = { everyOther(it); seenOnce(it) }) { open.performClick() }
        val inThePlan = still(arrow, title(name))
        assertGoes("The way back out of the dashboard's card", out[0], from = cardsTitle, to = inThePlan[0], near = ON_THE_GROUND)
        assertGoes("The plan's title out of the dashboard's card", out[1], from = cardsTitle, to = inThePlan[1], near = ON_THE_GROUND)
        assertWritten("The ground out of the dashboard's card", coming, underTheTitle)
        // The card is longer than what is seen of it: it ends with the screens' room, on its way too. Under the system's bar
        // the window is the same where the card stands and beside it.
        val seen = checkNotNull(onTheWay) { "The plan was seen on its way" }
        val apart = apart(coloursUnderTheScreens(seen, 2.dp.px), coloursUnderTheScreens(seen, cardsTitle.x))
        assertTrue("Nothing of the card is seen under the system's bar: a colour is $apart apart", apart <= A_SHADE)
        val going = mutableListOf<Step>()
        motion(arrow, title(name), look = seen(going, cardsTitle.x, window - cardsTitle.x)) { screen.pressTheBackArrow() }
        assertWritten("The ground back into the dashboard's card", going, underTheTitle)

        // The same plan has a card on both tabs: on its way back into the one, it does not turn into the other's.
        screen.openTab(text(R.string.tab_meal_plans))
        screen.waitUntil(30_000) { screen.onAllNodes(theCard(name)).fetchSemanticsNodes().isNotEmpty() }
        val inTheList = still(ofTheCard(name))[0]
        screen.openTab(text(R.string.tab_dashboard))
        open.performScrollTo().performClick()
        screen.waitUntil(20_000) { places(listOf(title(name)))[0] != null }
        val left = motion(ofTheCard(name)) {
            screen.pressTheBackArrow()
            repeat(LEFT_AFTER) { screen.mainClock.advanceTimeByFrame() }
            screen.openTab(text(R.string.tab_meal_plans))
        }
        assertEquals("The card on the other tab stands still", setOf(inTheList), left[0].filterNotNull().toSet())
    }

    @Test
    fun aMarkedRecipesCardGrowsIntoTheRecipeToo() {
        val account = Instance.newAccount()
        val profile = Instance.newProfile(account)
        val (id, name) = Instance.recipes(account, 1, text(R.string.api_language)).single()
        Instance.mark(account, profile, id, "favorite")
        screen.startSignedIn(account)
        screen.openTab(text(R.string.nav_more))
        screen.onNodeWithText(text(R.string.favorites_title)).performClick()
        screen.waitUntil(30_000) { places(listOf(ofTheCard(name)))[0] != null }

        val before = still(ofTheCard(name))[0]
        val there = motion(title(name)) { screen.clickFirst(theCard(name)) }
        val opened = still(title(name))[0]
        assertGoes("The name", there[0], from = before, to = opened)
        val back = motion(ofTheCard(name)) { screen.pressTheBackArrow() }
        assertGoes("The name back", back[0], from = opened, to = before)
    }

    /** The card of the recipe called [name]. */
    private fun theCard(name: String) = hasText(shown(name)) and hasClickAction()

    /** The names of two recipes on the list of a new account: of its first card, and of the last it shows whole. */
    private fun twoRecipesInSight(): Pair<String, String> {
        val account = Instance.newAccount()
        val names = Instance.recipes(account, 6, text(R.string.api_language)).map { it.second }
        screen.startSignedIn(account)
        screen.openTab(text(R.string.nav_recipes))
        screen.waitUntil(30_000) { screen.onAllNodes(theCard(names.first())).fetchSemanticsNodes().isNotEmpty() }
        screen.waitForIdle()
        val last = names.last { name -> screen.onAllNodes(theCard(name)).fetchSemanticsNodes().any { it.boundsInRoot.height >= it.size.height - 1 } }
        assertNotEquals("Another card is in sight above it", names.first(), last)
        return names.first() to last
    }

    /** Where each of [sought] stands once the screen is still. */
    private fun still(vararg sought: SemanticsMatcher): List<Offset?> {
        screen.waitForIdle()
        return places(sought.toList())
    }

    /** Where the ground of the card [sought] begins. */
    private fun cornerOf(sought: SemanticsMatcher): Offset = screen.onAllNodes(sought)[0].fetchSemanticsNode().positionInRoot

    private fun boundsOf(sought: SemanticsMatcher): Rect = screen.onAllNodes(sought)[0].fetchSemanticsNode().boundsInRoot

    /** Where what stands at [place] on the screen that is open now was as the screen set off from its [card], all of it as wide as the card. */
    private fun onTheCard(place: Offset, card: Rect): Offset = boundsOf(aScreen).let { card.topLeft + (place - it.topLeft) * (card.width / it.width) }

    /** Where each of [sought] stands in this frame, all read at once; null for one that is not there. */
    private fun places(sought: List<SemanticsMatcher>): List<Offset?> {
        val nodes = screen.onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes()
        return sought.map { matcher -> nodes.firstOrNull(matcher::matches)?.positionInRoot }
    }

    /**
     * What [act] sets moving, a frame at a time: where each of [sought] stands in every frame until the screens are still,
     * given to [look] as each frame is on the phone.
     */
    private fun motion(vararg sought: SemanticsMatcher, look: (List<Offset?>) -> Unit = {}, act: () -> Unit): List<List<Offset?>> {
        screen.waitForIdle()
        screen.mainClock.autoAdvance = false
        try {
            act()
            val frames = List(FRAMES) {
                screen.mainClock.advanceTimeByFrame()
                places(sought.toList()).also(look)
            }
            return sought.indices.map { which -> frames.map { it[which] } }
        } finally {
            screen.mainClock.autoAdvance = true
            screen.waitForIdle()
        }
    }

    /** For [motion] to look with: does [act] once, in the frame that has the first of what is sought in its [which]-th place. */
    private fun inItsPlace(which: Int, act: () -> Unit): (List<Offset?>) -> Unit {
        val been = mutableSetOf<Offset>()
        return { places -> if (places[0]?.let(been::add) == true && been.size == which) act() }
    }

    /** A step of a way: the [places] of what is sought, and which [lines] of the phone's pixels have something on them. */
    private class Step(val places: List<Offset?>, val lines: BooleanArray)

    /** For [motion] to look with: puts every other step of the way, by the first of what is sought, [into] a list, as seen from [left] to [right]. */
    private fun seen(into: MutableList<Step>, left: Float, right: Float): (List<Offset?>) -> Unit {
        val been = mutableSetOf<Offset>()
        return { places -> if (places[0]?.let(been::add) == true && been.size % 2 == 0) into += Step(places, linesWritten(phone(), left, right)) }
    }

    /** How much of its [way], from a place to a place, what has come to [place] has behind it. */
    private fun behind(place: Offset, way: Pair<Offset, Offset>): Float = (place - way.first).getDistance() / (way.second - way.first).getDistance()

    /**
     * That [what] begins where it was ([from]), ends [to] where it stands, and goes there a step at a time without turning
     * back. The first frame of what comes lays it out and shows none of it: from the second on it is seen, at its beginning.
     */
    private fun assertGoes(what: String, places: List<Offset?>, from: Offset?, to: Offset?, near: Dp = ON_A_LINE, nearTheEnd: Dp = ON_A_LINE, steps: Int = STEPS) {
        val way = places.filterNotNull().drop(1)
        val said = way.joinToString(" ") { "${it.x.toInt()},${it.y.toInt()}" }
        assertTrue("$what is nowhere", way.isNotEmpty() && from != null && to != null)
        val apart = { one: Offset, other: Offset -> with(screen.density) { (one - other).getDistance().toDp() } }
        assertTrue("$what begins at $from: $said", apart(way.first(), from!!) <= near)
        assertTrue("$what ends at $to: $said", apart(way.last(), to!!) <= nearTheEnd)
        assertTrue("$what goes a step at a time: $said", way.toSet().size >= steps)
        val left = way.map { (it - way.last()).getDistance() }
        assertTrue("$what does not turn back: $said", left.zipWithNext().all { (now, next) -> next <= now + 1f })
    }

    /**
     * That [one] and [other], each on its [way][oneWay] from a place to a place, have the same share of it behind them in
     * every frame: they are on one ground, and what is ahead of it leaves the card it is on. The first [laidOut] in which both
     * are there lay them out and show neither.
     */
    private fun assertTogether(what: String, one: List<Offset?>, oneWay: Pair<Offset, Offset>, other: List<Offset?>, otherWay: Pair<Offset, Offset>, laidOut: Int = 1) {
        val shares = one.zip(other).mapNotNull { (here, there) -> if (here == null || there == null) null else behind(here, oneWay) to behind(there, otherWay) }.drop(laidOut)
        assertTrue("$what go together: $shares", shares.isNotEmpty() && shares.all { (mine, its) -> abs(mine - its) <= A_SHARE })
    }

    /**
     * That [what] of a recipe is seen on its way in [picture], half of it behind: on its field, which is whole and between
     * where it was on the card at [bounds] and where it is [to be][isToBe], and under the [name], whose letters are over no
     * more than the field's own edge.
     */
    private fun assertTheDrawingGoes(what: String, picture: Bitmap, bounds: Rect, name: Rect, was: Field, isToBe: Field) {
        val field = fieldIn(picture, was.colour, bounds, isToBe.top.toFloat(), was.bottom.toFloat())
        val said = "from $was to $isToBe: $field, with the name at $name"
        assertTrue("$what is on a whole field $said", field.height > was.height && field.height < isToBe.height)
        assertTrue("$what goes under the name $said", field.top + ITS_EDGE.px >= name.bottom)
        val onIt = coloursIn(picture, Rect(bounds.left + IN_THE_FIELD.px, field.top + A_STEP.px, bounds.left + IN_THE_FIELD.px + field.height, field.bottom - A_STEP.px))
        assertTrue("$what is on its field $said", PARTS.maxOf { part -> onIt.maxOf { abs(part(it) - part(was.colour)) } } > TO_BE_SEEN)
    }

    /** The field a drawing lies on, as a picture has it down a line just inside its side: in its [colour] from its [top] to its [bottom]. */
    private data class Field(val colour: Int, val top: Int, val bottom: Int) {
        val height: Int get() = bottom - top
    }

    /** The field of [colour] in [picture], the tallest between the lines [from] and [to]: of a card at [bounds], or of its recipe, whose field begins further out. */
    private fun fieldIn(picture: Bitmap, colour: Int, bounds: Rect, from: Float, to: Float): Field {
        val x = (bounds.left + IN_THE_FIELD.px).toInt()
        val runs = mutableListOf(Field(colour, 0, 0))
        for (y in from.toInt()..to.toInt()) {
            if (apart(listOf(picture.getPixel(x, y)), listOf(colour)) > A_SHADE) continue
            val run = runs.last()
            if (run.bottom == y - 1) runs[runs.lastIndex] = run.copy(bottom = y) else runs += Field(colour, y, y)
        }
        return runs.maxBy { it.height }
    }

    /**
     * That [what], [read] from the server while the screen was on its way, is seen in no frame before the one in which the
     * screen, told by its [name], is [inPlace]: laid out on the way, it would hold the next step of it up.
     */
    private fun assertWaits(what: String, read: List<Offset?>, name: List<Offset?>, inPlace: Offset?) {
        val onTheWay = onTheWay(name, inPlace)
        assertTrue("$what waits for the end of the way: $onTheWay frames of it", onTheWay > STEPS && read.take(onTheWay).all { it == null })
    }

    /**
     * That [what] has its place on the screen from the first frame of the screen to the last: what the server says comes where a
     * place was kept for it, and moves nothing. The screen goes all of it together, in one size at a time, which its bar tells
     * by how far apart its [arrows] and [shares] are; [opened] has the three where they stand once it is open.
     */
    private fun assertKeepsItsPlace(what: String, places: List<Offset?>, arrows: List<Offset?>, shares: List<Offset?>, opened: List<Offset?>) {
        val (place, arrow, share) = opened.map { it!! }
        val moved = places.indices.mapNotNull { frame ->
            val (here, beside, across) = listOf(places, arrows, shares).map { it[frame] ?: return@mapNotNull null }
            val size = (across.x - beside.x) / (share.x - arrow.x)
            (here.y - beside.y) / size - (place.y - arrow.y)
        }
        assertTrue("$what keeps its place: ${moved.map { it.toInt() }}", moved.size > STEPS && moved.all { abs(it) <= A_PIXEL })
    }

    /** That [what] is there with the screen, whose way back the [arrow] is: in the first frame there is of it. */
    private fun assertComesWith(what: String, places: List<Offset?>, arrow: List<Offset?>) {
        val first = arrow.indexOfFirst { it != null }
        assertTrue("$what is there with the screen: ${places.map { it?.y?.toInt() }}", first >= 0 && places.drop(first).all { it != null })
    }

    /**
     * That [what] is seen empty in none of the [steps] of its way, by the share of its lines of pixels that have something on
     * them: of the [part] looked at, from a line to a line, by where things are in that step; null where it is too small to tell.
     */
    private fun assertWritten(what: String, steps: List<Step>, part: (List<Offset?>) -> Pair<Float, Float>?) {
        val shares = steps.mapNotNull { step ->
            part(step.places)?.let { (top, bottom) -> step.lines.slice(top.toInt() until bottom.toInt()).run { count { it } / size.toFloat() } }
        }
        assertTrue("$what is empty in no step of its way: $shares", shares.size >= STEPS / 2 && shares.all { it >= A_TENTH })
    }

    /** For how many frames the screen, told by its [name], is on its way to where it is [inPlace]. */
    private fun onTheWay(name: List<Offset?>, inPlace: Offset?): Int = name.indexOfLast { it == null || (it - inPlace!!).getDistance() > IN_ITS_PLACE } + 1

    private val Dp.px: Float get() = with(screen.density) { toPx() }

    /** What the phone shows now. */
    private fun phone(): Bitmap = checkNotNull(screen.picture()) { "The device gives a picture" }

    /** The colours of [picture] within [bounds]. */
    private fun coloursIn(picture: Bitmap, bounds: Rect): List<Int> =
        (bounds.top.toInt()..bounds.bottom.toInt()).flatMap { y -> (bounds.left.toInt()..bounds.right.toInt()).map { x -> picture.getPixel(x, y) } }

    /**
     * The colours of [picture] down a line just inside the side of the card at [bounds], where no words pass, from above
     * the card to under it, as far as its ground reaches two fifths of the way out.
     */
    private fun coloursDown(picture: Bitmap, bounds: Rect): List<Int> {
        val more = with(screen.density) { 24.dp.toPx() }
        val x = bounds.left + with(screen.density) { 2.dp.toPx() }
        val top = maxOf(bounds.top - more, bounds.top * 0.7f)
        val bottom = minOf(bounds.bottom + more, bounds.bottom + (picture.height - bounds.bottom) * 0.3f)
        return (top.toInt()..bottom.toInt()).map { y -> picture.getPixel(x.toInt(), y) }
    }

    /**
     * Which of the lines of pixels of [picture], from [left] to [right], have something on them: letters, or a button's edge.
     * A card on a screen's ground is not told from it, for the two are hardly a shade apart.
     */
    private fun linesWritten(picture: Bitmap, left: Float, right: Float): BooleanArray {
        val line = IntArray((right - left).toInt())
        return BooleanArray(picture.height) { y ->
            picture.getPixels(line, 0, line.size, left.toInt(), y, line.size, 1)
            PARTS.any { part -> line.maxOf(part) - line.minOf(part) > TO_BE_SEEN }
        }
    }

    /** The colours of [picture] just inside the side of the card at [bounds], from its top to its bottom: it has nothing but its ground there, and neither has a screen over it. */
    private fun coloursAtTheSide(picture: Bitmap, bounds: Rect): List<Int> {
        val x = bounds.left + with(screen.density) { 2.dp.toPx() }
        return (bounds.top.toInt()..bounds.bottom.toInt()).map { y -> picture.getPixel(x.toInt(), y) }
    }

    /** The colours of [picture] under the room of the screens, where the system has its bar, down a line [x] from the side. */
    private fun coloursUnderTheScreens(picture: Bitmap, x: Float): List<Int> {
        val (window, bar) = windowAndNavigationBar()
        return (window - bar until window).map { y -> picture.getPixel(x.toInt(), y) }
    }

    /** How far apart [one] and [other] are where they are the furthest, of 255. */
    private fun apart(one: List<Int>, other: List<Int>): Int =
        PARTS.maxOf { part -> one.zip(other).maxOf { (here, there) -> abs(part(here) - part(there)) } }

    /** That [colours] are one: nothing of the list shows through the ground of a card on its way. */
    private fun assertOneColour(colours: List<Int>) {
        assertTrue("The ground was seen on its way", colours.isNotEmpty())
        val apart = PARTS.maxOf { part -> colours.maxOf(part) - colours.minOf(part) }
        assertTrue("The ground is whole on its way: its colour is $apart apart", apart <= A_SHADE)
    }

    /** That what is seen [now] is what [was] there, neither faded nor gone from its place. */
    private fun assertAsItWas(what: String, was: List<Int>, now: List<Int>) {
        assertTrue("$what has words to see", PARTS.maxOf { part -> was.maxOf(part) - was.minOf(part) } > 100)
        val apart = apart(was, now)
        assertTrue("$what is as it was: a colour is $apart apart", apart <= AN_EDGE)
    }

    /** A finger that has gone [progress] of the way from the screen's edge. */
    private fun finger(progress: Float) = BackEventCompat(touchX = 40f + 600f * progress, touchY = 900f, progress = progress, swipeEdge = BackEventCompat.EDGE_LEFT)

    private companion object {
        /** A change of screens takes three tenths of a second, 19 frames; the rest are the frames it starts in and stands in. */
        const val FRAMES = 28

        /** In how many places at least something on its way is seen, so that a jump at the start or at the end is not a way. */
        const val STEPS = 8

        /** In milliseconds of the test's own time, longer than the instance takes to answer what a screen asks for as it sets off. */
        const val ANSWERED = 1_000L

        /** How near its place a name is in it, in pixels: a step before the end of a way as long as half a phone it is further off. */
        const val IN_ITS_PLACE = 0.2f

        /** How near its place on the screen something is in it, in pixels. */
        const val A_PIXEL = 1f

        /** How far from a card's side a line is that passes its drawing's field, and the recipe's, beside the drawing itself. */
        val IN_THE_FIELD = 14.dp

        /** How much of a drawing's field has nothing of the drawing over it, with what a line of a name leaves empty under its letters. */
        val ITS_EDGE = 12.dp

        /** How far under a recipe's name its drawing is looked for, all of the field it lies on. */
        val UNDER_THE_NAME = 200.dp

        /** How many times as long a motion takes where a step of it is to be small beside a card. */
        const val SLOWER = 3

        /** The pace at which a frame, of 16 ms, holds more than the 300 ms a change of screens takes. */
        const val LONG_FRAMES = 0.04f

        /**
         * How near two places of one text are to be its line's own: a name's letters are of another size on a card, and it
         * stands a little higher or lower on the ground there than in the screen's bar.
         */
        val ON_A_LINE = 6.dp

        /** How near its place a name is in the last two or three steps of its way. */
        val A_STEP = 2.dp

        val PARTS = listOf<(Int) -> Int>(Color::red, Color::green, Color::blue)

        /** How far apart two readings of one colour may be. */
        const val A_SHADE = 2

        /** How far apart the edges of a letter may be, which are drawn a shade otherwise while a card is on its way over the list. */
        const val AN_EDGE = 10

        /** How far apart the shares may be that two texts have behind them of their ways: a frame ahead, one is by a tenth and more. */
        const val A_SHARE = 0.03f

        /** The curve of every change of screens: how much of the way is behind at a share of the time, or of the finger's way. */
        val CURVE = CubicBezierEasing(0.2f, 0f, 0f, 1f)

        /** How far a colour of what is seen on the ground is from the ground's: a letter's, a tenth of the way in sight. */
        const val TO_BE_SEEN = 24

        /** How many of the lines of a part of the ground have something on them at least: of a plan's screen in its place, over a quarter. */
        const val A_TENTH = 0.1f

        /** What is left out at the sides and at the end of a ground, whose corners and edge are there. */
        val A_SIDE = 8.dp

        /** The height from which a ground with nothing on it is seen as an empty sheet, and is no card's own edge. */
        val A_SHEET = 64.dp

        /** How high a title of one line is in a screen's bar, and what of a long card is looked at under it. */
        val A_TITLE = 40.dp
        val A_CARD = 240.dp

        /** How far apart the two may be: the list is laid out, and the way begins, with the finger a little on its own. */
        const val WITH_THE_FINGER = 0.1f

        /** In which frame after the tap a recipe is turned back, two thirds of its time gone. */
        const val TURNED_AFTER = 14

        /** In which frame of a recipe's way back the list is left, with the recipe over a third of what it uncovers. */
        const val LEFT_AFTER = 9

        /** How near the end of what covers a card a finger is put on the card: no nearer than its round corners, at its side, are to its end. */
        val RIGHT_UNDER = 8.dp

        /** Within how many frames of a tap the screen it opens is there. */
        const val COMES_WITHIN = 4

        /** How near what stands in the bar of a screen is to the corner of the ground it is on, however small that is. */
        val ON_THE_GROUND = 64.dp

        /** A word of both languages that a handful of the catalogue's recipes have in what they are called or about. */
        const val FEW = "banana"
    }
}
