// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.DefaultNavTransitions
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.get
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.data.auth.BrowserCodes
import net.whiteravens.dietapp.data.config.LocalNetworkAccess
import net.whiteravens.dietapp.data.config.ServerConfigStore
import net.whiteravens.dietapp.data.config.webAppAddress
import net.whiteravens.dietapp.data.repository.AuthRepository
import net.whiteravens.dietapp.data.repository.ServerRepository
import net.whiteravens.dietapp.domain.ServerVersion
import net.whiteravens.dietapp.ui.common.asScreenState
import net.whiteravens.dietapp.ui.components.AppIcons
import net.whiteravens.dietapp.ui.components.ChangesViewModel
import net.whiteravens.dietapp.ui.components.ConfirmEmailNotice
import net.whiteravens.dietapp.ui.components.LocalWaitingChanges
import net.whiteravens.dietapp.ui.components.RefusedChangesNotice
import net.whiteravens.dietapp.ui.components.ConfirmEmailViewModel
import net.whiteravens.dietapp.ui.components.LocalBrowserCode
import net.whiteravens.dietapp.ui.components.LocalNetworkDialog
import net.whiteravens.dietapp.ui.components.LIST_PANE
import net.whiteravens.dietapp.ui.components.GrowingCard
import net.whiteravens.dietapp.ui.components.GrowingCards
import net.whiteravens.dietapp.ui.components.LocalScreenShown
import net.whiteravens.dietapp.ui.components.LocalWebApp
import net.whiteravens.dietapp.ui.components.ScreenShown
import net.whiteravens.dietapp.ui.components.OneColumn
import net.whiteravens.dietapp.ui.components.Panes
import net.whiteravens.dietapp.ui.components.Passing
import net.whiteravens.dietapp.ui.components.ServerVersionNotice
import net.whiteravens.dietapp.ui.components.Text
import net.whiteravens.dietapp.ui.components.TimeZoneViewModel
import net.whiteravens.dietapp.ui.components.grownCard
import net.whiteravens.dietapp.notify.DiaryAsked
import net.whiteravens.dietapp.notify.WaterShortcuts
import net.whiteravens.dietapp.ui.screens.about.AboutScreen
import net.whiteravens.dietapp.ui.screens.about.LibrariesScreen
import net.whiteravens.dietapp.ui.screens.account.AccountScreen
import net.whiteravens.dietapp.ui.screens.account.AccountSection
import net.whiteravens.dietapp.ui.screens.auth.AuthScreen
import net.whiteravens.dietapp.ui.screens.dashboard.DashboardScreen
import net.whiteravens.dietapp.ui.screens.diary.DiaryScreen
import net.whiteravens.dietapp.ui.screens.favorites.FavoritesScreen
import net.whiteravens.dietapp.ui.screens.more.MoreScreen
import net.whiteravens.dietapp.ui.screens.notifications.NotificationsScreen
import net.whiteravens.dietapp.ui.screens.products.ProductsScreen
import net.whiteravens.dietapp.ui.screens.pantry.PantryScreen
import net.whiteravens.dietapp.ui.screens.plans.MealPlansScreen
import net.whiteravens.dietapp.ui.screens.plans.SplitScreen
import net.whiteravens.dietapp.ui.screens.plans.NewPlanScreen
import net.whiteravens.dietapp.ui.screens.plans.PlanDetailScreen
import net.whiteravens.dietapp.ui.screens.profiles.ProfileFormScreen
import net.whiteravens.dietapp.ui.screens.profiles.ProfileSection
import net.whiteravens.dietapp.ui.screens.profiles.ProfilesScreen
import net.whiteravens.dietapp.ui.screens.recipes.Listed
import net.whiteravens.dietapp.ui.screens.recipes.RecipeBesideTheList
import net.whiteravens.dietapp.ui.screens.recipes.RecipeDetailScreen
import net.whiteravens.dietapp.ui.screens.recipes.RecipeFormScreen
import net.whiteravens.dietapp.ui.screens.recipes.RecipesScreen
import net.whiteravens.dietapp.ui.screens.shopping.ShoppingScreen
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import javax.inject.Inject
import kotlin.reflect.KClass
import net.whiteravens.dietapp.ui.theme.Motion

// ── Routes ───────────────────────────────────────────────────────────────────

