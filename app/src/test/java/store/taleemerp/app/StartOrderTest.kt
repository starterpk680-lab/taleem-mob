package store.taleemerp.app

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What a class starts while it is made (`init`) can run at once, when the phone has the saved account in
 * memory already. A value set up further down is still null then, and the app stops: parents could meet
 * this when they opened the app. So nothing is set up after an `init`.
 */
class StartOrderTest {
    @Test
    fun nothing_is_set_up_after_init() {
        val files = listOf("src/main/java", "../core/src/main/java", "../gateway/src/main/java").flatMap { File(it).walkTopDown().filter { f -> f.extension == "kt" } }
        assertTrue("${files.size} files", files.size > 60)
        assertTrue("the check sees a wrong order", after(listOf("class A {", "    init {", "    }", "    val b = 1", "}")).isNotEmpty())
        assertEquals(emptyList<String>(), files.flatMap { f -> after(f.readLines()).map { "${f.name}: $it" } })
    }

    private fun after(lines: List<String>): List<String> = lines.indices.filter { lines[it].startsWith("    init {") }.flatMap { i ->
        lines.drop(i + 1).takeWhile { !it.startsWith("}") }.filter { SET_UP.containsMatchIn(it) && "get()" !in it }.map { it.trim() }
    }

    private companion object {
        val SET_UP = Regex("""^ {4}((private|internal|override|lateinit|@Volatile) )*(val|var) \w+.*(=| by )""")
    }
}
