package com.wateralarms.waterreminder.ui

import com.wateralarms.waterreminder.ui.components.LocalVolumeUnit
import androidx.compose.runtime.CompositionLocalProvider
import android.app.Activity
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.wateralarms.waterreminder.ads.AdBanner
import com.wateralarms.waterreminder.ads.Ads
import com.wateralarms.waterreminder.ads.NativeAds
import com.wateralarms.waterreminder.data.HydrationStore
import com.wateralarms.waterreminder.rating.Rating
import com.wateralarms.waterreminder.ui.components.GradientBackground
import com.wateralarms.waterreminder.ui.components.HistoryTabIcon
import com.wateralarms.waterreminder.ui.components.HomeTabIcon
import com.wateralarms.waterreminder.ui.components.ProfileTabIcon
import com.wateralarms.waterreminder.ui.components.RewardsTabIcon
import com.wateralarms.waterreminder.ui.components.TabGradient
import com.wateralarms.waterreminder.ui.components.LocalTourTargets
import com.wateralarms.waterreminder.ui.components.TourOverlay
import com.wateralarms.waterreminder.ui.components.TourPrefs
import com.wateralarms.waterreminder.ui.components.TourTarget
import com.wateralarms.waterreminder.ui.components.TourTargets
import com.wateralarms.waterreminder.ui.components.tourTarget
import androidx.compose.runtime.mutableStateOf
import com.wateralarms.waterreminder.ui.screens.AboutScreen
import com.wateralarms.waterreminder.ui.screens.DrinkingScreen
import com.wateralarms.waterreminder.ui.screens.EditProfileScreen
import com.wateralarms.waterreminder.ui.screens.GoalScreen
import com.wateralarms.waterreminder.ui.screens.HistoryScreen
import com.wateralarms.waterreminder.ui.screens.HomeScreen
import com.wateralarms.waterreminder.ui.screens.NameScreen
import com.wateralarms.waterreminder.ui.screens.PrivacyScreen
import com.wateralarms.waterreminder.ui.screens.ProfileScreen
import com.wateralarms.waterreminder.ui.screens.RewardsScreen
import com.wateralarms.waterreminder.ui.screens.WeightScreen
import com.wateralarms.waterreminder.ui.screens.WelcomeScreen
import com.wateralarms.waterreminder.ui.theme.HydroColors
import com.wateralarms.waterreminder.ui.theme.fs
import com.wateralarms.waterreminder.ui.theme.hexAlpha
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

private object Routes {
    const val WELCOME = "welcome"
    const val NAME = "name"
    const val WEIGHT = "weight"
    const val GOAL = "goal"
    const val MAIN = "main"
    const val DRINKING = "drinking/{amount}"
    const val EDIT_PROFILE = "edit_profile"
    const val PRIVACY = "privacy"
    const val ABOUT = "about"
}

@Composable
fun HydroNavHost(
    store: HydrationStore,
    requestNotifications: (onResult: (Boolean) -> Unit) -> Unit,
    openHomeEvents: Flow<Unit>,
) {
    val nav = rememberNavController()
    val state by store.state.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val activity = LocalContext.current as Activity
    val scope = rememberCoroutineScope()

    // First-run tour: armed when onboarding finishes, so existing users never see it.
    var showTour by remember { mutableStateOf(TourPrefs.isPending(activity)) }

    val start = remember { if (store.state.value.user?.onboardingComplete == true) Routes.MAIN else Routes.WELCOME }

    // Tapping a reminder takes the user to the Home tab.
    LaunchedEffect(openHomeEvents) {
        openHomeEvents.collect {
            if (store.state.value.user?.onboardingComplete == true) {
                tab = 0
                if (!nav.popBackStack(Routes.MAIN, inclusive = false)) nav.resetTo(Routes.MAIN)
            }
        }
    }

    CompositionLocalProvider(LocalVolumeUnit provides state.settings.volumeUnit) {
    NavHost(
        nav,
        startDestination = start,
        enterTransition = { slideInHorizontally { it } },
        exitTransition = { slideOutHorizontally { -it / 3 } },
        popEnterTransition = { slideInHorizontally { -it / 3 } },
        popExitTransition = { slideOutHorizontally { it } },
    ) {
        composable(Routes.WELCOME) { WelcomeScreen { nav.navigate(Routes.NAME) } }
        composable(Routes.NAME) { NameScreen(store, { nav.popBackStack() }) { nav.navigate(Routes.WEIGHT) } }
        composable(Routes.WEIGHT) { WeightScreen(store, { nav.popBackStack() }) { nav.navigate(Routes.GOAL) } }
        composable(Routes.GOAL) {
            GoalScreen(store, requestNotifications) {
                TourPrefs.setPending(activity, true)
                showTour = true
                tab = 0
                nav.resetTo(Routes.MAIN)
            }
        }

        composable(Routes.MAIN) {
            MainTabs(
                tab = tab,
                onTab = { tab = it },
                showTour = showTour,
                onTourDone = {
                    TourPrefs.setPending(activity, false)
                    showTour = false
                },
                home = { HomeScreen(state, onRemoveEntry = store::removeEntry) { amount -> nav.navigate("drinking/$amount") } },
                history = { HistoryScreen(state) },
                rewards = { RewardsScreen(state) },
                profile = {
                    ProfileScreen(
                        state, store, requestNotifications,
                        onEditProfile = { nav.navigate(Routes.EDIT_PROFILE) },
                        onPrivacy = { nav.navigate(Routes.PRIVACY) },
                        onAbout = { nav.navigate(Routes.ABOUT) },
                        onLoggedOut = {
                            tab = 0
                            nav.resetTo(Routes.WELCOME)
                        },
                    )
                },
            )
        }

        composable(
            Routes.DRINKING,
            arguments = listOf(navArgument("amount") { type = NavType.IntType }),
            enterTransition = { slideInVertically { it } },
            popExitTransition = { slideOutVertically { it } },
        ) { entry ->
            val amount = entry.arguments?.getInt("amount") ?: 250
            DrinkingScreen(
                store, amount,
                onClose = { nav.popBackStack() },
                onSavedAndExit = {
                    nav.popBackStack()
                    // After a positive moment, gently ask for a rating (self-gated).
                    scope.launch {
                        delay(600)
                        Rating.maybeAskForRating(activity)
                    }
                },
            )
        }

        composable(
            Routes.EDIT_PROFILE,
            enterTransition = { slideInVertically { it } },
            popExitTransition = { slideOutVertically { it } },
        ) { EditProfileScreen(store) { nav.popBackStack() } }

        composable(Routes.PRIVACY) { PrivacyScreen { nav.popBackStack() } }
        composable(Routes.ABOUT) { AboutScreen { nav.popBackStack() } }
    }
    }
}

