package com.example.multiplatformapplication

import com.example.multiplatformapplication.model.MAX_OFFER_CENTS
import com.example.multiplatformapplication.model.MeetupZone
import com.example.multiplatformapplication.model.adjustOfferCents
import com.example.multiplatformapplication.model.offerPriceField
import com.example.multiplatformapplication.model.offerPriceInput
import com.example.multiplatformapplication.model.parseOfferDollars
import com.example.multiplatformapplication.model.validateBuyRequest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class OfferPriceTest {
    @Test
    fun parseOfferDollarsAcceptsWholeDollarsCentsAndADollarSign() {
        assertEquals(0L, parseOfferDollars("0"))
        assertEquals(1_200L, parseOfferDollars("12"))
        assertEquals(1_250L, parseOfferDollars("12.5"))
        assertEquals(1_250L, parseOfferDollars("12.50"))
        assertEquals(1_200L, parseOfferDollars("$12"))
        assertEquals(1_200L, parseOfferDollars("  12  "))
        assertEquals(1_200L, parseOfferDollars("12."))
        assertEquals(MAX_OFFER_CENTS, parseOfferDollars("10000"))
    }

    @Test
    fun parseOfferDollarsRejectsAnUnfinishedOrIllegalAmount() {
        assertNull(parseOfferDollars(""))
        assertNull(parseOfferDollars("   "))
        assertNull(parseOfferDollars("."))
        assertNull(parseOfferDollars("12.345"))
        assertNull(parseOfferDollars("abc"))
        assertNull(parseOfferDollars("10000.01"))
        assertNull(parseOfferDollars("10001"))
    }

    @Test
    fun offerPriceInputKeepsADraftAndStripsTheDollarSign() {
        assertEquals("", offerPriceInput(""))
        assertEquals("12.", offerPriceInput("12."))
        assertEquals("12.50", offerPriceInput("$12.50"))
        assertEquals("12.50", offerPriceInput("  $12.50"))
        assertNull(offerPriceInput("abc"))
        assertNull(offerPriceInput("12.345"))
        assertNull(offerPriceInput("12.5.0"))
    }

    @Test
    fun theStepperStaysInsideThePriceRange() {
        assertEquals(0L, adjustOfferCents(50L, -100))
        assertEquals(MAX_OFFER_CENTS, adjustOfferCents(MAX_OFFER_CENTS - 50, 100))
        assertEquals(200L, adjustOfferCents(100L, 100))
    }

    @Test
    fun theStepperWritesWholeDollarsWithoutADecimal() {
        assertEquals("0", offerPriceField(0L))
        assertEquals("12", offerPriceField(1_200L))
        assertEquals("12.50", offerPriceField(1_250L))
        assertEquals("12.05", offerPriceField(1_205L))
        assertEquals("10000", offerPriceField(MAX_OFFER_CENTS + 50))
        assertEquals("0", offerPriceField(-50))
    }

    @Test
    fun validationAllowsZeroThroughTheCeiling() {
        assertNull(validateBuyRequest(draft(0L)))
        assertNull(validateBuyRequest(draft(MAX_OFFER_CENTS)))
        assertEquals("Offer price must be zero or greater.", validateBuyRequest(draft(-1L)))
        assertEquals("Price must be $10,000 or less.", validateBuyRequest(draft(MAX_OFFER_CENTS + 1)))
    }
}

private fun draft(cents: Long) =
    com.example.multiplatformapplication.model.BuyRequest(
        id = "draft",
        conversationId = "c",
        buyerId = "",
        priceCents = cents,
        meetupZone = MeetupZone.LIBRARY_ENTRANCE,
        createdAt = 0L,
    )
