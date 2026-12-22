package com.focusguard.app.feature.onboarding

import com.focusguard.app.domain.model.ProfileItemKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingValidatorTest {

    @Test
    fun persianAndArabicDigitsAreNormalized() {
        assertEquals("25", OnboardingValidator.normalizeDigits("\u06F2\u06F5"))
        assertEquals("1234567890", OnboardingValidator.normalizeDigits("\u0661\u0662\u0663\u0664\u0665\u0666\u0667\u0668\u0669\u0660"))
        assertEquals("a1b", OnboardingValidator.normalizeDigits("a1b"))
    }

    @Test
    fun ageParsing() {
        assertEquals(25, OnboardingValidator.parseAge("\u06F2\u06F5"))
        assertEquals(30, OnboardingValidator.parseAge(" 30 "))
        assertNull(OnboardingValidator.parseAge(""))
        assertNull(OnboardingValidator.parseAge("3"))
        assertNull(OnboardingValidator.parseAge("130"))
        assertNull(OnboardingValidator.parseAge("abc"))
    }

    @Test
    fun ageIsOptionalButMustBeValidWhenGiven() {
        assertTrue(OnboardingValidator.isAgeValid(""))
        assertTrue(OnboardingValidator.isAgeValid("  "))
        assertTrue(OnboardingValidator.isAgeValid("27"))
        assertFalse(OnboardingValidator.isAgeValid("2"))
        assertFalse(OnboardingValidator.isAgeValid("x"))
    }

    @Test
    fun nameNeedsTwoVisibleCharacters() {
        assertFalse(OnboardingValidator.isNameValid(""))
        assertFalse(OnboardingValidator.isNameValid(" a "))
        assertTrue(OnboardingValidator.isNameValid("\u0639\u0644\u06CC"))
    }

    @Test
    fun profileStepGate() {
        val base = OnboardingUiState(step = OnboardingStep.PROFILE)
        assertFalse(OnboardingValidator.canProceed(base))
        assertTrue(OnboardingValidator.canProceed(base.copy(name = "Ali")))
        assertFalse(OnboardingValidator.canProceed(base.copy(name = "Ali", ageText = "1")))
    }

    @Test
    fun goalsStepNeedsAtLeastOneLongTermGoal() {
        val base = OnboardingUiState(step = OnboardingStep.GOALS)
        assertFalse(OnboardingValidator.canProceed(base))
        val onlyShort = base.copy(lists = mapOf(ProfileItemKind.SHORT_TERM_GOAL to listOf("x")))
        assertFalse(OnboardingValidator.canProceed(onlyShort))
        val withLong = base.copy(lists = mapOf(ProfileItemKind.LONG_TERM_GOAL to listOf("x")))
        assertTrue(OnboardingValidator.canProceed(withLong))
    }

    @Test
    fun stepNavigation() {
        assertNull(OnboardingStep.WELCOME.previous())
        assertEquals(OnboardingStep.PROFILE, OnboardingStep.WELCOME.next())
        assertNull(OnboardingStep.HABITS.next())
    }
}
