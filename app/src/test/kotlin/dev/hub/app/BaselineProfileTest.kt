package dev.hub.app

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * A baseline profile is only a hint: a line that does not resolve is dropped silently, so Hub's
 * start-up quietly loses its precompilation. One such stale line already shipped (`HubApp` still
 * listed the removed `HubViewModel` parameter, and `MainActivity.onResume` no longer exists).
 *
 * This test resolves every line of `src/main/baseline-prof.txt` against the classes this module
 * compiles, so the profile cannot drift away from the code again.
 */
class BaselineProfileTest {

    @Test
    fun `the profile covers the start-up path`() {
        val lines = profileLines()
        assertTrue("src/main/baseline-prof.txt has no entries", lines.isNotEmpty())
        assertTrue(
            "the profile should keep an entry for HubApp",
            lines.any { it.contains("dev/hub/app/ui/HubAppKt;->HubApp(") },
        )
    }

    @Test
    fun `every profile line names a class, method and parameter list that exist`() {
        profileLines().forEach { line ->
            val entry = parse(line)
            val type = try {
                Class.forName(entry.className.replace('/', '.'))
            } catch (_: ClassNotFoundException) {
                fail("baseline-prof.txt names a class that does not exist: $line")
                return@forEach
            }
            val parameters = try {
                parameterTypes(entry.descriptor)
            } catch (_: ClassNotFoundException) {
                fail("baseline-prof.txt names a parameter class that does not exist: $line")
                return@forEach
            }

            if (entry.methodName == "<init>") {
                if (type.declaredConstructors.none { it.parameterTypes.toList() == parameters }) {
                    fail("baseline-prof.txt names a constructor that does not exist: $line")
                }
                return@forEach
            }

            val found = type.declaredMethods.any { method ->
                method.name == entry.methodName && method.parameterTypes.toList() == parameters
            }
            if (!found) {
                fail("baseline-prof.txt names a method that does not exist: $line")
            }
        }
    }

    private class Entry(val className: String, val methodName: String, val descriptor: String)

    /** Parses `HSPLcom/example/Foo;->bar(Ljava/lang/String;)V`, ignoring the leading flags. */
    private fun parse(line: String): Entry {
        var rest = line
        while (rest.isNotEmpty() && rest[0] in "HSP") rest = rest.substring(1)
        if (!rest.startsWith("L")) throw AssertionError("not a baseline profile line: $line")
        rest = rest.substring(1)
        val classEnd = rest.indexOf(";->")
        if (classEnd <= 0) throw AssertionError("not a baseline profile line: $line")
        val className = rest.substring(0, classEnd)
        val afterClass = rest.substring(classEnd + 3)
        val open = afterClass.indexOf('(')
        if (open <= 0) throw AssertionError("a profile line needs a method descriptor: $line")
        val methodName = afterClass.substring(0, open)
        val close = afterClass.indexOf(')', open)
        if (close < 0) throw AssertionError("a profile line needs a method descriptor: $line")
        return Entry(className, methodName, afterClass.substring(open, close + 1))
    }

    /** The JVM types of the parameters in `(…)`, in order. */
    private fun parameterTypes(descriptor: String): List<Class<*>> {
        val inner = descriptor.removePrefix("(").removeSuffix(")")
        val types = mutableListOf<Class<*>>()
        var index = 0
        while (index < inner.length) {
            when (val token = inner[index]) {
                'L' -> {
                    val end = inner.indexOf(';', index)
                    require(end > index) { "unterminated type in $descriptor" }
                    types += Class.forName(inner.substring(index + 1, end).replace('/', '.'))
                    index = end + 1
                }
                'I' -> { types += Int::class.javaPrimitiveType!!; index++ }
                'J' -> { types += Long::class.javaPrimitiveType!!; index++ }
                'Z' -> { types += Boolean::class.javaPrimitiveType!!; index++ }
                'B' -> { types += Byte::class.javaPrimitiveType!!; index++ }
                'C' -> { types += Char::class.javaPrimitiveType!!; index++ }
                'S' -> { types += Short::class.javaPrimitiveType!!; index++ }
                'F' -> { types += Float::class.javaPrimitiveType!!; index++ }
                'D' -> { types += Double::class.javaPrimitiveType!!; index++ }
                else -> throw IllegalArgumentException("unsupported type '$token' in $descriptor")
            }
        }
        return types
    }

    private fun profileLines(): List<String> {
        // Unit tests run with the module directory as their working directory, but accept the
        // repository-relative path too so the test does not depend on that detail.
        val file = listOf(File("src/main/baseline-prof.txt"), File("app/src/main/baseline-prof.txt"))
            .firstOrNull { it.isFile }
            ?: throw AssertionError("could not find baseline-prof.txt from ${File(".").absolutePath}")
        return file.readLines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
    }
}
