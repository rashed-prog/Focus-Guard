package com.focusguard.app.domain

import com.focusguard.app.domain.model.Quote
import com.focusguard.app.domain.rules.QuotePicker
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuotePickerTest {

    private fun c(id: Long, text: String = "q$id", fav: Boolean = false) =
        QuotePicker.Candidate(Quote(id = id, roleModelId = 1, text = text, isFavorite = fav), "Author")

    @Test
    fun noQuotesMeansNothingToShow() {
        assertNull(QuotePicker().pick(emptyList(), null))
        assertNull(QuotePicker().pick(listOf(c(1, text = "   ")), null))
    }

    @Test
    fun singleQuoteIsReturnedEvenIfItWasJustShown() {
        assertEquals(1L, QuotePicker().pick(listOf(c(1)), lastShownQuoteId = 1)!!.quote.id)
    }

    @Test
    fun neverRepeatsTheLastQuoteWhenThereIsAChoice() {
        val candidates = (1L..5L).map { c(it) }
        repeat(200) { seed ->
            val picked = QuotePicker(Random(seed)).pick(candidates, lastShownQuoteId = 3)!!
            assertNotEquals(3L, picked.quote.id)
        }
    }

    @Test
    fun favoritesAreShownMoreOften() {
        val candidates = listOf(c(1, fav = true)) + (2L..10L).map { c(it) }
        val picker = QuotePicker(Random(42))
        val picks = (1..2000).map { picker.pick(candidates, null)!!.quote.id }
        val favoriteShare = picks.count { it == 1L } / picks.size.toDouble()
        assertTrue("share=$favoriteShare", favoriteShare > 0.6)
        assertTrue(picks.toSet().size > 1) // non-favorites still appear
    }
}
