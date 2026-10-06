package pl.cuyer.rusthub.util

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import com.google.android.libraries.ads.mobile.sdk.banner.AdSize
import com.google.android.libraries.ads.mobile.sdk.banner.AdView
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAd
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRefreshCallback
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

private const val TAG = "ads_diag_banner"

/**
 * How long a creative that no composition hosts is kept for its slot to take
 * back: a trip to Settings and back. The shortest refresh interval the AdMob UI
 * allows, so no way back to the screen buys a new creative sooner than a
 * refresh could have.
 */
private const val DETACHED_AD_KEEP_MS = 30_000L

/**
 * Loads the creative of each banner slot and keeps it for as long as the slot
 * shows it.
 *
 * A slot asks for its creative once, into an [AdView] that it then shows. From
 * then on the SDK refreshes that view in place, at the rate set on the ad unit
 * in the AdMob UI and only while it is on screen, so nothing here rotates
 * creatives or holds spare ones. The preload buffer this replaced kept a ready
 * creative for a rotation the app ran itself; whatever sat in it when a session
 * ended was filled and never shown.
 *
 * The view lives here, keyed by slot, rather than in composition: the tab shell
 * coming back from Settings puts the same view back up instead of requesting a
 * new one. A view belongs to the Activity it was made for, so a recreated
 * Activity asks again. Everything slot-related is main thread only:
 * composition, its effects, AndroidView's callbacks and [mainHandler].
 */
