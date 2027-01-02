package app.leftover.domain

/** Giving something you made another name: tidied, never empty, and never the same as another of its kind. */
object Rename {
    sealed interface Result {
        data class Ok(val name: String) : Result
        data class Invalid(val message: String) : Result
    }

    fun check(typed: String, max: Int, others: List<String> = emptyList()): Result {
        val name = BillDrafts.tidy(typed).take(max).trim()
        if (name.isEmpty()) return Result.Invalid("Give it a name")
        others.firstOrNull { it.equals(name, ignoreCase = true) }?.let { return Result.Invalid("You already have one called $it") }
        return Result.Ok(name)
    }
}
