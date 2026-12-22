package com.example.ads

/**
 * Unity Ads / AdMob Ready Interstitial Ad Adapter.
 *
 * Replace the stub inside [loadAndShowInterstitial] with the real Unity Ads SDK call
 * after adding `implementation("com.unity3d.ads:unity-ads:4.12.5")` in `app/build.gradle.kts`
 * (see README.md for step-by-step GitHub & Unity Dashboard setup).
 */
object AdConfig {
    const val QUIZZES_BEFORE_AD = 5
    const val SKIP_DELAY_SECONDS = 5

    // Replace with your live Unity Ads Game ID & Interstitial Placement ID
    const val UNITY_GAME_ID = "YOUR_UNITY_GAME_ID"
    const val UNITY_INTERSTITIAL_PLACEMENT = "Interstitial_Android"
    const val TEST_MODE = true
}

interface InterstitialAdController {
    fun shouldShowAd(answeredInCycle: Int): Boolean
    fun nextCycleCount(current: Int): Int
}

class QuizAdController : InterstitialAdController {
    override fun shouldShowAd(answeredInCycle: Int): Boolean =
        answeredInCycle >= AdConfig.QUIZZES_BEFORE_AD

    override fun nextCycleCount(current: Int): Int =
        if (current >= AdConfig.QUIZZES_BEFORE_AD) 0 else current
}
