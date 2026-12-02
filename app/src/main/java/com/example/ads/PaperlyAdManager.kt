package com.example.ads

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Handler
import android.os.Looper
import com.example.BuildConfig
import com.example.security.SafeLog
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdOptions
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

private const val TAG = "PaperlyAdManager"
private const val REWARDED_RETRY_DELAY_MS = 3_000L
private const val ON_DEMAND_RETRY_DELAY_MS = 2_000L
private const val MAX_PRELOAD_RETRIES = 4

object AdUnitIds {
    // Official Google Mobile Ads test IDs are used automatically in BuildConfig.DEBUG builds
    // so developer device testing never triggers invalid-traffic policy violations.
    private const val TEST_ADAPTIVE_BANNER = "ca-app-pub-3940256099942544/9214589741"
    private const val TEST_NATIVE_ADVANCED = "ca-app-pub-3940256099942544/2247696110"
    private const val TEST_REWARDED_VIDEO = "ca-app-pub-3940256099942544/5224354917"

    // Live production AdMob Ad Unit IDs for release builds
    private const val LIVE_ADAPTIVE_BANNER = "ca-app-pub-9081683266284660/3778743614"
    private const val LIVE_NATIVE_ADVANCED = "ca-app-pub-9081683266284660/8273230235"
    private const val LIVE_REWARDED_VIDEO = "ca-app-pub-9081683266284660/1775396805"

    val bannerAdUnitId: String
        get() = if (BuildConfig.DEBUG) TEST_ADAPTIVE_BANNER else LIVE_ADAPTIVE_BANNER

    val nativeAdUnitId: String
        get() = if (BuildConfig.DEBUG) TEST_NATIVE_ADVANCED else LIVE_NATIVE_ADVANCED

    val rewardedAdUnitId: String
        get() = if (BuildConfig.DEBUG) TEST_REWARDED_VIDEO else LIVE_REWARDED_VIDEO
}

class PaperlyAdManager(private val appContext: Context) {

    private val initScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val initStarted = AtomicBoolean(false)

    private val mainHandler = Handler(Looper.getMainLooper())
    private var preloadedRewardedAd: RewardedAd? = null
    private var isLoadingRewarded = false
    private var preloadRetryCount = 0
    private var pendingPreloadRetry: Runnable? = null

    private val _isSdkInitialized = MutableStateFlow(false)
    val isSdkInitialized: StateFlow<Boolean> = _isSdkInitialized.asStateFlow()

    private val _isRewardedReady = MutableStateFlow(false)
    val isRewardedReady: StateFlow<Boolean> = _isRewardedReady.asStateFlow()

    fun initialize(preloadRewarded: Boolean = true) {
        if (initStarted.compareAndSet(false, true)) {
            initScope.launch {
                runCatching {
                    if (BuildConfig.DEBUG) {
                        val testConfig = RequestConfiguration.Builder()
                            .setTestDeviceIds(listOf(AdRequest.DEVICE_ID_EMULATOR))
                            .build()
                        MobileAds.setRequestConfiguration(testConfig)
                    }
                    MobileAds.initialize(appContext) {
                        SafeLog.d(TAG, "Google Mobile Ads SDK initialized (debug=${BuildConfig.DEBUG})")
                        _isSdkInitialized.value = true
                        if (preloadRewarded) {
                            mainHandler.post { preloadRewardedAd(resetRetries = true) }
                        }
                    }
                }.onFailure { error ->
                    SafeLog.w(TAG, "Google Mobile Ads SDK initialization skipped/failed", error)
                    initStarted.set(false)
                }
            }
        } else if (preloadRewarded && _isSdkInitialized.value && preloadedRewardedAd == null) {
            preloadRewardedAd(resetRetries = true)
        }
    }

    fun preloadRewardedAd(
        resetRetries: Boolean = true,
        onLoaded: ((Boolean) -> Unit)? = null
    ) {
        if (!_isSdkInitialized.value) {
            initialize(preloadRewarded = true)
            return
        }
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { preloadRewardedAd(resetRetries, onLoaded) }
            return
        }
        if (resetRetries) {
            preloadRetryCount = 0
        }
        pendingPreloadRetry?.let { mainHandler.removeCallbacks(it) }
        pendingPreloadRetry = null

        if (preloadedRewardedAd != null) {
            _isRewardedReady.value = true
            onLoaded?.invoke(true)
            return
        }
        if (isLoadingRewarded) return
        isLoadingRewarded = true

