package com.focusguard.app.domain.rules

import com.focusguard.app.domain.model.Quote
import kotlin.random.Random

/** Chooses which user-entered quote to show: favorites are preferred, immediate repeats are avoided. */
class QuotePicker(private val random: Random = Random.Default) {

    data class Candidate(val quote: Quote, val authorName: String)

    fun pick(candidates: List<Candidate>, lastShownQuoteId: Long?): Candidate? {
        val valid = candidates.filter { it.quote.text.isNotBlank() }
        if (valid.isEmpty()) return null

        val favorites = valid.filter { it.quote.isFavorite }
        val pool = if (favorites.isNotEmpty() && random.nextInt(100) < FAVORITE_WEIGHT_PERCENT) favorites else valid
        val withoutLast = if (pool.size > 1) pool.filter { it.quote.id != lastShownQuoteId } else pool
        return withoutLast[random.nextInt(withoutLast.size)]
    }

    companion object {
        const val FAVORITE_WEIGHT_PERCENT = 70
    }
}
