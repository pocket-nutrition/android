// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import android.animation.ObjectAnimator
import android.app.Activity
import android.os.Build
import android.view.View
import androidx.annotation.RequiresApi
import androidx.core.animation.doOnEnd
import java.time.Duration
import java.time.Instant

/** How long the splash takes to fade out once its icon animation is over. */
private const val SPLASH_FADE_MS = 200L

/**
 * Keeps Android 12's system splash on screen until its icon animation (`splash_icon_animated`, set in
 * `values-v31/themes.xml`) has played, then fades it out. Below API 31 there is no system splash.
 *
 * WHY THIS EXISTS
 * By default the system removes the splash as soon as the activity draws its first frame, which usually
 * comes before the one-second animation ends: the carrot would be cut off as it lands. Taking over the
 * exit delays nothing but the splash itself. `setContent` and every load run as before, underneath it,
 * and the hold is only what is left of the animation, never more.
 *
 * Call from `onCreate`: the listener only takes effect if it is set before the splash leaves.
 */
@RequiresApi(Build.VERSION_CODES.S)
fun Activity.holdSplashUntilIconAnimationEnds() {
    splashScreen.setOnExitAnimationListener { splash ->
        // The app is already drawn beneath the splash; without this, a tap during the hold reaches it.
        splash.isClickable = true
        // An ObjectAnimator on View.ALPHA rather than splash.animate(): the icon is drawn in its own
        // surface, which only SplashScreenView.setAlpha fades, and ViewPropertyAnimator never calls it.
        // The animator scales the delay with the fade, so "Remove animations" removes the splash at once.
        ObjectAnimator.ofFloat(splash, View.ALPHA, 0f).apply {
            startDelay = splashHoldMillis(splash.iconAnimationStart, splash.iconAnimationDuration, Instant.now())
            duration = SPLASH_FADE_MS
            doOnEnd { splash.remove() }
            start()
        }
    }
}

/**
 * What is left of the splash icon animation at [now], in milliseconds: zero once it has played or when
 * the system reports no animation, and never more than the whole animation, even if the wall clock
 * (which both instants come from) went back in between.
 */
internal fun splashHoldMillis(start: Instant?, duration: Duration?, now: Instant): Long {
    if (start == null || duration == null) return 0
    val total = duration.toMillis().coerceAtLeast(0)
    return (total - Duration.between(start, now).toMillis()).coerceIn(0, total)
}