        runCatching {
            val request = AdRequest.Builder().build()
            RewardedAd.load(
                appContext,
                AdUnitIds.rewardedAdUnitId,
                request,
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedAd) {
                        SafeLog.d(TAG, "RewardedAd preloaded")
                        preloadRetryCount = 0
                        preloadedRewardedAd = ad
                        isLoadingRewarded = false
                        _isRewardedReady.value = true
                        onLoaded?.invoke(true)
                    }

                    override fun onAdFailedToLoad(loadError: LoadAdError) {
                        SafeLog.w(TAG, "RewardedAd failed to load (code=${loadError.code}): ${loadError.message}")
                        preloadedRewardedAd = null
                        isLoadingRewarded = false
                        _isRewardedReady.value = false
                        onLoaded?.invoke(false)

                        if (preloadRetryCount < MAX_PRELOAD_RETRIES) {
                            preloadRetryCount++
                            val retryRunnable = Runnable {
                                preloadRewardedAd(resetRetries = false)
                            }
                            pendingPreloadRetry = retryRunnable
                            mainHandler.postDelayed(retryRunnable, REWARDED_RETRY_DELAY_MS)
                        }
                    }
                }
            )
        }.onFailure { error ->
            SafeLog.w(TAG, "RewardedAd.load failed cleanly", error)
            isLoadingRewarded = false
            _isRewardedReady.value = false
            onLoaded?.invoke(false)
        }
    }

    fun showRewardedAd(
        activity: Activity,
        onUserEarnedReward: () -> Unit,
        onDismissedWithoutReward: () -> Unit,
        onLoadFailed: (isNoFill: Boolean, message: String) -> Unit
    ) {
        val currentAd = preloadedRewardedAd
        if (currentAd != null) {
            presentRewardedAd(
                activity = activity,
                ad = currentAd,
                onUserEarnedReward = onUserEarnedReward,
                onDismissedWithoutReward = onDismissedWithoutReward,
                onShowFailed = { msg -> onLoadFailed(false, msg) }
            )
            return
        }

        loadAndShowOnDemand(
            activity = activity,
            retriesRemaining = 1,
            onUserEarnedReward = onUserEarnedReward,
            onDismissedWithoutReward = onDismissedWithoutReward,
            onLoadFailed = onLoadFailed
        )
    }

    private fun loadAndShowOnDemand(
        activity: Activity,
        retriesRemaining: Int,
        onUserEarnedReward: () -> Unit,
        onDismissedWithoutReward: () -> Unit,
        onLoadFailed: (isNoFill: Boolean, message: String) -> Unit
    ) {
        if (activity.isFinishing || activity.isDestroyed) {
            onLoadFailed(false, "Unable to present video ad right now.")
            return
        }
        runCatching {
            val request = AdRequest.Builder().build()
            RewardedAd.load(
                appContext,
                AdUnitIds.rewardedAdUnitId,
                request,
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedAd) {
                        preloadRetryCount = 0
                        preloadedRewardedAd = ad
                        _isRewardedReady.value = true
                        if (activity.isFinishing || activity.isDestroyed) {
                            onLoadFailed(false, "Unable to present video ad right now.")
                            return
                        }
                        presentRewardedAd(
                            activity = activity,
                            ad = ad,
                            onUserEarnedReward = onUserEarnedReward,
                            onDismissedWithoutReward = onDismissedWithoutReward,
                            onShowFailed = { msg -> onLoadFailed(false, msg) }
                        )
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        SafeLog.w(TAG, "On-demand RewardedAd failed (code=${error.code}, retriesLeft=$retriesRemaining): ${error.message}")
                        _isRewardedReady.value = false
                        if (retriesRemaining > 0 && !activity.isFinishing && !activity.isDestroyed) {
                            mainHandler.postDelayed({
                                loadAndShowOnDemand(
                                    activity = activity,
                                    retriesRemaining = retriesRemaining - 1,
                                    onUserEarnedReward = onUserEarnedReward,
                                    onDismissedWithoutReward = onDismissedWithoutReward,
                                    onLoadFailed = onLoadFailed
                                )
                            }, ON_DEMAND_RETRY_DELAY_MS)
                        } else {
                            // Schedule a background reload after 3s for subsequent attempts
                            val retryRunnable = Runnable {
                                preloadRewardedAd(resetRetries = false)
                            }
                            pendingPreloadRetry?.let { mainHandler.removeCallbacks(it) }
                            pendingPreloadRetry = retryRunnable
                            mainHandler.postDelayed(retryRunnable, REWARDED_RETRY_DELAY_MS)
                            onLoadFailed(true, "Ad sponsor busy right now — please try again in a moment.")
                        }
                    }
                }
            )
        }.onFailure { error ->
            SafeLog.w(TAG, "On-demand RewardedAd.load threw", error)
            _isRewardedReady.value = false
            onLoadFailed(true, "Ad sponsor busy right now — please try again in a moment.")
        }
    }

    private fun presentRewardedAd(
        activity: Activity,
        ad: RewardedAd,
        onUserEarnedReward: () -> Unit,
        onDismissedWithoutReward: () -> Unit,
        onShowFailed: (String) -> Unit
    ) {
        var rewardEarned = false
        preloadedRewardedAd = null
        _isRewardedReady.value = false

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                preloadRewardedAd(resetRetries = true)
                if (!rewardEarned) {
                    onDismissedWithoutReward()
                }
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                SafeLog.w(TAG, "RewardedAd failed to show: ${adError.message}")
                preloadRewardedAd(resetRetries = true)
                onShowFailed("Could not display video ad. Please try again.")
            }
        }

        runCatching {
            ad.show(activity) { _ ->
                rewardEarned = true
                onUserEarnedReward()
            }
        }.onFailure { error ->
            SafeLog.w(TAG, "RewardedAd.show failed cleanly", error)
            onShowFailed("Could not display video ad. Please try again.")
        }
    }

    fun loadNativeAd(
        onAdLoaded: (NativeAd) -> Unit,
        onAdFailed: (String) -> Unit
    ) {
        if (!_isSdkInitialized.value) {
            onAdFailed("Ads SDK still initializing")
            return
        }
        runCatching {
            val loader = AdLoader.Builder(appContext, AdUnitIds.nativeAdUnitId)
                .forNativeAd { nativeAd ->
                    onAdLoaded(nativeAd)
                }
                .withAdListener(object : AdListener() {
                    override fun onAdFailedToLoad(error: LoadAdError) {
                        SafeLog.w(TAG, "NativeAd failed to load: ${error.message}")
                        onAdFailed(error.message)
                    }
                })
                .withNativeAdOptions(
                    NativeAdOptions.Builder()
                        .setAdChoicesPlacement(NativeAdOptions.ADCHOICES_TOP_RIGHT)
                        .build()
                )
                .build()

            loader.loadAd(AdRequest.Builder().build())
        }.onFailure { error ->
            SafeLog.w(TAG, "NativeAd load threw", error)
            onAdFailed(error.message ?: "Native ad unavailable")
        }
    }
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