class BannerAdSlotManager(
    private val adsSdkInitializer: AdsSdkInitializer,
) {
    private val slots = HashMap<String, Slot>()
    private val mainHandler = Handler(Looper.getMainLooper())

    private class Slot {
        /** The view the slot's creative loaded into, and refreshes in. */
        var view: AdView? = null

        /** The size [view] was requested at; the served creative can be smaller. */
        var requestedSize: AdSize? = null

        /** The view a composition hosts right now, until that composition lets go. */
        var hostedView: AdView? = null

        /** Destroys [view] unless a composition takes it back in time. */
        var pendingDiscard: Runnable? = null

        fun isFor(adSize: AdSize, activity: Activity): Boolean {
            val requested = requestedSize ?: return false
            return view?.context === activity &&
                requested.width == adSize.width &&
                requested.height == adSize.height
        }
    }

    /** Whether [slotId] holds a view for [activity] that was requested at [adSize]. */
    fun holds(slotId: String, adSize: AdSize, activity: Activity): Boolean =
        slots[slotId]?.isFor(adSize, activity) == true

    /**
     * The view [slotId] already holds, for a composition that puts the slot back
     * up - the tab shell back from Settings, or a fill that landed while the app
     * was in the background. Null when there is none, when it was made for
     * another Activity, or when it was requested at another size and its
     * creative is wider than [adSize] (a rotation to a narrower slot); those are
     * destroyed rather than shown in the wrong window or cut off.
     */
    fun currentView(slotId: String, adSize: AdSize, activity: Activity): AdView? {
        val slot = slots[slotId] ?: return null
        val view = slot.view ?: return null
        if (view.context !== activity) {
            discard(slot)
            return null
        }
        val servedWidth = view.getBannerAd()?.getAdSize()?.width
        if (slot.isFor(adSize, activity) || (servedWidth != null && servedWidth <= adSize.width)) {
            return view
        }
        if (view !== slot.hostedView) discard(slot)
        return null
    }

    /**
     * Requests a creative of [adSize] for [slotId] into a new view for
     * [activity] and makes that view the slot's; null when nothing filled. Once
     * the SDK is up the request runs to its end even if the caller is cancelled
     * meanwhile: a fill that lands after the app went to the background is kept
     * for the slot (see [currentView]) rather than dropped undestroyed.
     */
    suspend fun load(
        slotId: String,
        adUnitId: String,
        adSize: AdSize,
        activity: Activity,
    ): AdView? {
        adsSdkInitializer.awaitReady()
        return withContext(NonCancellable) {
            Napier.d(
                tag = TAG,
                message = "load: slot=$slotId, unit=$adUnitId, " +
                    "size=${adSize.width}x${adSize.height}",
            )
            val view = AdView(activity)
            // The SDK can answer this callback more than once: until a
            // creative fills, the outcome of the view's later attempts comes
            // here too, so onAdFailedToLoad can follow a failure that already
            // settled the request. Only the first answer counts.
            val result = CompletableDeferred<BannerAd?>()
            view.loadAd(
                BannerAdRequest.Builder(adUnitId, adSize).build(),
                object : AdLoadCallback<BannerAd> {
                    @OptIn(ExperimentalCoroutinesApi::class)
                    override fun onAdLoaded(ad: BannerAd) {
                        // A fill after a failure lands in a view that was
                        // given up, which nothing will ever show.
                        if (!result.complete(ad) && result.getCompleted() == null) {
                            mainHandler.post(view::destroy)
                        }
                    }

                    override fun onAdFailedToLoad(adError: LoadAdError) {
                        Napier.w(
                            tag = TAG,
                            message = "onAdFailedToLoad: slot=$slotId, " +
                                "error=${adError.message}",
                        )
                        result.complete(null)
                    }
                },
            )
            val ad = result.await()
            if (ad == null) {
                view.destroy()
                return@withContext null
            }
            // Set before the view joins the hierarchy, as the SDK asks.
            ad.bannerAdRefreshCallback = RefreshLog(slotId)
            setCurrent(slotId, view, adSize)
            view
        }
    }

    /**
     * Hands [view] to the AndroidView of [slotId] that is about to show it,
     * taken out of the one that showed it before.
     */
    fun host(slotId: String, view: AdView): AdView {
        (view.parent as? ViewGroup)?.removeView(view)
        val slot = slots.getOrPut(slotId) { Slot() }
        slot.hostedView = view
        if (view === slot.view) cancelDiscard(slot)
        return view
    }

    /**
     * AndroidView's release hook for [view]. A view that was replaced goes, its
     * creative with it. The slot's current one - the composition is leaving,
     * not swapping - is kept for [currentView] for [DETACHED_AD_KEEP_MS].
     */
    fun release(slotId: String, view: AdView) {
        val slot = slots[slotId]
        if (slot != null && view === slot.hostedView) slot.hostedView = null
        if (slot != null && view === slot.view) {
            // Unless a newer composition of the slot has taken it already.
            if (view !== slot.hostedView) scheduleDiscard(slot)
        } else {
            view.destroy()
        }
    }

    /** Makes [view], requested at [adSize], the view of [slotId]. */
    private fun setCurrent(slotId: String, view: AdView, adSize: AdSize) {
        val slot = slots.getOrPut(slotId) { Slot() }
        val displaced = slot.view
        slot.view = view
        slot.requestedSize = adSize
        // A hosted view is destroyed when its composition lets go of it; one
        // that no composition hosts has nothing else to destroy it.
        if (displaced != null && displaced !== view && displaced !== slot.hostedView) {
            displaced.destroy()
        }
        // Armed until a composition hosts it.
        scheduleDiscard(slot)
    }

    private fun scheduleDiscard(slot: Slot) {
        cancelDiscard(slot)
        val view = slot.view ?: return
        val discard = Runnable {
            slot.pendingDiscard = null
            if (slot.view === view && slot.hostedView !== view) discard(slot)
        }
        slot.pendingDiscard = discard
        mainHandler.postDelayed(discard, DETACHED_AD_KEEP_MS)
    }

    private fun discard(slot: Slot) {
        cancelDiscard(slot)
        val view = slot.view ?: return
        slot.view = null
        slot.requestedSize = null
        view.destroy()
    }

    private fun cancelDiscard(slot: Slot) {
        slot.pendingDiscard?.let(mainHandler::removeCallbacks)
        slot.pendingDiscard = null
    }

    /**
     * Debug trail of the SDK's own refreshes. A failed one leaves the current
     * creative up and the next comes on schedule, so Google's banner guide says
     * not to request again; the slot has nothing to do on either.
     */
    private class RefreshLog(private val slotId: String) : BannerAdRefreshCallback {
        override fun onAdRefreshed() {
            Napier.d(tag = TAG, message = "onAdRefreshed: slot=$slotId")
        }

        override fun onAdFailedToRefresh(adError: LoadAdError) {
            Napier.w(
                tag = TAG,
                message = "onAdFailedToRefresh: slot=$slotId, error=${adError.message}",
            )
        }
    }
}
