package app.leftover.domain

/** The places around the app where a character turns up, who suits each one, and how they feel about it. */
enum class Scene(val buddy: Buddy, val mood: Mood) {
    // Money
    NO_ENTRIES(Buddy.KHATA, Mood.HAPPY),
    QUIET_CYCLE(Buddy.BHUTTA, Mood.ASLEEP),
    NO_MATCH(Buddy.PARCHI, Mood.WORRIED),
    NOTHING_SPENT(Buddy.AAM, Mood.ASLEEP),
    NO_REGRETS(Buddy.KULFI, Mood.CHEERING),
    TRIPS(Buddy.SAFAR, Mood.HAPPY),

    // Plan
    BILLS(Buddy.GHADI, Mood.CALM),
    SUBSCRIPTIONS(Buddy.TIKAT, Mood.CALM),
    EMIS(Buddy.SWIPE, Mood.CALM),
    GOALS(Buddy.PATANG, Mood.HAPPY),
    GOAL_JUST_SET(Buddy.BOOND, Mood.CALM),
    GOAL_REACHED(Buddy.PAUDHA, Mood.CHEERING),
    NOTHING_DUE(Buddy.CYLINDER, Mood.HAPPY),
    CATEGORIES(Buddy.JHOLA, Mood.HAPPY),

    // Can I afford this?
    AFFORD_YES(Buddy.DABBA, Mood.CHEERING),
    AFFORD_TIGHT(Buddy.NIMBU, Mood.CALM),
    AFFORD_NO(Buddy.MIRCHI, Mood.WORRIED),

    // People
    FRIENDS(Buddy.NOTE, Mood.HAPPY),
    NOTHING_SHARED(Buddy.SAMOSA, Mood.CALM),
    GROUP_BILLS(Buddy.CUTTING, Mood.HAPPY),
    GROUP_TOTALS(Buddy.PAV, Mood.CALM),
    SETTLED(Buddy.LADDU, Mood.CHEERING),

    // Bank texts, copies and the rest
    CAUGHT_UP(Buddy.LADDU, Mood.CHEERING),
    BANK_TEXTS(Buddy.RING, Mood.CALM),
    REMINDERS(Buddy.BIJLI, Mood.HAPPY),
    RULES(Buddy.DIYA, Mood.CALM),
    HISTORY(Buddy.KHATA, Mood.CALM),
    HISTORY_IN(Buddy.POTLI, Mood.CHEERING),
    BACKUP(Buddy.TIJORI, Mood.HAPPY),
    LOCKED(Buddy.TIJORI, Mood.ASLEEP),
    PERMISSIONS(Buddy.NARIYAL, Mood.CALM),
    DELETING(Buddy.BATUA, Mood.WORRIED),
    RECAP(Buddy.GULLAK, Mood.CHEERING),
    GONE(Buddy.AUTO, Mood.WORRIED),

    /** Asleep in the room left under a page with little on it. */
    PAGE_END(Buddy.DIYA, Mood.ASLEEP),
}
