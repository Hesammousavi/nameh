package org.fossify.messages

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The first-run screen promises that Nameh cannot send messages anywhere. This keeps that promise true: adding
 * the INTERNET permission fails this test until the promise (and the onboarding text) is changed on purpose.
 */
class ManifestPermissionsTest {

    private val manifest = File("src/main/AndroidManifest.xml")

    @Test
    fun manifestIsFound() {
        assertTrue("run the tests from the app module: ${manifest.absolutePath}", manifest.exists())
    }

    @Test
    fun appHasNoInternetPermission() {
        assertFalse(manifest.readText().contains("android.permission.INTERNET"))
    }
}
