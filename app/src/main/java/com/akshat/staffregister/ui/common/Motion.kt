package com.akshat.staffregister.ui.common

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * False when the phone is set to remove animations (Developer options or Accessibility). Compose's
 * own animations already jump to their end then; this is for timed steps written with delays, such
 * as the startup and the bill roll-out, which then show their last frame straight away.
 */
@Composable
fun rememberAnimationsOn(): Boolean {
    val context = LocalContext.current
    return remember {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        }.getOrDefault(1f) > 0f
    }
}
