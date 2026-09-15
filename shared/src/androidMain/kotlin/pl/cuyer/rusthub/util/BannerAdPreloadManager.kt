package pl.cuyer.rusthub.util

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.google.android.libraries.ads.mobile.sdk.banner.AdSize
import com.google.android.libraries.ads.mobile.sdk.banner.AdView
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAd
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdPreloader
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRequest
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.common.PreloadCallback
import com.google.android.libraries.ads.mobile.sdk.common.PreloadConfiguration
import com.google.android.libraries.ads.mobile.sdk.common.ResponseInfo
import io.github.aakira.napier.Napier
import java.util.Collections

private const val TAG = "ads_diag_banner_preload"

/**
 * The least time a creative that no AdView holds is kept for one to take it
 * back: long enough for a configuration change to recreate the Activity.
 */
private const val DETACHED_AD_MIN_KEEP_MS = 5_000L

/**
 * Thin wrapper over the GMA Next-Gen [BannerAdPreloader], plus the part of a
 * banner slot that has to outlive its composition.
 *
 * Each distinct [preloadId] maintains its own buffer of ready-to-show banner
 * ads for a given ad unit + [AdSize]. [pollAd] hands back the next cached ad
 * (and the SDK refills the buffer in the background), so banner slots can render
 * with zero load latency. Preloading is only kicked off once the GMA SDK has
 * finished initializing.
 *
 * A slot's creative and its rotation clock live here, keyed by slot rather than
 * by preload id: a rotation changes the adaptive size, and with it the preload
 * id, but it is the same slot. Held in composition, both were lost to every
 * Activity recreation and the next frame put a new creative up - a fresh
 * impression per rotation on device. Everything slot-related is main thread
 * only: composition, its effects, AndroidView's callbacks and [mainHandler].
 */
