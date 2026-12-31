package app.leftover.domain

/** The four things every character can do. The first is its own: Cutting dunks a biscuit, Gullak catches a coin. */
enum class BuddyAct(val label: String) {
    OWN("Own move"), HELLO("Hello"), CHEER("Cheer"), DOZE("Sleepy");

    /** What a tap brings next, round and round. */
    val next: BuddyAct get() = entries[(ordinal + 1) % entries.size]

    companion object {
        /** What a mood looks like before anyone taps. */
        fun of(mood: Mood): BuddyAct = when (mood) {
            Mood.CHEERING -> CHEER
            Mood.ASLEEP -> DOZE
            else -> OWN
        }
    }
}
