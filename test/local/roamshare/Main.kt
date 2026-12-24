package local.roamshare

import kotlin.system.exitProcess

private var passed = 0
private val failures = mutableListOf<String>()

fun check(what: String, ok: Boolean) {
    if (ok) passed++ else failures += what
}

/** An unexpected exception counts as a failure rather than hiding the rest of the report. */
private fun group(name: String, tests: () -> Unit) = try {
    tests()
} catch (e: Exception) {
    failures += "$name checks stopped: $e at ${e.stackTrace.firstOrNull { "Test" in it.toString() }}"
}

fun main() {
    group("parser", ::mapLinkTests)
    val unit = passed
    group("lookup", ::resolverTests)
    failures.forEach { println("FAILED: $it") }
    println("$unit parser checks and ${passed - unit} lookup checks passed, ${failures.size} failed")
    if (failures.isNotEmpty()) exitProcess(1)
}