@Serializable object DashboardRoute
@Serializable object PlansRoute
/** A plan's screen, at a [day] and a [meal] where a link names them, or grown out of a card: its key ([card]) and the plan's [name] on it. */
@Serializable data class PlanDetailRoute(val planId: String, val day: String? = null, val meal: String? = null, val card: String? = null, val name: String? = null)
@Serializable object RecipesRoute
/** A recipe's screen, of a meal's [portion] where a plan opens it, or grown out of a card: its key ([card]) and the recipe's [name] on it. */
@Serializable data class RecipeDetailRoute(val recipeId: String, val portion: String? = null, val whole: Boolean = false, val card: String? = null, val name: String? = null)
@Serializable data class RecipeFormRoute(val recipeId: String? = null)
/** The shopping lists; a link from the card after a change of a plan names the list it leads to, of a profile and a plan. */
@Serializable data class ShoppingRoute(
    val profileId: String? = null,
    val planId: String? = null,
    val listId: String? = null,
    /** Of a plan made together: the household list of both plans is proposed once the plan is read. */
    val together: Boolean = false,
)
@Serializable object MoreRoute
/** The account's settings, at the section a link names (`AccountSection`'s name), or at their list. */
@Serializable data class AccountRoute(val section: String? = null)
@Serializable object AboutRoute
@Serializable object LibrariesRoute
@Serializable object NotificationsRoute
@Serializable object ProfilesRoute
/** A profile's form, or a new one's; [section] (`ProfileSection`'s name) is opened beside the first, as a link asks. */
@Serializable data class ProfileFormRoute(val profileId: String? = null, val section: String? = null)
@Serializable object FavoritesRoute
@Serializable object PantryRoute
@Serializable object ProductsRoute
/** The diary: of a profile and a day where they are named, with the window that adds an entry open where [adding], and the camera over it where [scanning]. */
@Serializable data class DiaryRoute(val profileId: String? = null, val date: String? = null, val adding: Boolean = false, val scanning: Boolean = false)
@Serializable data class NewPlanRoute(val profileId: String, val startDate: String? = null)
@Serializable object SplitRoute

/** The profile whose weights the dashboard brings into view, which a weight reminder opened leaves it. */
private const val SHOW_WEIGHT_OF = "showWeightOf"

/** The profile whose water the dashboard brings into view, which a reminder of water opened leaves it. */
private const val SHOW_WATER_OF = "showWaterOf"

/** What a list's screen has open beside it in a wide window: the id, kept with the list. */
private const val OPEN_BESIDE = "openBeside"

/** Which of the tabs opens the screen of [destination]; null for one no tab opens. */
private fun tabOf(destination: NavDestination): Int? =
    topLevelDestinations.indexOfFirst { tab -> destination.hierarchy.any { it.hasRoute(tab.routeClass) } }.takeIf { it >= 0 }

/** Whether this change of screen goes from one tab to another: the screen fades then rather than slides. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.betweenTabs() =
    tabOf(initialState.destination) != null && tabOf(targetState.destination) != null

/** Whether [entry] is a screen grown out of the card it was opened from. */
private fun grew(entry: NavBackStackEntry): Boolean = when {
    entry.destination.hasRoute(RecipeDetailRoute::class) -> entry.toRoute<RecipeDetailRoute>().card != null
    entry.destination.hasRoute(PlanDetailRoute::class) -> entry.toRoute<PlanDetailRoute>().card != null
    else -> false
}

/**
 * Has the screen of [entry] [open] another while it is the one open itself: of two cards pressed at once, the second opens
 * nothing. The other grows out of its [card] where the screen of [entry] is at rest, and comes from the side where one is
 * still on its way back over it.
 */
private inline fun NavHostController.openFrom(entry: NavBackStackEntry, card: GrowingCard?, open: NavHostController.(GrowingCard?) -> Unit) {
    if (currentBackStackEntry == entry) open(card?.takeIf { entry.lifecycle.currentState == Lifecycle.State.RESUMED })
}

/** A destination whose screen stands in its own room, and knows which it is and its coming and going ([LocalScreenShown]), for its cards that grow. */
private inline fun <reified T : Any> NavGraphBuilder.screen(noinline content: @Composable (NavBackStackEntry) -> Unit) {
    val screens = provider[ComposeNavigator::class]
    composable<T> { entry ->
        val coming = transition.animateFloat({ Motion.screen() }, label = "coming") { if (it == EnterExitState.Visible) 1f else 0f }
        val shown = remember(entry, this, coming) { ScreenShown(entry.id, this, coming, isLast = { screens.backStack.value.lastOrNull() == entry }) }
        CompositionLocalProvider(LocalScreenShown provides shown) { InItsRoom(tabOf(entry.destination), shown) { content(entry) } }
    }
}

