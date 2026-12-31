package app.leftover.domain

import app.leftover.data.db.AccountType
import app.leftover.data.db.CategoryKind
import app.leftover.data.db.TransactionEntity
import app.leftover.data.db.TxType
import java.time.temporal.ChronoUnit

/** Who turns up on a page right now, what they're doing, and [why] in a few words. No [buddy] means the one you chose. */
data class Cue(val buddy: Buddy?, val mood: Mood, val why: String, val act: BuddyAct = BuddyAct.of(mood))

/**
 * Picks the characters from what's going on with your money. Each main page has a list of things that could bring somebody,
 * the most pressing first, and gets the first one that isn't on another page already. With nothing special going on, the page's own
 * one is there. It only reads what's on this phone.
 */
class Casting(private val cues: Map<Scene, Cue>) {
    /** Null when nothing decides it, and [scene]'s own one is right. */
    fun at(scene: Scene): Cue? = cues[scene]

    companion object {
        val Usual = Casting(emptyMap())
        val pages = listOf(Scene.TODAY, Scene.MONEY, Scene.PLAN, Scene.PEOPLE)

        /** How near a payment has to be before it brings somebody. */
        private const val SOON = 2L
        private const val JUST_NOW = 3L

        /** [mine] is the one you chose, who keeps Today company when nothing else does. */
        fun of(ledger: Ledger, hour: Int, mine: Buddy? = null): Casting {
            val night = hour >= 23 || hour < 5
            val taken = mutableSetOf<Buddy>()
            val cast = pages.associateWith { page ->
                val wanting = when (page) {
                    Scene.TODAY -> today(ledger, hour)
                    Scene.MONEY -> money(ledger)
                    Scene.PLAN -> plan(ledger)
                    else -> people(ledger)
                }
                // The last one is the page's own and always fits.
                val cue = wanting.firstOrNull { (it.buddy ?: mine) !in taken } ?: wanting.last()
                (cue.buddy ?: mine)?.let { taken += it }
                // Late at night whoever it is has nodded off, unless something is wrong.
                if (night && cue.mood != Mood.WORRIED) cue.copy(mood = Mood.ASLEEP, act = BuddyAct.DOZE, why = "It's late") else cue
            }
            return Casting(cast)
        }

        private fun today(l: Ledger, hour: Int): List<Cue> = buildList {
            val used = l.transactions.isNotEmpty()
            val latest = l.transactions.filter { it.occurredAt.toLocalDate() == l.today }.maxByOrNull { it.occurredAt }
            if (!used) add(Cue(null, Mood.HAPPY, "Saying hello", BuddyAct.HELLO))
            if (used && !l.needsBalance && l.leftToSpend.left < 0) add(Cue(Buddy.MIRCHI, Mood.WORRIED, "You're over until payday"))
            if (used && l.today == l.cycle.start && l.transactions.any { it.occurredAt.toLocalDate().isBefore(l.cycle.start) }) add(Cue(Buddy.LADDU, Mood.CHEERING, "It's payday"))
            reached(l)?.let { add(it) }
            addAll(due(l))
            latest?.let { add(forEntry(l, it)) }
            if (used && !l.needsBalance && l.runway.status == RunwayStatus.RUNS_OUT) add(Cue(Buddy.KULFI, Mood.CALM, "Money is a little tight until payday"))
            if (used && latest == null && hour >= 19) add(Cue(Buddy.DABBA, Mood.CHEERING, "Nothing spent today"))
            add(if (hour < 11) Cue(null, Mood.HAPPY, "Good morning", BuddyAct.HELLO) else Cue(null, Mood.HAPPY, "An ordinary day"))
        }

        private fun money(l: Ledger): List<Cue> = buildList {
            if (l.transactions.isEmpty()) add(Cue(Buddy.KHATA, Mood.HAPPY, "Waiting for your first entry", BuddyAct.HELLO))
            else l.categories.filter { it.kind == CategoryKind.EXPENSE }.map { it to l.spent(it.id) }.filter { it.second > 0 }.sortedByDescending { it.second }
                .forEachIndexed { i, (category, _) ->
                    // Only the first is where most went; the next ones step in when that character is already on Today.
                    forTopic(topicOf("", category.name))?.let { add(Cue(it, Mood.HAPPY, if (i == 0) "Most went to ${category.name} this month" else "You spent on ${category.name} this month")) }
                }
            add(Cue(Buddy.KHATA, Mood.HAPPY, "Keeping your entries"))
        }

        private fun plan(l: Ledger): List<Cue> = buildList {
            val over = l.categories.firstOrNull { val limit = it.budgetLimit ?: 0L; limit > 0 && it.kind == CategoryKind.EXPENSE && !it.hidden && l.spent(it.id) > limit }
            if (over != null) add(Cue(Buddy.MIRCHI, Mood.WORRIED, "${over.name} is over its limit"))
            addAll(due(l))
            reached(l)?.let { add(it) }
            val near = l.goals.filter { !it.archived && it.target > 0 }.map { it to l.goalSaved(it.id).toDouble() / it.target }.filter { it.second in 0.75..<1.0 }.maxByOrNull { it.second }
            if (near != null) add(Cue(Buddy.SEEDHI, Mood.HAPPY, "${near.first.name} is nearly there"))
            add(Cue(Buddy.NAKSHA, Mood.HAPPY, "Nothing pressing"))
        }

        private fun people(l: Ledger): List<Cue> = buildList {
            val book = l.shared
            val settled = book.settlements.maxByOrNull { it.occurredAt }?.occurredAt?.toLocalDate()
            when {
                book.people.isEmpty() -> add(Cue(Buddy.NOTE, Mood.HAPPY, "Waiting for your first friend", BuddyAct.HELLO))
                settled != null && ChronoUnit.DAYS.between(settled, l.today) in 0..JUST_NOW && book.owedToYou == 0L && book.youOwe == 0L -> add(Cue(Buddy.LADDU, Mood.CHEERING, "Everyone's square"))
                book.youOwe > book.owedToYou -> add(Cue(Buddy.CHITTHI, Mood.CALM, "You owe a little"))
            }
            val group = book.expenses.filter { it.groupId != null && ChronoUnit.DAYS.between(it.occurredAt.toLocalDate(), l.today) in 0..JUST_NOW }.maxByOrNull { it.occurredAt }
            if (group != null) add(Cue(Buddy.DHOL, Mood.HAPPY, "A group has been busy"))
            add(Cue(Buddy.NOTE, Mood.HAPPY, if (book.owedToYou > 0) "Remembering who owes you" else "Nothing to chase"))
        }

        /** A goal that got its last rupee in the last few days. */
        private fun reached(l: Ledger): Cue? = l.goals.filter { !it.archived && it.target > 0 && l.goalSaved(it.id) >= it.target }.firstOrNull { goal ->
            val last = l.transactions.filter { it.goalId == goal.id && it.type == TxType.GOAL_SAVE }.maxOfOrNull { it.occurredAt }?.toLocalDate()
            last != null && ChronoUnit.DAYS.between(last, l.today) in 0..JUST_NOW
        }?.let { Cue(Buddy.PAUDHA, Mood.CHEERING, "You reached ${it.name}") }

        /** Payments that are late or nearly due, the nearest first. */
        private fun due(l: Ledger): List<Cue> {
            fun near(days: Long) = when { days < 0 -> "is late"; days == 0L -> "is due today"; days == 1L -> "is due tomorrow"; else -> "is due in $days days" }
            fun cue(buddy: Buddy, name: String, days: Long) = Cue(buddy, if (days < 0) Mood.WORRIED else Mood.HAPPY, "$name ${near(days)}")
            val bills = l.bills.filter { !it.archived }.map { bill -> ChronoUnit.DAYS.between(l.today, l.billNextDue(bill)).let { it to cue(forBill(bill.name), bill.name, it) } }
            val cards = l.accounts.filter { it.type == AccountType.CARD && l.cardOwed(it) > 0 }.mapNotNull { card ->
                val day = l.cardCycle(card)?.let { if (it.billed > 0) it.billDue else return@mapNotNull null } ?: card.dueDay?.let { DueDates.nextUnpaid(it, null, l.today) } ?: return@mapNotNull null
                ChronoUnit.DAYS.between(l.today, day).let { it to cue(Buddy.SWIPE, card.name, it) }
            }
            return (bills + cards).filter { it.first <= SOON }.sortedBy { it.first }.map { it.second }
        }

        private fun forEntry(l: Ledger, tx: TransactionEntity): Cue {
            val name = tx.merchant.ifBlank { l.category(tx.categoryId)?.name ?: "" }
            return when (tx.type) {
                TxType.GOAL_SAVE -> Cue(Buddy.GULLAK, Mood.HAPPY, "You put some money aside")
                TxType.INCOME, TxType.REPAYMENT, TxType.REFUND -> Cue(Buddy.POTLI, Mood.CHEERING, "Money came in")
                TxType.TRANSFER, TxType.GOAL_WITHDRAW -> Cue(Buddy.BATUA, Mood.HAPPY, "Money moved between your accounts")
                TxType.SETTLE_OUT -> Cue(Buddy.CHITTHI, Mood.HAPPY, "You paid a friend back")
                TxType.EXPENSE -> Cue(forTopic(topicOf(tx.merchant, l.category(tx.categoryId)?.name.orEmpty())) ?: Buddy.PARCHI, Mood.HAPPY, if (name.isBlank()) "Your latest spend" else "Your latest was $name")
            }
        }

        /** What kind of thing a spend is, from its own name, or else from its category's. */
        internal fun topicOf(title: String, category: String): String? = CategoryGuess.topic(title) ?: CategoryGuess.topic(category)
            ?: closest(category)

        /** Each topic lists how categories for it are named, the closest first, so the one that names it soonest wins. */
        private fun closest(category: String): String? = CategoryGuess.names.mapNotNull { (topic, words) ->
            words.split(' ').indexOfFirst { CategoryWords.fits(category, it) }.takeIf { it >= 0 }?.let { topic to it }
        }.minByOrNull { it.second }?.first

        internal fun forTopic(topic: String?): Buddy? = when (topic) {
            "food" -> Buddy.PAV
            "coffee" -> Buddy.CUTTING
            "snacks" -> Buddy.SAMOSA
            "groceries", "quick", "shopping", "clothes" -> Buddy.JHOLA
            "dairy" -> Buddy.DABBA
            "produce" -> Buddy.AAM
            "ride", "fuel" -> Buddy.AUTO
            "trip" -> Buddy.SAFAR
            "movies", "streaming", "games" -> Buddy.TIKAT
            "party" -> Buddy.DHOL
            "gifts" -> Buddy.POTLI
            "health", "fitness" -> Buddy.NARIYAL
            "beauty" -> Buddy.RANG
            "learning" -> Buddy.KHATA
            "phone" -> Buddy.RING
            "power" -> Buddy.BIJLI
            "home" -> Buddy.TALA
            "help" -> Buddy.JHADU
            "bills", "loans", "insurance" -> Buddy.PANCHANG
            "investing" -> Buddy.PAUDHA
            "delivery" -> Buddy.CHITTHI
            else -> null
        }

        /** Gas, water and power are one kind of spend, but not one character. */
        internal fun forBill(name: String): Buddy = when {
            listOf("gas", "lpg", "cylinder", "indane").any { CategoryWords.fits(name, it) } -> Buddy.CYLINDER
            listOf("water", "tanker").any { CategoryWords.fits(name, it) } -> Buddy.NAL
            else -> forTopic(topicOf(name, name)) ?: Buddy.PANCHANG
        }

        /** Somebody for a category, by its name. */
        fun forCategory(name: String): Buddy? = forTopic(topicOf("", name))

        /** Somebody for a thing you're saving for. */
        fun forGoal(name: String): Buddy? = forTopic(topicOf(name, name))
    }
}
