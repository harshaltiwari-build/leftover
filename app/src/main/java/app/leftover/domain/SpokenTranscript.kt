package app.leftover.domain

/**
 * Everything said while the mic is open. Some phones start over after each pause, so "zomato 240 … uber 180 … chai 30" arrives
 * as three separate phrases and the final answer holds only the last one. This keeps the earlier phrases too.
 */
class SpokenTranscript {
    private val finished = mutableListOf<String>()
    private var current = ""

    val text: String get() = (finished + current).filter { it.isNotBlank() }.joinToString(", ")

    /** The words so far, as the phone hears them. They change while it makes up its mind, so only a new phrase closes the last one. */
    fun hear(words: String) {
        val now = words.trim()
        // An empty update is a pause, not a correction.
        if (now.isEmpty()) return
        if (finished.isNotEmpty() && holdsAll(now)) finished.clear()
        else if (current.isNotEmpty() && !sameSpeech(current, now)) finished += current
        current = now
    }

    /** Some phones do give everything back at the end. Then the pieces aren't needed. */
    private fun holdsAll(now: String): Boolean {
        val all = " " + plain(now).joinToString(" ") + " "
        return finished.all { " " + plain(it).joinToString(" ") + " " in all }
    }

    /** True when [now] is [before] heard better or further, not something new said after a pause. */
    private fun sameSpeech(before: String, now: String): Boolean {
        val a = plain(before); val b = plain(now)
        if (b.size > a.size && b.take(a.size).zip(a).count { (x, y) -> x == y } * 2 >= a.size) return true
        if (a.isEmpty() || b.isEmpty() || a.first() == b.first()) return true
        // A price said again belongs to a new phrase; a word said again means it's the same one.
        if (a.any { it in b && it.any(Char::isLetter) && it.length > 2 }) return true
        val x = a.joinToString(""); val y = b.joinToString("")
        return distance(x, y) * 2 <= maxOf(x.length, y.length)
    }

    private fun plain(text: String) = text.lowercase().split(Regex("[^\\p{L}\\p{M}\\p{N}]+")).filter { it.isNotEmpty() && it !in small }
    private val small = setOf("rs", "rupee", "rupees", "rupaye", "₹")

    private fun distance(a: String, b: String): Int {
        var row = IntArray(b.length + 1) { it }
        a.forEachIndexed { i, x ->
            val next = IntArray(b.length + 1); next[0] = i + 1
            b.forEachIndexed { j, y -> next[j + 1] = minOf(row[j + 1] + 1, next[j] + 1, row[j] + if (x == y) 0 else 1) }
            row = next
        }
        return row[b.length]
    }
}
