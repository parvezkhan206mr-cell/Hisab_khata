package com.example

import com.example.data.latestUpdate
import com.example.data.newerVersion
import com.example.data.selectUpdate
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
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

    private class Reply(url: URL, val code: Int, val body: String = "", val location: String? = null) :
        HttpURLConnection(url) {
        override fun connect() = Unit
        override fun disconnect() = Unit
        override fun usingProxy() = false
        override fun getResponseCode() = code
        override fun getInputStream() = body.byteInputStream()
        override fun getHeaderField(name: String) = if (name == "Location") location else null
    }

    @Test fun rateLimitUsesOnlyTheOfficialVersionedApkForThisChannel() {
        val root = "https://github.com/parvezkhan206mr-cell/Hisab_khata/releases"
        val direct = "$root/download/v1.2.7-build/app-debug.apk"
        fun lookup(location: String, installed: String = "1.2.6") = latestUpdate(installed, true) { url ->
            if (url.host == "api.github.com") Reply(url, 403)
            else {
                assertEquals("$root/latest/download/app-debug.apk", url.toString())
                Reply(url, 302, location = location)
            }
        }
        assertEquals(direct, lookup(direct)?.url)
        assertEquals("1.2.7", lookup(direct)?.version)
        assertNull(lookup(direct, "1.2.7"))
        listOf(
            direct.replace("github.com", "elsewhere.invalid"),
            direct.replace("app-debug", "app-release"),
            direct.replace("Hisab_khata", "another-repo"),
            direct + "?redirect=1",
            direct.replace("1.2.7", "1.2.7-rc")
        ).forEach { bad -> assertThrows(IllegalArgumentException::class.java) { lookup(bad) } }
    }

    @Test fun failedLookupsAreNotReportedAsUpToDate() {
        assertThrows(IOException::class.java) { latestUpdate("1.2.6", true) { Reply(it, 404) } }
        assertThrows(IOException::class.java) { latestUpdate("1.2.6", true) { throw IOException("offline") } }
        val payload = release().toString()
        assertEquals("1.1.10", latestUpdate("1.1.9", true) { Reply(it, 200, payload) }?.version)
        assertNull(latestUpdate("1.1.10", true) { Reply(it, 200, payload) })
    }

    // Run against public metadata on the project's CI, without a token or APK download.
    @Test fun publishedUpdateIsDiscoverableFrom126EvenWithTheApiOffline() {
        assumeTrue(System.getenv("GITHUB_REPOSITORY") == "parvezkhan206mr-cell/Hisab_khata")
        val normal = requireNotNull(latestUpdate("1.2.6", true))
        val backup = requireNotNull(latestUpdate("1.2.6", true) { url ->
            if (url.host == "api.github.com") throw IOException("Simulated API outage")
            url.openConnection() as HttpURLConnection
        })
        for (result in listOf(normal, backup)) {
            assertTrue(newerVersion(result.version, "1.2.6"))
            assertTrue(result.url.endsWith("/v${result.version}-build/app-debug.apk"))
        }
    }
}
