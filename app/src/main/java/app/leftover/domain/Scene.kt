package app.leftover.domain

/** The places around the app where a character turns up, who suits each one, and how they feel about it. */
enum class Scene(val buddy: Buddy, val mood: Mood, /** Lives at the top of a page of its own, so no other page has the same one. */ val page: Boolean = false) {
    /** Home has nobody of its own: with nothing going on, it's the one you chose. */
    TODAY(Buddy.PENNY, Mood.HAPPY),

    // Beside a page's title
    MONEY(Buddy.KHATA, Mood.ASLEEP, true),
    PLAN(Buddy.NAKSHA, Mood.HAPPY, true),
    PEOPLE(Buddy.NOTE, Mood.HAPPY, true),
    REPORTS(Buddy.KHOJI, Mood.HAPPY, true),
    UNTIL_PAYDAY(Buddy.PANCHANG, Mood.HAPPY, true),
    WORKING(Buddy.HISAAB, Mood.HAPPY, true),
    ACCOUNTS(Buddy.BATUA, Mood.HAPPY, true),
    CARD(Buddy.SWIPE, Mood.CALM, true),
    CASH(Buddy.POTLI, Mood.HAPPY, true),
    RECURRING(Buddy.GHADI, Mood.HAPPY, true),
    PICK_BILL(Buddy.PARCHI, Mood.HAPPY, true),
    EMI(Buddy.NAL, Mood.HAPPY, true),
    ALL_GOALS(Buddy.PATANG, Mood.HAPPY, true),
    GOAL(Buddy.SEEDHI, Mood.HAPPY, true),
    NEW_GOAL(Buddy.PAUDHA, Mood.HAPPY, true),
    ALL_TRIPS(Buddy.SAFAR, Mood.HAPPY, true),
    TRIP(Buddy.TIKAT, Mood.HAPPY, true),
    LIMITS(Buddy.KULFI, Mood.CALM, true),
    PERSON(Buddy.CUTTING, Mood.HAPPY, true),
    GROUP(Buddy.DHOL, Mood.HAPPY, true),
    SPLITTING(Buddy.PAV, Mood.HAPPY, true),
    SETTLING(Buddy.LADDU, Mood.HAPPY, true),
    NEW_FRIEND(Buddy.SAMOSA, Mood.HAPPY, true),
    NEW_GROUP(Buddy.BHUTTA, Mood.HAPPY, true),
    TO_REVIEW(Buddy.BOOND, Mood.HAPPY, true),
    SETTINGS(Buddy.BIJLI, Mood.HAPPY, true),
    PROFILE(Buddy.PENNY, Mood.HAPPY, true),
    PAYDAY(Buddy.GULLAK, Mood.HAPPY, true),
    APP_LOCK(Buddy.TALA, Mood.HAPPY, true),
    COLOURS(Buddy.RANG, Mood.HAPPY, true),
    ABOUT(Buddy.DIYA, Mood.HAPPY, true),
    OTHER_APPS(Buddy.RING, Mood.HAPPY, true),
    AUTOPAY(Buddy.AUTO, Mood.HAPPY, true),
    UPDATES(Buddy.CYLINDER, Mood.HAPPY, true),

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
    EMIS(Buddy.NAL, Mood.CALM),
    GOALS(Buddy.PATANG, Mood.HAPPY),
    GOAL_JUST_SET(Buddy.BOOND, Mood.CALM),
    GOAL_REACHED(Buddy.PAUDHA, Mood.CHEERING),
    NOTHING_DUE(Buddy.CYLINDER, Mood.HAPPY),
    CATEGORIES(Buddy.JHOLA, Mood.HAPPY, true),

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

    // Copies and the rest
    CAUGHT_UP(Buddy.LADDU, Mood.CHEERING),
    REMINDERS(Buddy.GHANTI, Mood.HAPPY, true),
    RULES(Buddy.MIRCHI, Mood.CALM, true),
    HISTORY(Buddy.CHITTHI, Mood.HAPPY, true),
    HISTORY_IN(Buddy.POTLI, Mood.CHEERING),
    BACKUP(Buddy.TIJORI, Mood.HAPPY, true),
    SYNC(Buddy.DABBA, Mood.HAPPY, true),
    LOCKED(Buddy.TIJORI, Mood.ASLEEP),
    PERMISSIONS(Buddy.NARIYAL, Mood.CALM, true),
    DELETING(Buddy.JHADU, Mood.WORRIED, true),
    RECAP(Buddy.AAM, Mood.CHEERING, true),
    GONE(Buddy.AUTO, Mood.WORRIED);

    /** On a page still waiting for its first entry they wave you in; anywhere else they do what they feel. */
    val act: BuddyAct get() = when (this) {
        NO_ENTRIES, FRIENDS, NOTHING_SHARED, GROUP_BILLS, BILLS, SUBSCRIPTIONS, EMIS, GOALS, GOAL_JUST_SET, TRIPS -> BuddyAct.HELLO
        else -> BuddyAct.of(mood)
    }
}