/**
 * A destination of one column: in a wide window its screen stands in a column of `ONE_COLUMN` at most in the middle of
 * its room, as the web holds its pages of one column; elsewhere it has the whole width.
 */
private inline fun <reified T : Any> NavGraphBuilder.oneColumn(noinline content: @Composable (NavBackStackEntry) -> Unit) {
    screen<T> { entry -> OneColumn(wideWindow()) { content(entry) } }
}

/**
 * Signed-in state for the root switch (null while the token store loads), the version of the
 * server, asked when the app starts and again whenever the server's address changes, and the
 * address of its web application. At the start, a session signed out of offline is revoked on
 * the server if it can be now.
 */
@HiltViewModel
class RootViewModel @Inject constructor(
    auth: AuthRepository,
    private val serverConfig: ServerConfigStore,
    private val server: ServerRepository,
    private val localNetwork: LocalNetworkAccess,
    browserCodes: BrowserCodes,
    private val shortcuts: WaterShortcuts,
) : ViewModel() {
    val isSignedIn: StateFlow<Boolean?> = auth.isSignedIn
        .map { it as Boolean? }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val serverVersion: StateFlow<ServerVersion> = server.version.asScreenState(viewModelScope)

    /** Where the server's web application is, which the app opens for what it leaves to it; null before a server is chosen. */
    val webApp: StateFlow<String?> = serverConfig.baseUrl
        .map(::webAppAddress)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** A code that signs the browser in to the account, for the pages of the web application the app opens. */
    val browserCode: () -> String? = browserCodes::next

    private val _localNetworkMissing = MutableStateFlow(false)

    /** The server is on the local network, which the app may not reach yet (Android 17). */
    val localNetworkMissing: StateFlow<Boolean> = _localNetworkMissing.asStateFlow()

    init {
        viewModelScope.launch {
            serverConfig.baseUrl.distinctUntilChanged().collectLatest {
                checkLocalNetwork()
                server.refresh()
            }
        }
        viewModelScope.launch { auth.retryRevocation() }
    }

    /** The icon's shortcuts adding water, made anew in the phone's language of the moment while an account is signed in. */
    fun offerShortcuts() = shortcuts.publish()

    /** Asked again when the app comes to the front: the permission may have been given in the settings since. */
    fun checkLocalNetwork() {
        viewModelScope.launch {
            val host = serverConfig.current().toHttpUrlOrNull()?.host
            _localNetworkMissing.value = host != null && !localNetwork.allowed() && localNetwork.isLocal(host)
        }
    }
}

/**
 * Root switch: auth screen for signed-out, tabbed shell for signed-in. The
 * token store drives it reactively, so sign-in, token expiry and sign-out all
 * land on the right flow without explicit navigation.
 */
@Composable
fun DietAppRoot(
    openNotifications: Boolean = false,
    onNotificationsOpened: () -> Unit = {},
    openWaterOf: String? = null,
    onWaterOpened: () -> Unit = {},
    openDiaryOf: DiaryAsked? = null,
    onDiaryOpened: () -> Unit = {},
    viewModel: RootViewModel = hiltViewModel(),
) {
    val signedIn by viewModel.isSignedIn.collectAsStateWithLifecycle()
    val serverVersion by viewModel.serverVersion.collectAsStateWithLifecycle()
    val localNetworkMissing by viewModel.localNetworkMissing.collectAsStateWithLifecycle()
    val webApp by viewModel.webApp.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.checkLocalNetwork()
        onPauseOrDispose {}
    }
    if (localNetworkMissing) LocalNetworkDialog(onAnswered = viewModel::checkLocalNetwork)
    CompositionLocalProvider(LocalWebApp provides webApp, LocalBrowserCode provides viewModel.browserCode) {
        when (signedIn) {
            null -> Box(Modifier.fillMaxSize()) // token store still loading; next frame decides
            false -> AuthScreen(serverVersion = serverVersion)
            true -> {
                LaunchedEffect(viewModel) { viewModel.offerShortcuts() }
                MainScaffold(serverVersion, openNotifications, onNotificationsOpened, openWaterOf, onWaterOpened, openDiaryOf, onDiaryOpened)
            }
        }
    }
}

