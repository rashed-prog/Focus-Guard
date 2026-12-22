package com.focusguard.app.domain.rules

import com.focusguard.app.domain.model.AppAccessMode

/**
 * Starter suggestions only. Nothing is applied until the user taps "apply suggestions".
 * YouTube is suggested as CONDITIONAL because it is dual-use (learning vs. distraction).
 */
object SuggestedApps {
    val modes: Map<String, AppAccessMode> = mapOf(
        "com.instagram.android" to AppAccessMode.RESTRICTED,
        "com.instagram.lite" to AppAccessMode.RESTRICTED,
        "com.zhiliaoapp.musically" to AppAccessMode.RESTRICTED, // TikTok (global)
        "com.ss.android.ugc.trill" to AppAccessMode.RESTRICTED, // TikTok (Asia)
        "com.reddit.frontpage" to AppAccessMode.RESTRICTED,
        "com.google.android.youtube" to AppAccessMode.CONDITIONAL,
    )
}
