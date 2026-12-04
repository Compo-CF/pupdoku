package com.compofelice.pupdoku

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.lifecycle.lifecycleScope
import com.compofelice.pupdoku.ads.AdManager
import com.compofelice.pupdoku.ads.LocalAds
import com.compofelice.pupdoku.game.GameStore
import com.compofelice.pupdoku.model.Challenges
import com.compofelice.pupdoku.model.Difficulty
import com.compofelice.pupdoku.services.Haptics
import com.compofelice.pupdoku.services.Music
import com.compofelice.pupdoku.services.Prefs
import com.compofelice.pupdoku.services.Sound
import com.compofelice.pupdoku.store.PlayBilling
import com.compofelice.pupdoku.ui.AchievementsScreen
import com.compofelice.pupdoku.ui.AppDeps
import com.compofelice.pupdoku.ui.ChallengeScreen
import com.compofelice.pupdoku.ui.GameScreen
import com.compofelice.pupdoku.ui.HomeScreen
import com.compofelice.pupdoku.ui.LocalApp
import com.compofelice.pupdoku.ui.LocalNav
import com.compofelice.pupdoku.ui.Nav
import com.compofelice.pupdoku.ui.OnboardingScreen
import com.compofelice.pupdoku.ui.PickerScreen
import com.compofelice.pupdoku.ui.Screen
import com.compofelice.pupdoku.ui.SettingsScreen
import com.compofelice.pupdoku.ui.ShopScreen
import com.compofelice.pupdoku.ui.StatsScreen
import com.compofelice.pupdoku.ui.ThemesScreen
import com.compofelice.pupdoku.ui.WinScreen

class MainActivity : ComponentActivity() {
    private lateinit var store: GameStore
    private lateinit var prefs: Prefs
    private lateinit var music: Music
    private var billing: PlayBilling? = null
    private var ads: AdManager? = null
    private lateinit var nav: Nav

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        store = GameStore(this)
        prefs = Prefs(this)
        music = Music(this)
        if (savedInstanceState == null) prefs.recordLaunch()
        store.applyLaunch()

        // Screenshot mode (debug builds only): adb shell am start -n ... --es demo game|home|win|shop|themes|picker
        val demo = if (BuildConfig.DEBUG) intent.getStringExtra("demo") else null
        if (demo == null) {
            billing = PlayBilling(this, store, prefs, lifecycleScope).also { it.start() }
            ads = AdManager(this, lifecycleScope)
        }
        nav = Nav(if (store.state.hasSeenOnboarding || demo != null) Screen.HOME else Screen.ONBOARDING)
        demo?.let(::applyDemo)
        handleDeepLink(intent)

        val sound = Sound(this)
        val haptics = Haptics(this)
        val reduceMotion = Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        val version = BuildConfig.VERSION_NAME

        setContent {
            val st = store.state
            sound.enabled = st.soundOn
            haptics.enabled = st.hapticsOn
            val deps = remember { AppDeps(this, store, billing, ads, sound, haptics, prefs, version, reduceMotion, demo) }
            LaunchedEffect(st.musicOn) { music.update(foreground = true, on = st.musicOn) }
            LaunchedEffect(st.hasSeenOnboarding) { if (st.hasSeenOnboarding) ads?.start(this@MainActivity) }
            BackHandler {
                if (nav.current == Screen.GAME) store.stashCurrentGame()
                if (!nav.pop()) finish()
            }
            CompositionLocalProvider(LocalApp provides deps, LocalNav provides nav, LocalAds provides ads) {
                when (nav.current) {
                    Screen.HOME -> HomeScreen()
                    Screen.GAME -> GameScreen()
                    Screen.WIN -> WinScreen()
                    Screen.PICKER -> PickerScreen()
                    Screen.SHOP -> ShopScreen()
                    Screen.THEMES -> ThemesScreen()
                    Screen.CHALLENGE -> ChallengeScreen()
                    Screen.STATS -> StatsScreen()
                    Screen.ACHIEVEMENTS -> AchievementsScreen()
                    Screen.SETTINGS -> SettingsScreen()
                    Screen.ONBOARDING -> OnboardingScreen(onDone = {
                        store.mutate { hasSeenOnboarding = true }
                        nav.home()
                    })
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleDeepLink(intent)
    }

    /** pupdoku://event/<challenge host> opens that challenge; pupdoku://shop opens the shop. */
    private fun handleDeepLink(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme != "pupdoku" || !store.state.hasSeenOnboarding) return
        if (nav.current == Screen.GAME) store.stashCurrentGame()
        when (uri.host) {
            "shop" -> { nav.home(); nav.push(Screen.SHOP) }
            "event" -> {
                val host = uri.pathSegments.firstOrNull()
                if (host == null || Challenges.all.any { it.deepLinkHost == host }) { nav.home(); nav.push(Screen.CHALLENGE) }
            }
        }
    }

    private fun applyDemo(demo: String) {
        store.mutate { hasSeenOnboarding = true }
        when (demo) {
            "game" -> { store.startDemoGame(Difficulty.HARD, 20261204UL); nav.push(Screen.GAME) }
            // Solved with hints: GameScreen records the win and moves on to the win screen.
            "win" -> {
                store.startDemoGame(Difficulty.EASY, 20261205UL)
                store.session?.let { s -> repeat(s.n) { s.useHint() } }
                nav.push(Screen.GAME)
            }
            "shop" -> nav.push(Screen.SHOP)
            "themes" -> nav.push(Screen.THEMES)
            "picker" -> nav.push(Screen.PICKER)
            "challenge" -> nav.push(Screen.CHALLENGE)
        }
    }

    override fun onResume() {
        super.onResume()
        billing?.refresh()
        music.update(foreground = true, on = store.state.musicOn)
    }

    override fun onStop() {
        super.onStop()
        store.stashCurrentGame()
        music.update(foreground = false, on = store.state.musicOn)
    }

    override fun onDestroy() {
        super.onDestroy()
        music.release()
    }
}