// ── Signed-in shell ──────────────────────────────────────────────────────────

private data class TopLevelDestination(
    val route: Any,
    val routeClass: KClass<*>,
    val icon: ImageVector,
    @StringRes val label: Int,
    /** The icon while the tab is chosen: the filled form of [icon] where the set has one. */
    val chosenIcon: ImageVector = icon,
)

private val topLevelDestinations = listOf(
    TopLevelDestination(DashboardRoute, DashboardRoute::class, AppIcons.Home, R.string.tab_dashboard, AppIcons.HomeFilled),
    TopLevelDestination(PlansRoute, PlansRoute::class, AppIcons.DateRange, R.string.tab_meal_plans, AppIcons.DateRangeFilled),
    TopLevelDestination(RecipesRoute, RecipesRoute::class, AppIcons.Restaurant, R.string.nav_recipes),
    TopLevelDestination(ShoppingRoute(), ShoppingRoute::class, AppIcons.ShoppingCart, R.string.nav_shopping, AppIcons.ShoppingCartFilled),
    TopLevelDestination(MoreRoute, MoreRoute::class, AppIcons.Menu, R.string.nav_more),
)

/**
 * The tabs and what opens from them. With [openNotifications], a tap on a phone's notification
 * asked for the list of notifications: it is opened, and [onNotificationsOpened] says so. With
 * [openWaterOf], a tap on a reminder of water asked for that profile's water: the dashboard is
 * opened at it, and [onWaterOpened] says so. With [openDiaryOf], a tap on a reminder to write the
 * day down asked for that day of the profile's diary: it is opened over the dashboard, and
 * [onDiaryOpened] says so.
 */
