package vn.qltc.sokysu

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateTest {
    @Test fun comparesSemanticVersionsNumerically() {
        assertEquals("1.7.10", AppUpdateParser.normalizeVersion(" v1.7.10 "))
        assertTrue(AppUpdateParser.isNewerVersion("v1.7.7", "1.7.6"))
        assertTrue(AppUpdateParser.isNewerVersion("v1.7.10", "1.7.6"))
        assertTrue(AppUpdateParser.isNewerVersion("1.8.0", "1.7.99"))
        assertTrue(AppUpdateParser.isNewerVersion("2.0.0", "1.99.99"))
        assertFalse(AppUpdateParser.isNewerVersion("v1.7.6", "1.7.6"))
        assertFalse(AppUpdateParser.isNewerVersion("v1.7.5", "1.7.6"))
        assertFalse(AppUpdateParser.isNewerVersion("nightly", "1.7.6"))
    }

    @Test fun parsesSha256Output() {
        val hash = "a".repeat(64)
        assertEquals(hash, AppUpdateParser.parseSha256("${hash.uppercase()}  so-ky-su.apk\n"))
        assertNull(AppUpdateParser.parseSha256("not-a-hash"))
    }

    @Test fun parsesOfficialReleaseJsonAndSkipsDraftOrPrerelease() {
        val sample = """
            {
              "tag_name": "v1.7.7",
              "draft": false,
              "prerelease": false,
              "html_url": "https://github.com/Frost1412/finance__sync/releases/tag/v1.7.7",
              "body": "- Auto update popup",
              "assets": [
                {"name": "so-ky-su.apk", "size": 4123456, "browser_download_url": "https://github.com/Frost1412/finance__sync/releases/download/v1.7.7/so-ky-su.apk"},
                {"name": "so-ky-su.apk.sha256", "size": 79, "browser_download_url": "https://github.com/Frost1412/finance__sync/releases/download/v1.7.7/so-ky-su.apk.sha256"}
              ]
            }
        """.trimIndent()
        val info = AppUpdateParser.parseReleaseJson(sample)
        assertNotNull(info)
        assertEquals("1.7.7", info!!.version)
        assertEquals(4123456L, info.sizeBytes)
        assertEquals("- Auto update popup", info.notes)
        assertNotNull(info.shaUrl)

        assertNull(AppUpdateParser.parseReleaseJson(sample.replace("\"prerelease\": false", "\"prerelease\": true")))
        assertNull(AppUpdateParser.parseReleaseJson(sample.replace("\"draft\": false", "\"draft\": true")))
        assertNull(AppUpdateParser.parseReleaseJson(sample.replace("so-ky-su.apk", "other.bin")))
    }
}
