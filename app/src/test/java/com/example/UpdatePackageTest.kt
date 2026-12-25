package com.example

import com.example.data.newerVersion
import com.example.data.selectUpdate
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UpdatePackageTest {
    private fun release(host: String = "github.com", size: Long = 8000): JSONObject {
        val tag = "v1.1.10-build"
        val files = JSONArray()
        for (name in listOf("app-release.apk", "app-debug.apk")) {
            files.put(JSONObject().put("name", name).put("size", size)
                .put("browser_download_url", "https://$host/parvezkhan206mr-cell/Hisab_khata/releases/download/$tag/$name"))
        }
        return JSONObject().put("tag_name", tag).put("assets", files)
    }

    @Test fun onlyOffersStrictlyNewerVersions() {
        assertTrue(newerVersion("1.1.10", "1.1.9"))
        assertTrue(newerVersion("2.0.0", "1.10.12"))
        assertFalse(newerVersion("1.1.10", "1.2.0"))
        assertFalse(newerVersion("1.1.12-rc", "1.1.10"))
        assertFalse(newerVersion("9999999999999.1.0", "1.1.10"))
        assertNull(selectUpdate(release(), "1.1.10", true))
        assertNull(selectUpdate(release().put("prerelease", true), "1.1.2", true))
    }

    @Test fun respectsSigningChannelAndRepository() {
        assertTrue(selectUpdate(release(), "1.1.2", true)!!.url.endsWith("/app-debug.apk"))
        assertTrue(selectUpdate(release(), "1.1.2", false)!!.url.endsWith("/app-release.apk"))
        assertEquals("1.1.10", selectUpdate(release(), "1.1.2", false)!!.version)
        assertThrows(IllegalStateException::class.java) { selectUpdate(release("elsewhere.invalid"), "1.1.2", true) }
        assertThrows(IllegalStateException::class.java) { selectUpdate(release(size = Long.MAX_VALUE), "1.1.2", true) }
    }
}