@Composable
private fun MainScaffold(
    serverVersion: ServerVersion,
    openNotifications: Boolean,
    onNotificationsOpened: () -> Unit,
    openWaterOf: String?,
    onWaterOpened: () -> Unit,
    openDiaryOf: DiaryAsked?,
    onDiaryOpened: () -> Unit,
    confirmEmail: ConfirmEmailViewModel = hiltViewModel(),
    changes: ChangesViewModel = hiltViewModel(),
    timeZone: TimeZoneViewModel = hiltViewModel(),
) {
    val confirmation by confirmEmail.state.collectAsStateWithLifecycle()
    val waiting by changes.waiting.collectAsStateWithLifecycle()
    val refused by changes.refused.collectAsStateWithLifecycle()
    // Read again whenever the app comes to the front: an address confirmed in the browser takes the notice away.
    LifecycleResumeEffect(confirmEmail) {
        confirmEmail.load()
        onPauseOrDispose {}
    }
    // The phone's time zone, whose hours the account's reminders keep, saved as the account's where it is another.
    LifecycleResumeEffect(timeZone) {
        timeZone.keep()
        onPauseOrDispose {}
    }
    val navController = rememberNavController()
    // What a list has just opened, as the list has it: the recipe's screen shows it from its first moment.
    var opened by remember { mutableStateOf<Listed?>(null) }
    // From a list or a card of [entry]'s screen, out of the [card] where there is one.
    val openRecipe = { entry: NavBackStackEntry, id: String, listed: Listed?, card: GrowingCard? ->
        navController.openFrom(entry, card) { from ->
            opened = listed
            navigate(RecipeDetailRoute(id, card = from?.key, name = from?.name))
        }
    }
    val openPlan = { entry: NavBackStackEntry, id: String, day: String?, card: GrowingCard? ->
        navController.openFrom(entry, card) { from -> navigate(PlanDetailRoute(id, day, card = from?.key, name = from?.name)) }
    }
    LaunchedEffect(openNotifications) {
        if (openNotifications) {
            navController.navigate(NotificationsRoute) { launchSingleTop = true }
            onNotificationsOpened()
        }
    }
    LaunchedEffect(openWaterOf) {
        if (openWaterOf != null) {
            navController.popBackStack<DashboardRoute>(inclusive = false)
            navController.getBackStackEntry<DashboardRoute>().savedStateHandle[SHOW_WATER_OF] = openWaterOf
            onWaterOpened()
        }
    }
    LaunchedEffect(openDiaryOf) {
        openDiaryOf?.let { asked ->
            navController.navigate(DiaryRoute(asked.profileId, asked.day)) { popUpTo<DashboardRoute>() }
            onDiaryOpened()
        }
    }
    val backStackEntry by navController.currentBackStackEntryAsState()
    // The tab whose screen is open; null while one is that no tab opens.
    val selected = backStackEntry?.destination?.let(::tabOf)
    // The tabs stand in a rail at the start of a wide window, in the bar at the bottom otherwise.
    val wide = wideWindow()
    val pick = { index: Int ->
        navController.navigate(topLevelDestinations[index].route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    // The screens have the whole window, and each keeps clear of what stands around it: of the system's bars and of the notice
    // at the bottom, and a tab's of the tabs as well. The notices keep clear of as much of the tabs as is seen.
    val rail = remember { Taken() }
    val bar = remember { Taken() }
    val notice = remember { Taken() }
    val inSight = remember { ScreensInSight() }
    val system = ScaffoldDefaults.contentWindowInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
    val besideTheTabs = system.union(if (wide) rail else bar)
    val besideWhatIsSeen = BesideWhatIsSeen(system, besideTheTabs) { inSight.shareOfTheTabs }
    val rooms = Rooms(ofTheTabs = besideTheTabs.add(notice), others = system.add(notice), inSight = inSight)
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars.union(besideWhatIsSeen.only(WindowInsetsSides.Horizontal)))) {
                ServerVersionNotice(serverVersion, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                RefusedChangesNotice(refused, onSeen = changes::dismiss, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            }
        },
    ) { padding ->
        val under = PaddingValues(top = padding.calculateTopPadding())
        Shell(
            wide,
            tabs = { Tabs(selected, inSight, wide, Modifier.onSizeChanged { if (wide) rail.atStart = it.width else bar.atBottom = it.height }, pick) },
            // An address not confirmed is said over the bottom of the screen, as the web says it: it comes once the account is
            // read, and a screen that gets shorter at its bottom keeps what is on it where it is.
            notice = {
                Box(Modifier.zIndex(2f).windowInsetsPadding(besideWhatIsSeen).onSizeChanged { notice.atBottom = it.height }) {
                    ConfirmEmailNotice(
                        confirmation,
                        onResend = confirmEmail::resend,
                        onLater = confirmEmail::later,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            },
        ) {
            // Each screen's bar for when it is offline says how many changes made on the phone wait to be sent.
            Screens(Modifier.padding(under).consumeWindowInsets(under), waiting, rooms) {
                NavHost(
                    navController = navController,
                    startDestination = DashboardRoute,
                    // A screen deeper in comes from the side, a twelfth of the width, and goes back to it; one tab's
                    // screen fades into another's; a screen opened from a card grows out of it over the list, which stays
                    // as it is until it is covered, and goes back into the card over it.
                    enterTransition = {
                        when {
                            grew(targetState) || betweenTabs() -> fadeIn(Motion.screen())
                            else -> slideInHorizontally(Motion.screen()) { it / 12 } + fadeIn(Motion.screen())
                        }
                    },
                    exitTransition = {
                        when {
                            grew(targetState) -> ExitTransition.KeepUntilTransitionsFinished
                            betweenTabs() -> fadeOut(Motion.screen())
                            else -> slideOutHorizontally(Motion.screen()) { -it / 12 } + fadeOut(Motion.screen())
                        }
                    },
                    popEnterTransition = {
                        when {
                            grew(initialState) -> EnterTransition.None
                            betweenTabs() -> fadeIn(Motion.screen())
                            else -> slideInHorizontally(Motion.screen()) { -it / 12 } + fadeIn(Motion.screen())
                        }
                    },
                    popExitTransition = {
                        when {
                            grew(initialState) || betweenTabs() -> fadeOut(Motion.screen())
                            else -> slideOutHorizontally(Motion.screen()) { it / 12 } + fadeOut(Motion.screen())
                        }
                    },
                    // Under the back gesture a screen goes back a step at a time, as far as the finger has gone: one grown
                    // out of a card into the card, any other as the library has it, smaller over the screen before it.
                    predictivePopEnterTransition = { edge ->
                        if (grew(initialState)) EnterTransition.None else DefaultNavTransitions.predictivePopEnterTransition(this, edge)
                    },
                    predictivePopExitTransition = { edge ->
                        if (grew(initialState)) fadeOut(Motion.screen()) else DefaultNavTransitions.predictivePopExitTransition(this, edge)
                    },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    oneColumn<DashboardRoute> { entry ->
                        val weightOf by entry.savedStateHandle.getStateFlow<String?>(SHOW_WEIGHT_OF, null).collectAsStateWithLifecycle()
                        val waterOf by entry.savedStateHandle.getStateFlow<String?>(SHOW_WATER_OF, null).collectAsStateWithLifecycle()
                        DashboardScreen(
                            onCreateProfile = { navController.navigate(ProfilesRoute) },
                            onOpenPlan = { planId, card -> openPlan(entry, planId, null, card) },
                            onNewPlan = { profileId -> navController.navigate(NewPlanRoute(profileId)) },
                            onOpenNotifications = { navController.navigate(NotificationsRoute) },
                            onOpenDiary = { profileId, adding -> navController.navigate(DiaryRoute(profileId, adding = adding)) },
                            onScan = { profileId -> navController.navigate(DiaryRoute(profileId, adding = true, scanning = true)) },
                            showWeightOf = weightOf,
                            onWeightShown = { entry.savedStateHandle[SHOW_WEIGHT_OF] = null },
                            showWaterOf = waterOf,
                            onWaterShown = { entry.savedStateHandle[SHOW_WATER_OF] = null },
                            onEditProfile = { profileId -> navController.navigate(ProfileFormRoute(profileId, ProfileSection.GOAL.name)) },
                            onOpenMeal = { planId, day, meal -> navController.navigate(PlanDetailRoute(planId, day, meal)) },
                        )
                    }
                    oneColumn<PlansRoute> { entry ->
                        MealPlansScreen(
                            onOpenPlan = { planId, day, card -> openPlan(entry, planId, day, card) },
                            onNewPlan = { profileId, startDate -> navController.navigate(NewPlanRoute(profileId, startDate)) },
                            onCreateProfile = { navController.navigate(ProfilesRoute) },
                            onSplit = { navController.navigate(SplitRoute) },
                        )
                    }
                    oneColumn<SplitRoute> { SplitScreen(onBack = { navController.popBackStack() }) }
                    oneColumn<NewPlanRoute> {
                        NewPlanScreen(
                            onBack = { navController.popBackStack() },
                            // The plan made opens in place of the form.
                            onMade = { planId ->
                                navController.navigate(PlanDetailRoute(planId)) { popUpTo<NewPlanRoute> { inclusive = true } }
                            },
                        )
                    }
                    screen<PlanDetailRoute> { entry ->
                        val route = entry.toRoute<PlanDetailRoute>()
                        PlanDetailScreen(
                            from = grownCard(route.card, route.name, Passing.ACROSS),
                            onBack = { navController.popBackStack() },
                            onOpenRecipe = { recipe, portion, whole -> navController.navigate(RecipeDetailRoute(recipe, portion.toString(), whole)) },
                            onTurnAiOn = { navController.navigate(AccountRoute(AccountSection.AI.name)) },
                            onOpenDiary = { profileId, date -> navController.navigate(DiaryRoute(profileId, date)) },
                            onOpenPlanMeal = { planId, day, meal -> navController.navigate(PlanDetailRoute(planId, day, meal)) },
                            onOpenList = { list -> navController.navigate(ShoppingRoute(list.profileId, list.planId, list.id)) },
                            onOpenHouseholdList = { profileId, planId -> navController.navigate(ShoppingRoute(profileId, planId, together = true)) },
                        )
                    }
                    oneColumn<DiaryRoute> {
                        DiaryScreen(
                            onBack = { navController.popBackStack() },
                            onProfiles = { navController.navigate(ProfilesRoute) },
                            onOpenPlan = { planId, day -> navController.navigate(PlanDetailRoute(planId, day)) },
                            onOpenMeal = { planId, day, meal -> navController.navigate(PlanDetailRoute(planId, day, meal)) },
                            onEditProfile = { profileId -> navController.navigate(ProfileFormRoute(profileId, ProfileSection.GOAL.name)) },
                            onOpenList = { list -> navController.navigate(ShoppingRoute(list.profileId, list.planId, list.id)) },
                        )
                    }
                    screen<RecipesRoute> { entry ->
                        val wide = wideWindow()
                        // In a wide window a recipe opens beside the list, which keeps which one it is.
                        val open by entry.savedStateHandle.getStateFlow<String?>(OPEN_BESIDE, null).collectAsStateWithLifecycle()
                        // Narrowed with a recipe open beside the list, the recipe goes on on a screen of its own.
                        LaunchedEffect(wide, open) {
                            val id = open
                            if (!wide && id != null) {
                                entry.savedStateHandle[OPEN_BESIDE] = null
                                navController.navigate(RecipeDetailRoute(id))
                            }
                        }
                        Panes(
                            startWidth = LIST_PANE,
                            start = {
                                RecipesScreen(
                                    onOpenRecipe = { id, listed, card ->
                                        if (wide) {
                                            entry.savedStateHandle[OPEN_BESIDE] = id
                                        } else {
                                            openRecipe(entry, id, listed, card)
                                        }
                                    },
                                    onTurnAiOn = { navController.navigate(AccountRoute(AccountSection.AI.name)) },
                                    onWrite = { navController.navigate(RecipeFormRoute()) },
                                    beside = wide,
                                    open = open,
                                )
                            },
                            end = if (wide) {
                                {
                                    RecipeBesideTheList(
                                        open,
                                        onClose = { entry.savedStateHandle[OPEN_BESIDE] = null },
                                        onEdit = { navController.navigate(RecipeFormRoute(it)) },
                                    )
                                }
                            } else {
                                null
                            },
                        )
                    }
                    oneColumn<RecipeDetailRoute> { entry ->
                        val route = entry.toRoute<RecipeDetailRoute>()
                        // Widened over the list of the recipes it was opened from, the recipe goes beside the list.
                        val wide = wideWindow()
                        LaunchedEffect(wide) {
                            val list = navController.previousBackStackEntry
                            if (wide && navController.currentBackStackEntry == entry && list?.destination?.hasRoute(RecipesRoute::class) == true) {
                                list.savedStateHandle[OPEN_BESIDE] = route.recipeId
                                navController.popBackStack()
                            }
                        }
                        RecipeDetailScreen(
                            portion = route.portion?.toDoubleOrNull(),
                            whole = route.whole,
                            from = grownCard(route.card, route.name, Passing.AFTER),
                            listed = opened?.takeIf { it.recipe.id == route.recipeId },
                            onBack = { navController.popBackStack() },
                            onEdit = { navController.navigate(RecipeFormRoute(it)) },
                        )
                    }
                    oneColumn<RecipeFormRoute> { entry ->
                        val edited = entry.toRoute<RecipeFormRoute>().recipeId
                        RecipeFormScreen(
                            onBack = { navController.popBackStack() },
                            // The recipe saved opens in place of the form; an edit's old version is gone, and its
                            // view with it.
                            onSaved = { recipeId ->
                                navController.navigate(RecipeDetailRoute(recipeId)) {
                                    if (edited == null) popUpTo<RecipeFormRoute> { inclusive = true } else popUpTo<RecipeDetailRoute> { inclusive = true }
                                }
                            },
                            onOpenRecipe = { navController.navigate(RecipeDetailRoute(it)) },
                        )
                    }
                    screen<ShoppingRoute> {
                        // In a wide window the pantry stands beside the list, which leaves out what the pantry has.
                        Panes(
                            start = {
                                ShoppingScreen(
                                    onOpenPlan = { planId, day -> navController.navigate(PlanDetailRoute(planId, day)) },
                                    onTurnAiOn = { navController.navigate(AccountRoute(AccountSection.AI.name)) },
                                )
                            },
                            end = if (wideWindow()) {
                                { PantryScreen(onBack = null, onProfiles = { navController.navigate(ProfilesRoute) }) }
                            } else {
                                null
                            },
                        )
                    }
                    oneColumn<MoreRoute> { MoreScreen(onOpen = { navController.navigate(it) }) }
                    screen<AccountRoute> { entry ->
                        val asked = entry.toRoute<AccountRoute>().section
                        AccountScreen(onBack = { navController.popBackStack() }, asked = AccountSection.entries.firstOrNull { it.name == asked })
                    }
                    oneColumn<AboutRoute> {
                        AboutScreen(onBack = { navController.popBackStack() }, onLibraries = { navController.navigate(LibrariesRoute) })
                    }
                    oneColumn<LibrariesRoute> { LibrariesScreen(onBack = { navController.popBackStack() }) }
                    oneColumn<NotificationsRoute> {
                        NotificationsScreen(
                            onBack = { navController.popBackStack() },
                            onWeight = { profileId ->
                                navController.getBackStackEntry<DashboardRoute>().savedStateHandle[SHOW_WEIGHT_OF] = profileId
                                navController.popBackStack<DashboardRoute>(inclusive = false)
                            },
                            onWater = { profileId ->
                                navController.getBackStackEntry<DashboardRoute>().savedStateHandle[SHOW_WATER_OF] = profileId
                                navController.popBackStack<DashboardRoute>(inclusive = false)
                            },
                            onDiary = { profileId, day ->
                                navController.navigate(DiaryRoute(profileId, day.toString())) { popUpTo<NotificationsRoute> { inclusive = true } }
                            },
                            onPlan = { planId, day ->
                                navController.navigate(PlanDetailRoute(planId, day)) { popUpTo<NotificationsRoute> { inclusive = true } }
                            },
                            onPreferences = { navController.navigate(ProfilesRoute) { popUpTo<NotificationsRoute> { inclusive = true } } },
                            onProducts = { navController.navigate(ProductsRoute) { popUpTo<NotificationsRoute> { inclusive = true } } },
                        )
                    }
                    oneColumn<ProfilesRoute> {
                        ProfilesScreen(
                            onBack = { navController.popBackStack() },
                            onAdd = { navController.navigate(ProfileFormRoute()) },
                            onEdit = { navController.navigate(ProfileFormRoute(it)) },
                            onFirstPlan = {
                                navController.navigate(PlansRoute) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                }
                            },
                            onOpenDiary = { profileId ->
                                navController.navigate(DiaryRoute(profileId)) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                }
                            },
                        )
                    }
                    oneColumn<ProfileFormRoute> { entry ->
                        val asked = entry.toRoute<ProfileFormRoute>().section
                        ProfileFormScreen(
                            onBack = { navController.popBackStack() },
                            onSaved = { navController.popBackStack() },
                            asked = ProfileSection.entries.firstOrNull { it.name == asked },
                        )
                    }
                    oneColumn<FavoritesRoute> { entry ->
                        FavoritesScreen(
                            onBack = { navController.popBackStack() },
                            onOpenRecipe = { id, listed, card -> openRecipe(entry, id, listed, card) },
                            onRecipes = {
                                navController.navigate(RecipesRoute) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                }
                            },
                            onProfiles = { navController.navigate(ProfilesRoute) },
                        )
                    }
                    oneColumn<ProductsRoute> { ProductsScreen(onBack = { navController.popBackStack() }) }
                    oneColumn<PantryRoute> {
                        PantryScreen(onBack = { navController.popBackStack() }, onProfiles = { navController.navigate(ProfilesRoute) })
                    }
                }
            }
        }
    }
}