class BannerAdPreloadManager(
    private val adsSdkInitializer: AdsSdkInitializer,
) {
    private val startedPreloadIds = Collections.synchronizedSet(HashSet<String>())

    private val slots = HashMap<String, Slot>()
    private val mainHandler = Handler(Looper.getMainLooper())

    private class Slot {
        /** The creative the slot shows, also while no AdView holds it. */
        var current: BannerAd? = null

        /** The AdView [attachedAd] was last put into, until that view is released. */
        var attachedView: AdView? = null
        var attachedAd: BannerAd? = null

        /** Until when [current] stays up, in [SystemClock.elapsedRealtime] ms. */
        var displayUntilMs = 0L

        /** Destroys [current] unless an AdView takes it back in time. */
        var pendingDiscard: Runnable? = null
    }

    /**
     * Idempotently starts preloading for [preloadId]. Safe to call from
     * composition on every render — only the first call per id has any effect.
     */
    fun ensureStarted(preloadId: String, adUnitId: String, adSize: AdSize) {
        if (adUnitId.isBlank()) return
        if (!startedPreloadIds.add(preloadId)) return
        adsSdkInitializer.onReady {
            Napier.d(
                tag = TAG,
                message = "start preload: id=$preloadId, unit=$adUnitId, size=${adSize.width}x${adSize.height}",
            )
            val request = BannerAdRequest.Builder(adUnitId, adSize).build()
            // One ad in the buffer, not the SDK's default two. Whatever sits
            // in the buffer when the session ends was loaded and never shown,
            // and on a 31 s rotation a two-minute session showed four
            // creatives and wasted two; the SDK refills one slot well within
            // the 31 s the current creative stays up.
            BannerAdPreloader.start(
                preloadId,
                PreloadConfiguration(request, 1),
                object : PreloadCallback {
                    override fun onAdPreloaded(preloadId: String, responseInfo: ResponseInfo) {
                        Napier.d(tag = TAG, message = "onAdPreloaded: id=$preloadId")
                    }

                    override fun onAdsExhausted(preloadId: String) {
                        Napier.d(tag = TAG, message = "onAdsExhausted: id=$preloadId")
                    }

                    override fun onAdFailedToPreload(preloadId: String, adError: LoadAdError) {
                        Napier.w(
                            tag = TAG,
                            message = "onAdFailedToPreload: id=$preloadId, error=${adError.message}",
                        )
                    }
                },
            )
        }
    }

    /** Returns the next preloaded ad for [preloadId], or null if none is ready yet. */
    fun pollAd(preloadId: String): BannerAd? = BannerAdPreloader.pollAd(preloadId)

    /**
     * How long [slotId]'s creative still has to stay up before another may
     * replace it: 0 once its interval is over, or before the slot showed one.
     * Wall time since the swap, time in the background included.
     */
    fun remainingDisplayMs(slotId: String): Long {
        val until = slots[slotId]?.displayUntilMs ?: return 0L
        return (until - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
    }

    /**
     * The creative [slotId] already shows, for a composition that puts the slot
     * back up - the Activity a configuration change recreated, the tab shell
     * back from Settings - so that it returns instead of a new one. Null when
     * there is none, or when it is wider than [maxWidthDp] (a rotation to a
     * narrower slot); that one is destroyed rather than shown cut off.
     */
    fun currentAd(slotId: String, maxWidthDp: Int): BannerAd? {
        val slot = slots[slotId] ?: return null
        val ad = slot.current ?: return null
        if (ad.getAdSize().width <= maxWidthDp) return ad
        if (ad !== slot.attachedAd) {
            cancelDiscard(slot)
            slot.current = null
            ad.destroy()
        }
        return null
    }

    /** Makes [ad] the creative of [slotId], to stay up for at least [minDisplayMs]. */
    fun onAdShown(slotId: String, ad: BannerAd, minDisplayMs: Long) {
        val slot = slots.getOrPut(slotId) { Slot() }
        val displaced = slot.current
        slot.current = ad
        slot.displayUntilMs = SystemClock.elapsedRealtime() + minDisplayMs
        // An AdView destroys the creative it holds when it is released; one that
        // no AdView took has nothing else to destroy it.
        if (displaced != null && displaced !== ad && displaced !== slot.attachedAd) {
            displaced.destroy()
        }
        // Armed until the AndroidView that shows it attaches it.
        scheduleDiscard(slot)
    }

    /** Puts [ad] into [adView]; the AndroidView factory of [slotId] calls this. */
    fun attach(slotId: String, adView: AdView, ad: BannerAd, activity: Activity) {
        adView.registerBannerAd(ad, activity)
        val slot = slots.getOrPut(slotId) { Slot() }
        slot.attachedView = adView
        slot.attachedAd = ad
        if (ad === slot.current) cancelDiscard(slot)
    }

    /**
     * AndroidView's release hook for the [adView] holding [ad]. A creative that
     * was replaced goes with its view, as before. The slot's current one - the
     * view is leaving composition, not being swapped - is unregistered first,
     * because `AdView.destroy()` destroys the ad it holds, and is kept for
     * [currentAd] until its interval is over.
     */
    fun release(slotId: String, adView: AdView, ad: BannerAd) {
        val slot = slots[slotId]
        if (slot != null) {
            if (adView === slot.attachedView) {
                slot.attachedView = null
                slot.attachedAd = null
            }
            if (ad === slot.current) {
                adView.unregisterBannerAd()
                // Unless a newer AdView of the slot has taken it already.
                if (ad !== slot.attachedAd) scheduleDiscard(slot)
            }
        }
        adView.destroy()
    }

    private fun scheduleDiscard(slot: Slot) {
        cancelDiscard(slot)
        val ad = slot.current ?: return
        val discard = Runnable {
            slot.pendingDiscard = null
            if (slot.current === ad && slot.attachedAd !== ad) {
                slot.current = null
                ad.destroy()
            }
        }
        slot.pendingDiscard = discard
        val remainingMs = (slot.displayUntilMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
        mainHandler.postDelayed(discard, maxOf(remainingMs, DETACHED_AD_MIN_KEEP_MS))
    }

    private fun cancelDiscard(slot: Slot) {
        slot.pendingDiscard?.let(mainHandler::removeCallbacks)
        slot.pendingDiscard = null
    }
}
