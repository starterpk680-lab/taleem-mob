package store.taleemerp.app

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The app runs from Android 6. java.time came with Android 8: on an older phone the first use of it stops the app. */
class OldAndroidTest {
    @Test
    fun dates_come_from_formats_and_never_from_java_time() {
        val files = listOf("src/main/java", "../core/src/main/java", "../gateway/src/main/java").flatMap { File(it).walkTopDown().filter { f -> f.extension == "kt" } }
        assertTrue("${files.size} files", files.size > 60)
        val used = files.flatMap { f -> f.readLines().filter { l -> "java.time" in l && !l.trimStart().startsWith("*") && !l.trimStart().startsWith("//") && !l.trimStart().startsWith("/**") }.map { "${f.name}: ${it.trim()}" } }
        assertEquals(emptyList<String>(), used)
    }
}
