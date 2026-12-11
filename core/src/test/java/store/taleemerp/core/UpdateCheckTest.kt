package store.taleemerp.core

import org.junit.Assert.assertEquals
import org.junit.Test
import store.taleemerp.core.network.ApiClient
import store.taleemerp.core.update.Release
import store.taleemerp.core.update.UpdateCheck
import java.nio.file.Files

class UpdateCheckTest {
    @Test fun file_check_matches_sha256sum() {
        val f = Files.createTempFile("apk", ".apk").toFile()
        f.writeText("hello")
        assertEquals("2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824", UpdateCheck.sha256(f))
        f.delete()
    }

    @Test fun website_release_file_is_understood() {
        val r = ApiClient.json.decodeFromString(Release.serializer(), """{"app":"main","version_code":42,"version_name":"1.0.42","size":2048,"sha256":"ab","url":"https://taleemerp.store/downloads/taleemerp.apk","notes":"Faster chat","extra":1}""")
        assertEquals(42, r.versionCode)
        assertEquals("https://taleemerp.store/downloads/taleemerp.apk", r.url)
    }
}
