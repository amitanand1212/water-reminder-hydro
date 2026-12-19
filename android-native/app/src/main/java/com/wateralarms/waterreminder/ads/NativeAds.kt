package com.wateralarms.waterreminder.ads

import android.content.Context
import android.os.SystemClock
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.VideoOptions
import com.google.android.gms.ads.nativead.MediaView
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdOptions
import com.google.android.gms.ads.nativead.NativeAdView
import com.wateralarms.waterreminder.R
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * One native ad kept ready in the background, so the card appears instantly
 * when its screen opens instead of popping in late. Once an ad has been seen
 * (an impression was recorded) it is replaced when the screen closes, so every
 * visit shows a fresh ad.
 */
object NativeAds {
    private const val EXPIRY_MS = 60 * 60 * 1000L // Google: don't show native ads older than 1h

    private val _ad = MutableStateFlow<NativeAd?>(null)
    private var loadedAt = 0L
    private var loading = false
    private var impressed = false
    private val backoff = RetryBackoff()

    private fun fresh() = SystemClock.elapsedRealtime() - loadedAt < EXPIRY_MS

    fun preload(context: Context) {
        if (!Ads.ready.value || loading) return
        if (_ad.value != null && fresh()) return
        discard()
        loading = true
        val appContext = context.applicationContext
        AdLoader.Builder(appContext, Ads.nativeUnitId)
            .forNativeAd { ad ->
                loading = false
                backoff.reset()
                loadedAt = SystemClock.elapsedRealtime()
                impressed = false
                _ad.value = ad
            }
            .withAdListener(object : AdListener() {
                override fun onAdFailedToLoad(error: LoadAdError) {
                    loading = false
                    Log.w(TAG, "native failed: ${error.code} ${error.message}")
                    // Keep trying in the background so the next screen has an ad.
                    retryLater(this@NativeAds, backoff.nextDelayMs()) { preload(appContext) }
                }

                override fun onAdImpression() {
                    impressed = true
                }
            })
            .withNativeAdOptions(
                NativeAdOptions.Builder()
                    .setMediaAspectRatio(NativeAdOptions.NATIVE_MEDIA_ASPECT_RATIO_LANDSCAPE)
                    .setAdChoicesPlacement(NativeAdOptions.ADCHOICES_TOP_RIGHT)
                    .setVideoOptions(VideoOptions.Builder().setStartMuted(true).build())
                    .build(),
            )
            .build()
            .loadAd(Ads.request())
    }

    /** The card left the screen: swap a seen or stale ad for a new one. */
    internal fun onCardHidden(context: Context) {
        if (impressed || !fresh()) {
            discard()
            preload(context)
        }
    }

    private fun discard() {
        _ad.value?.destroy()
        _ad.value = null
        impressed = false
    }

    internal val ad get() = _ad

    /** Whether a card would show right now if placed on screen. */
    val hasAd: Boolean get() = _ad.value != null
}

/**
 * In-feed native ad card. Takes no space until an ad has loaded, and none at
 * all if there is no fill. [compact] drops the body text and shrinks the media
 * to AdMob's 120dp minimum, for screens with little room.
 */
@Composable
fun NativeAdCard(modifier: Modifier = Modifier, compact: Boolean = false) {
    val ready by Ads.ready.collectAsState()
    val ad by NativeAds.ad.collectAsState()
    val context = LocalContext.current

    DisposableEffect(ready) {
        if (ready) NativeAds.preload(context)
        onDispose { if (ready) NativeAds.onCardHidden(context) }
    }

    val current = ad ?: return
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            (LayoutInflater.from(ctx).inflate(R.layout.native_ad_card, null) as NativeAdView).apply {
                if (compact) {
                    val density = ctx.resources.displayMetrics.density
                    findViewById<MediaView>(R.id.ad_media).layoutParams.height = (120 * density).toInt()
                }
            }
        },
        update = { view -> view.bind(current, compact) },
    )
}

private fun NativeAdView.bind(ad: NativeAd, compact: Boolean) {
    val headline = findViewById<TextView>(R.id.ad_headline)
    val body = findViewById<TextView>(R.id.ad_body)
    val advertiser = findViewById<TextView>(R.id.ad_advertiser)
    val icon = findViewById<ImageView>(R.id.ad_icon)
    val media = findViewById<MediaView>(R.id.ad_media)
    val cta = findViewById<Button>(R.id.ad_cta)

    headlineView = headline
    bodyView = body
    advertiserView = advertiser
    iconView = icon
    mediaView = media
    callToActionView = cta

    headline.text = ad.headline
    body.showText(if (compact) null else ad.body)
    advertiser.showText(ad.advertiser)
    cta.showText(ad.callToAction)
    val drawable = ad.icon?.drawable
    icon.visibility = if (drawable != null) View.VISIBLE else View.GONE
    icon.setImageDrawable(drawable)
    media.mediaContent = ad.mediaContent

    setNativeAd(ad) // must come after every asset view is set
}

private fun TextView.showText(value: String?) {
    visibility = if (value.isNullOrBlank()) View.GONE else View.VISIBLE
    text = value
}
