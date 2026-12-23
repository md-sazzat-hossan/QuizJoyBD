package com.example.ads

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.unity3d.ads.IUnityAdsInitializationListener
import com.unity3d.ads.IUnityAdsLoadListener
import com.unity3d.ads.IUnityAdsShowListener
import com.unity3d.ads.UnityAds
import com.unity3d.ads.UnityAdsShowOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicBoolean

object AdConfig {
    const val QUIZZES_BEFORE_AD = 5
    const val SKIP_DELAY_SECONDS = 5

    // Unity Ads Game ID & Interstitial Placement ID (Ad Unit ID)
    const val UNITY_GAME_ID = "800550994"
    const val UNITY_INTERSTITIAL_PLACEMENT = "Ads-1"
    const val TEST_MODE = false
}

data class AdSdkState(
    val isInitialized: Boolean = false,
    val isInitializing: Boolean = false,
    val isLoading: Boolean = false,
    val isAdReady: Boolean = false,
    val lastError: String? = null
)

/**
 * Manages real Unity Ads SDK initialization, preloading, and interstitial display.
 * Always keeps callbacks on the main thread and safely retries preloading after
 * show completion or failure.
 */
object UnityAdsManager {
    private const val TAG = "QuizJoyAds"
    private val mainHandler = Handler(Looper.getMainLooper())
    private val isInitStarted = AtomicBoolean(false)

    private val _state = MutableStateFlow(AdSdkState())
    val state: StateFlow<AdSdkState> = _state.asStateFlow()

    fun initialize(context: Context) {
        if (UnityAds.isInitialized) {
            _state.update { it.copy(isInitialized = true, isInitializing = false, lastError = null) }
            preloadInterstitial()
            return
        }
        if (!isInitStarted.compareAndSet(false, true)) return

        _state.update { it.copy(isInitializing = true, lastError = null) }
        Log.d(TAG, "Initializing Unity Ads (gameId=${AdConfig.UNITY_GAME_ID}, testMode=${AdConfig.TEST_MODE})")

        try {
            UnityAds.initialize(
                context.applicationContext,
                AdConfig.UNITY_GAME_ID,
                AdConfig.TEST_MODE,
                object : IUnityAdsInitializationListener {
                    override fun onInitializationComplete() {
                        mainHandler.post {
                            Log.d(TAG, "Unity Ads initialized successfully")
                            _state.update {
                                it.copy(isInitialized = true, isInitializing = false, lastError = null)
                            }
                            preloadInterstitial()
                        }
                    }

                    override fun onInitializationFailed(
                        error: UnityAds.UnityAdsInitializationError,
                        message: String
                    ) {
                        mainHandler.post {
                            isInitStarted.set(false)
                            val reason = "${error.name}: $message"
                            Log.e(TAG, "Unity Ads initialization failed: $reason")
                            _state.update {
                                it.copy(isInitialized = false, isInitializing = false, lastError = reason)
                            }
                        }
                    }
                }
            )
        } catch (e: Exception) {
            isInitStarted.set(false)
            val reason = e.localizedMessage ?: e.javaClass.simpleName
            Log.e(TAG, "Unity Ads initialize threw exception", e)
            _state.update { it.copy(isInitialized = false, isInitializing = false, lastError = reason) }
        }
    }

    fun preloadInterstitial() {
        val current = _state.value
        if (!UnityAds.isInitialized) return
        if (current.isLoading || current.isAdReady) return

        _state.update { it.copy(isLoading = true) }
        Log.d(TAG, "Loading Unity interstitial: ${AdConfig.UNITY_INTERSTITIAL_PLACEMENT}")

        UnityAds.load(
            AdConfig.UNITY_INTERSTITIAL_PLACEMENT,
            object : IUnityAdsLoadListener {
                override fun onUnityAdsAdLoaded(placementId: String) {
                    mainHandler.post {
                        Log.d(TAG, "Unity interstitial loaded: $placementId")
                        _state.update {
                            it.copy(isLoading = false, isAdReady = true, lastError = null)
                        }
                    }
                }

                override fun onUnityAdsFailedToLoad(
                    placementId: String,
                    error: UnityAds.UnityAdsLoadError,
                    message: String
                ) {
                    mainHandler.post {
                        val reason = "${error.name}: $message"
                        Log.w(TAG, "Unity interstitial failed to load ($placementId): $reason")
                        _state.update {
                            it.copy(isLoading = false, isAdReady = false, lastError = reason)
                        }
                    }
                }
            }
        )
    }

    /**
     * Shows a preloaded Unity interstitial ad if ready.
     * Returns true if the real Unity Ads full-screen ad was launched; returns false
     * (and triggers a retry preload) when no ad is currently available.
     */
    fun showInterstitialIfReady(
        activity: Activity,
        onAdFinished: () -> Unit
    ): Boolean {
        if (!UnityAds.isInitialized) {
            initialize(activity)
            return false
        }
        if (!_state.value.isAdReady) {
            preloadInterstitial()
            return false
        }

        val finished = AtomicBoolean(false)
        val finishOnce = {
            if (finished.compareAndSet(false, true)) {
                mainHandler.post {
                    _state.update { it.copy(isAdReady = false, isLoading = false) }
                    preloadInterstitial()
                    onAdFinished()
                }
            }
        }

        _state.update { it.copy(isAdReady = false) }
        return try {
            UnityAds.show(
                activity,
                AdConfig.UNITY_INTERSTITIAL_PLACEMENT,
                UnityAdsShowOptions(),
                object : IUnityAdsShowListener {
                    override fun onUnityAdsShowFailure(
                        placementId: String,
                        error: UnityAds.UnityAdsShowError,
                        message: String
                    ) {
                        val reason = "${error.name}: $message"
                        Log.e(TAG, "Unity interstitial show failed ($placementId): $reason")
                        mainHandler.post {
                            _state.update { it.copy(lastError = reason) }
                        }
                        finishOnce()
                    }

                    override fun onUnityAdsShowStart(placementId: String) {
                        Log.d(TAG, "Unity interstitial started: $placementId")
                    }

                    override fun onUnityAdsShowClick(placementId: String) {
                        Log.d(TAG, "Unity interstitial clicked: $placementId")
                    }

                    override fun onUnityAdsShowComplete(
                        placementId: String,
                        state: UnityAds.UnityAdsShowCompletionState
                    ) {
                        Log.d(TAG, "Unity interstitial completed ($placementId): $state")
                        finishOnce()
                    }
                }
            )
            true
        } catch (e: Exception) {
            val reason = e.localizedMessage ?: e.javaClass.simpleName
            Log.e(TAG, "UnityAds.show threw exception", e)
            _state.update { it.copy(lastError = reason) }
            preloadInterstitial()
            false
        }
    }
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
