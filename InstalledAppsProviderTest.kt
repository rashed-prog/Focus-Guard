package com.focusguard.app.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.focusguard.app.data.repository.PackageManagerAppsProvider
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Runs on a device/emulator. Instagram/YouTube are only asserted if they are installed there. */
@RunWith(AndroidJUnit4::class)
class InstalledAppsProviderTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val provider = PackageManagerAppsProvider(context)

    @Test
    fun listsLaunchableAppsWithoutOurselves() = runTest {
        val apps = provider.launchableApps()
        assertTrue("expected at least one launchable app", apps.isNotEmpty())
        assertFalse(apps.any { it.packageName == context.packageName })
        assertEquals(apps.map { it.packageName }.toSet().size, apps.size) // no duplicates
        assertTrue(apps.all { it.label.isNotBlank() })
    }

    @Test
    fun wellKnownAppsAreVisibleWhenInstalled() = runTest {
        val visible = provider.launchableApps().map { it.packageName }.toSet()
        listOf("com.instagram.android", "com.google.android.youtube").forEach { pkg ->
            val installed = runCatching { context.packageManager.getPackageInfo(pkg, 0) }.isSuccess
            // With the <queries> declaration an installed launchable app must be listed.
            if (installed) assertTrue("$pkg installed but not listed", pkg in visible)
        }
    }

    @Test
    fun labelOfUnknownPackageFallsBackToThePackageName() {
        assertEquals("com.not.installed", provider.labelOf("com.not.installed"))
    }
}