/** Clear the whole back stack and land on [route]. */
private fun NavHostController.resetTo(route: String) = navigate(route) {
    popUpTo(graph.id) { inclusive = true }
    launchSingleTop = true
}

private data class TabSpec(val label: String, val icon: @Composable (Color, Boolean) -> Unit)

private val TABS = listOf(
    TabSpec("Home") { c, focused -> HomeTabIcon(color = c, fill = if (focused) HydroColors.primary.hexAlpha(0x22) else null) },
    TabSpec("History") { c, _ -> HistoryTabIcon(color = c) },
    TabSpec("Rewards") { c, _ -> RewardsTabIcon(color = c) },
    TabSpec("Profile") { c, _ -> ProfileTabIcon(color = c) },
)

@Composable
private fun MainTabs(
    tab: Int,
    onTab: (Int) -> Unit,
    showTour: Boolean,
    onTourDone: () -> Unit,
    home: @Composable () -> Unit,
    history: @Composable () -> Unit,
    rewards: @Composable () -> Unit,
    profile: @Composable () -> Unit,
) {
    // Load the Rewards native ad in the background so it is ready on arrival.
    val adsReady by Ads.ready.collectAsState()
    val context = LocalContext.current
    LaunchedEffect(adsReady) { if (adsReady) NativeAds.preload(context) }

    val tourTargets = remember { TourTargets() }
    CompositionLocalProvider(LocalTourTargets provides tourTargets) {
    Box(Modifier.fillMaxSize()) {
    GradientBackground(TabGradient) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (tab) {
                    0 -> home()
                    1 -> history()
                    2 -> rewards()
                    else -> profile()
                }
            }
            // Banner pinned above the tab bar on Home and History, as before.
            if (tab == 0 || tab == 1) AdBanner()
            TabBar(tab, onTab)
        }
    }
    // Above the status-bar scrim too, so the whole screen dims.
    if (showTour && tab == 0) TourOverlay(tourTargets, onTourDone)
    }
    }
}

@Composable
private fun TabBar(selected: Int, onTab: (Int) -> Unit) {
    Row(
        Modifier
            .tourTarget(TourTarget.TabBar)
            .fillMaxWidth()
            .shadow(8.dp)
            .background(HydroColors.surface)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .height(60.dp)
            .padding(top = 8.dp),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TABS.forEachIndexed { i, spec ->
            val focused = i == selected
            val color = if (focused) HydroColors.primary else HydroColors.textTertiary
            Column(
                Modifier
                    .width(72.dp)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onTab(i) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (focused) HydroColors.primary.hexAlpha(0x14) else Color.Transparent)
                        .padding(horizontal = 16.dp, vertical = 5.dp),
                ) {
                    spec.icon(color, focused)
                }
                Text(
                    spec.label,
                    fontSize = fs(11),
                    color = color,
                    fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }
}
