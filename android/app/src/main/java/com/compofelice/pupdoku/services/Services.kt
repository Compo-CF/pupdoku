package com.compofelice.pupdoku.services

import android.app.Activity
import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.compofelice.pupdoku.R
import com.google.android.play.core.review.ReviewManagerFactory

/**
 * Small key-value store for launch counts and the review/tip gates (the iOS UserDefaults keys).
 * Lives in pupdoku_prefs.xml, which Auto Backup also carries.
 */
class Prefs(context: Context) {
    private val p = context.getSharedPreferences("pupdoku_prefs", Context.MODE_PRIVATE)
    private fun now() = System.currentTimeMillis() / 1000.0

    fun recordLaunch() {
        if (p.getFloat(FIRST_LAUNCH, 0f) == 0f) p.edit().putFloat(FIRST_LAUNCH, now().toFloat()).apply()
        p.edit().putInt(LAUNCHES, p.getInt(LAUNCHES, 0) + 1).apply()
    }

    // region Review prompt (guideline 5.6.3 rules from iOS: milestones 6/18/40, 2nd+ launch, 2+ days, once per version, 90 days)

    var didPromptThisSession = false

    fun shouldRequestReview(totalWins: Int, version: String): Boolean = !didPromptThisSession && ReviewRule.eligible(
        totalWins = totalWins, launches = p.getInt(LAUNCHES, 0), firstLaunchAt = p.getFloat(FIRST_LAUNCH, 0f).toDouble(),
        lastVersion = p.getString(REVIEW_VERSION, null), lastDate = p.getFloat(REVIEW_DATE, 0f).toDouble(), version = version, now = now(),
    )

    fun recordReviewRequested(version: String) {
        p.edit().putString(REVIEW_VERSION, version).putFloat(REVIEW_DATE, now().toFloat()).apply()
        didPromptThisSession = true
    }

    // endregion

    // region Tip reminder: 14-day grace, then at most every 60 days, never after a tip or "don't ask"

    fun tipReminderEligible(): Boolean {
        if (p.getBoolean(TIP_NEVER, false) || p.getBoolean(TIPPED, false)) return false
        val first = p.getFloat(FIRST_LAUNCH, 0f).toDouble()
        if (first <= 0 || now() - first < 14 * 86400) return false
        val last = p.getFloat(TIP_LAST, 0f).toDouble()
        return last == 0.0 || now() - last >= 60 * 86400
    }
    fun recordTipPromptShown() = p.edit().putFloat(TIP_LAST, now().toFloat()).apply()
    fun stopTipReminders() = p.edit().putBoolean(TIP_NEVER, true).apply()
    fun markTipped() = p.edit().putBoolean(TIPPED, true).apply()

    // endregion

    private companion object {
        const val FIRST_LAUNCH = "review.firstLaunchAt"
        const val LAUNCHES = "review.launchCount"
        const val REVIEW_VERSION = "review.lastVersion"
        const val REVIEW_DATE = "review.lastDate"
        const val TIP_NEVER = "tip.neverAsk"
        const val TIP_LAST = "tip.lastPromptAt"
        const val TIPPED = "iap.hasEverTipped"
    }
}

/** The pure iOS ReviewManager.eligible rule, unit-tested. */
object ReviewRule {
    val milestones = setOf(6, 18, 40)
    fun eligible(totalWins: Int, launches: Int, firstLaunchAt: Double, lastVersion: String?, lastDate: Double, version: String, now: Double): Boolean {
        if (totalWins !in milestones) return false
        if (launches < 2 || firstLaunchAt <= 0 || now - firstLaunchAt < 2 * 86400) return false
        if (lastVersion == version) return false
        if (lastDate > 0 && now - lastDate < 90 * 86400) return false
        return true
    }
}

/** Google Play in-app review sheet (Play decides whether it actually shows). */
object InAppReview {
    fun request(activity: Activity) {
        val manager = ReviewManagerFactory.create(activity)
        manager.requestReviewFlow().addOnCompleteListener { task ->
            if (task.isSuccessful) manager.launchReviewFlow(activity, task.result)
        }
    }
}

/** Sound effects (the iOS WAVs) via SoundPool. */
class Sound(context: Context) {
    private val pool = SoundPool.Builder().setMaxStreams(4)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
        .build()
    private val ids = mapOf(
        "place" to R.raw.sfx_place, "note" to R.raw.sfx_note, "hint" to R.raw.sfx_hint, "win" to R.raw.sfx_win,
        "unlock" to R.raw.sfx_unlock, "mistake" to R.raw.sfx_mistake, "select" to R.raw.sfx_select, "erase" to R.raw.sfx_erase,
    ).mapValues { pool.load(context, it.value, 1) }
    var enabled = true

    fun play(name: String, volume: Float = 0.8f) {
        if (!enabled) return
        ids[name]?.let { pool.play(it, volume, volume, 1, 0, 1f) }
    }
}

/** Looping background music, paused while the app is in the background. */
class Music(private val context: Context) {
    private var player: MediaPlayer? = null

    fun update(foreground: Boolean, on: Boolean) {
        if (foreground && on) {
            val p = player ?: MediaPlayer.create(context, R.raw.music_loop)?.apply { isLooping = true; setVolume(0.35f, 0.35f) }.also { player = it }
            if (p != null && !p.isPlaying) p.start()
        } else {
            player?.takeIf { it.isPlaying }?.pause()
        }
    }

    fun release() { player?.release(); player = null }
}

/** Light taps for selection, a stronger buzz for wins and unlocks. */
class Haptics(context: Context) {
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION") context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
    var enabled = true

    private fun buzz(ms: Long, amp: Int) {
        if (!enabled) return
        runCatching { vibrator?.vibrate(VibrationEffect.createOneShot(ms, amp)) }
    }

    fun select() = buzz(12, 60)
    fun assist() = buzz(18, 90)
    fun win() = buzz(60, 200)
    fun unlock() = buzz(40, 160)
}
