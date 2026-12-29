package app.leftover.domain

/** One thing pointed out the first time you open a page. [spot] names what's lit up; without one the card stands alone. */
data class Tip(val title: String, val text: String, val mood: Mood = Mood.HAPPY, val spot: String? = null)

/** The pages that explain themselves once, right after setup, and again when you ask for it in Settings. */
enum class TipPage(val tips: List<Tip>) {
    TODAY(
        listOf(
            Tip("What's left until payday", "The big number is what you've spent. This one is what you can still spend, after bills and savings. Tap How? to see the sum.", Mood.HAPPY, "left"),
            Tip("Add a spend", "Amount, category, done. You can also share a payment screenshot to Leftover.", Mood.HAPPY, "add"),
            Tip("Or just say it", "“Chai 20 and auto 80” becomes two entries, each with its own category.", Mood.CHEERING, "voice"),
            Tip("One question, one page", "Money is where it went. Plan is what's coming. People is who owes whom.", Mood.CALM, "bar"),
            Tip("Everything else", "Your picture opens Settings: bank texts, backup, app lock and your character.", Mood.HAPPY, "profile"),
        ),
    ),
    MONEY(listOf(Tip("Where it went", "Every entry, day by day. Swipe one right to change its category, or left to delete it. Reports has the charts.", Mood.HAPPY))),
    PLAN(listOf(Tip("What's coming", "Bills, EMIs and goals are set aside before Leftover tells you what's left. Give a category a limit and it warns you early.", Mood.CALM))),
    PEOPLE(listOf(Tip("Who owes whom", "Split a bill and Leftover keeps count. Friends don't need the app: settle up with a UPI QR.", Mood.HAPPY))),
    REPORTS(listOf(Tip("Any dates you like", "Pick a cycle, a year or your own dates. Tap a category to see what's inside it.", Mood.HAPPY)));

    companion object {
        val all: Set<String> = entries.map { it.name }.toSet()
    }
}