/**
 * The tabs, while a screen one of them opens is [inSight]: that one is chosen, the one [selected] where its screen is open.
 * They are seen as far as no other screen is there, under the back gesture at the finger's pace. They stand under the
 * screens: what comes over their screen comes over them too, and a screen that goes back into its card, or is held by the
 * finger, uncovers them on its way. Over one that goes to the side they stand, to be pressed at once. Going themselves, as
 * another screen opens, they open nothing.
 */
@Composable
private fun Tabs(selected: Int?, inSight: ScreensInSight, wide: Boolean, modifier: Modifier, onPick: (Int) -> Unit) {
    val chosen = selected ?: inSight.tab ?: return
    val tabs = topLevelDestinations.map { Tab(it.icon, stringResource(it.label), it.chosenIcon) }
    val over = selected != null && inSight.isOneFromTheSide
    val pick = { index: Int -> if (selected != null) onPick(index) }
    Box(modifier.zIndex(if (over) 1f else -1f).graphicsLayer { alpha = inSight.shareOfTheTabs }) {
        if (wide) TabRail(tabs, chosen, pick) else TabBar(tabs, chosen, pick)
    }
}

/**
 * The screens, each in its room of the [rooms], and the cards that grow into some of them, with how many changes wait to be
 * sent, which a screen's bar for when it is offline says.
 */
@Composable
private fun Screens(modifier: Modifier, waiting: Int, rooms: Rooms, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalWaitingChanges provides waiting, LocalRooms provides rooms) { GrowingCards(modifier, content) }
}
