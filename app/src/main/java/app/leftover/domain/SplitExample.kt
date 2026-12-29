package app.leftover.domain

/** The dinner on the People page that shows what a split does before you have one of your own. */
object SplitExample {
    val TOTAL: Paise = rupees(1_200)
    const val FEWEST = 2
    const val MOST = 12

    /** Each person's share, to the paisa. */
    fun each(people: Int): Paise = TOTAL / people.coerceIn(FEWEST, MOST)
}
