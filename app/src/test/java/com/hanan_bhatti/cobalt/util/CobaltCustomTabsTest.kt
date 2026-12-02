package com.hanan_bhatti.cobalt.util

import android.app.Application
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.util.DisplayMetrics
import androidx.browser.customtabs.CustomTabsIntent
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import com.hanan_bhatti.cobalt.ui.components.markdown.parseMarkdown

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CobaltCustomTabsTest {

    @Test
    fun testNormalizeUrlAddsHttpsScheme() {
        val raw = "github.com/hanan-bhatti/cobalt"
        val normalized = CobaltCustomTabsLauncher.normalizeUrl(raw)
        assertEquals("https://github.com/hanan-bhatti/cobalt", normalized)
    }

    @Test
    fun testNormalizeUrlPreservesExistingScheme() {
        val httpUrl = "http://example.com/page"
        val httpsUrl = "https://example.com/page"

        assertEquals(httpUrl, CobaltCustomTabsLauncher.normalizeUrl(httpUrl))
        assertEquals(httpsUrl, CobaltCustomTabsLauncher.normalizeUrl(httpsUrl))
    }

    @Test
    fun testNormalizeUrlTrimsWhitespace() {
        val raw = "   https://example.com/trim   "
        val normalized = CobaltCustomTabsLauncher.normalizeUrl(raw)
        assertEquals("https://example.com/trim", normalized)
    }

    @Test
    fun testActionReceiverCopyLinkCopiesToClipboard() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val receiver = CobaltCustomTabsActionReceiver()

        val testUrl = "https://example.com/test-article"
        val intent = Intent(CobaltCustomTabsActionReceiver.ACTION_COPY_LINK).apply {
            putExtra(CobaltCustomTabsActionReceiver.EXTRA_URL, testUrl)
        }

        receiver.onReceive(context, intent)

        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = clipboard.primaryClip
        assertNotNull(clip)
        assertEquals(1, clip!!.itemCount)
        assertEquals(testUrl, clip.getItemAt(0).text.toString())
    }

    @Test
    fun testLaunchHandlesFallbackGracefully() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        // In Robolectric environment without full CCT service, launch should safely invoke fallback without throwing unhandled exceptions
        CobaltCustomTabsLauncher.launch(
            context = context,
            url = "https://example.com",
            isDarkTheme = false
        )
        // Passes without crashing
        assertTrue(true)
    }

    @Test
    fun testParseMarkdownLinkAnnotationInvokesListener() {
        var clickedUrl = ""
        val annotated = com.hanan_bhatti.cobalt.ui.components.markdown.parseMarkdown(
            text = "Here is a [Google](https://google.com) link and https://cobalt.app",
            onLinkClick = { clickedUrl = it }
        )
        assertNotNull(annotated)
        val linkAnnotations = annotated.getLinkAnnotations(0, annotated.length)
        assertEquals(2, linkAnnotations.size)
        val firstLink = linkAnnotations[0].item as androidx.compose.ui.text.LinkAnnotation.Url
        assertEquals("https://google.com", firstLink.url)
        assertNotNull(firstLink.linkInteractionListener)
        firstLink.linkInteractionListener?.onClick(firstLink)
        assertEquals("https://google.com", clickedUrl)
    }

    @Test
    fun testResolveToolbarIconSizePxRoundsLikeDimensionPixelSizeAtFractionalDensity() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val metrics = context.resources.displayMetrics
        val originalDensity = metrics.density
        val originalDensityDpi = metrics.densityDpi
        try {
            metrics.density = 272f / DisplayMetrics.DENSITY_DEFAULT
            metrics.densityDpi = 272
            assertEquals(41, CobaltCustomTabsLauncher.resolveToolbarIconSizePx(context, 24))

            metrics.density = 420f / DisplayMetrics.DENSITY_DEFAULT
            metrics.densityDpi = 420
            assertEquals(63, CobaltCustomTabsLauncher.resolveToolbarIconSizePx(context, 24))
        } finally {
            metrics.density = originalDensity
            metrics.densityDpi = originalDensityDpi
        }
    }

    @Test
    fun testLaunchBuildsCleanToolbarWithExactSizedIconsAndShareOff() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val metrics = app.resources.displayMetrics
        val originalDensity = metrics.density
        val originalDensityDpi = metrics.densityDpi
        try {
            metrics.density = 272f / DisplayMetrics.DENSITY_DEFAULT
            metrics.densityDpi = 272

            CobaltCustomTabsLauncher.launch(
                context = app,
                url = "https://example.com",
                isDarkTheme = false
            )

            val launched = Shadows.shadowOf(app).nextStartedActivity
            assertNotNull(launched)
            assertFalse(launched!!.getBooleanExtra(CustomTabsIntent.EXTRA_DEFAULT_SHARE_MENU_ITEM, true))

            @Suppress("DEPRECATION")
            val closeIcon = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                launched.getParcelableExtra(CustomTabsIntent.EXTRA_CLOSE_BUTTON_ICON, Bitmap::class.java)
            } else {
                launched.getParcelableExtra(CustomTabsIntent.EXTRA_CLOSE_BUTTON_ICON)
            }
            assertNotNull(closeIcon)
            assertEquals(41, closeIcon!!.width)
            assertEquals(41, closeIcon.height)

            val actionBundle = launched.getBundleExtra(CustomTabsIntent.EXTRA_ACTION_BUTTON_BUNDLE)
            assertNotNull(actionBundle)
            @Suppress("DEPRECATION")
            val actionIcon = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                actionBundle!!.getParcelable(CustomTabsIntent.KEY_ICON, Bitmap::class.java)
            } else {
                actionBundle!!.getParcelable(CustomTabsIntent.KEY_ICON)
            }
            assertNotNull(actionIcon)
            assertEquals(41, actionIcon!!.width)
            assertEquals(41, actionIcon.height)
        } finally {
            metrics.density = originalDensity
            metrics.densityDpi = originalDensityDpi
        }
    }
}
