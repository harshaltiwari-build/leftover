package app.leftover.domain

/** What was read from a payment someone shared, said the way a person would: "Filled in ₹349 at Swiggy. Check it before saving." */
object FilledIn {
    fun says(amount: Paise?, who: String, income: Boolean): String {
        val money = amount?.let { Money.format(it, showPaise = it % 100 != 0L) }
        val place = who.trim()
        val what = when {
            money != null && place.isNotEmpty() -> "$money ${if (income) "from" else "at"} $place"
            money != null -> money
            place.isNotEmpty() -> "$place. Type the amount"
            else -> "what we could"
        }
        return "Filled in $what${if (money == null && place.isNotEmpty()) ", then check it" else ". Check it"} before saving."
    }
}
