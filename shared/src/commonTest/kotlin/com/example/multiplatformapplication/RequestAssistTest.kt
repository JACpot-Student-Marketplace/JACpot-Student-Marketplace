package com.example.multiplatformapplication

import com.example.multiplatformapplication.model.ItemCondition
import com.example.multiplatformapplication.model.Listing
import com.example.multiplatformapplication.model.ListingCategory
import com.example.multiplatformapplication.model.ListingStatus
import com.example.multiplatformapplication.state.draftFromText
import com.example.multiplatformapplication.state.matchListings
import com.example.multiplatformapplication.state.parseRequestText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RequestAssistTest {
    private fun listing(
        id: String,
        title: String,
        code: String? = null,
        category: ListingCategory = ListingCategory.TEXTBOOKS,
        description: String = "",
        owner: String = "seller",
        price: Long = 1500,
        status: ListingStatus = ListingStatus.ACTIVE,
    ) = Listing(
        id = id,
        ownerId = owner,
        title = title,
        description = description,
        category = category,
        condition = ItemCondition.GOOD,
        priceCents = price,
        courseCode = code,
        status = status,
        createdAt = 1,
        updatedAt = 1,
    )

    private fun ids(
        text: String,
        vararg listings: Listing,
        me: String? = "me",
    ) = matchListings(text, listings.toList(), me).map { it.id }

    @Test
    fun understandsThePlainEnglishExample() {
        val p = parseRequestText("english book that is in course 2a thats less than 20 dollars")
        assertEquals(listOf("english", "book"), p.keywords)
        assertEquals(ListingCategory.TEXTBOOKS, p.category)
        assertEquals("2A", p.course?.display)
        assertEquals(2000L, p.maxBudgetCents)
        assertEquals(
            listOf("1"),
            ids("english book that is in course 2a thats less than 20 dollars", listing("1", "Reading Poetry", "ENGL 2A")),
        )
    }

    @Test
    fun toleratesTypos() {
        val book = listing("1", "Calculus textbook", "MATH 135")
        val calc = listing("2", "Casio calculator", category = ListingCategory.SUPPLIES)
        assertEquals(listOf("1"), ids("calculs textbok", book, calc))
        assertEquals(listOf("2"), ids("calcualtor", book, calc))
        assertEquals(listOf("1"), ids("englsh textbook", listing("1", "Poetry anthology", "ENGL 2A")))
    }

    @Test
    fun shortWordsNeverFuzz() {
        assertEquals(
            emptyList(),
            ids(
                "book",
                listing("1", "Rain boot", category = ListingCategory.OTHER),
                listing("2", "Cook pan", category = ListingCategory.OTHER),
            ),
        )
        assertEquals(emptyList(), ids("text", listing("1", "Chemistry test", category = ListingCategory.OTHER)))
    }

    @Test
    fun numberOnlyCourseMatchesOnATokenBoundary() {
        val right = listing("1", "Poetry", "ENGL 2A", category = ListingCategory.OTHER)
        val wrong = listing("2", "Algebra", "MATH 102A", category = ListingCategory.OTHER)
        val wrong2 = listing("3", "Essays", "ENGL 12A", category = ListingCategory.OTHER)
        assertEquals(listOf("1"), ids("something for course 2a", right, wrong, wrong2))
    }

    @Test
    fun fillerPhrasesAreNotCourseCodes() {
        assertNull(parseRequestText("need it in 2 weeks").course)
        assertNull(parseRequestText("need it in 3d").course)
        assertNull(parseRequestText("harry potter book 2").course)
    }

    @Test
    fun budgetNeedsACueOrUnit() {
        assertEquals(4000L, parseRequestText("cs135 under 40").maxBudgetCents)
        assertEquals("CS 135", parseRequestText("cs135 under 40").course?.display)
        assertEquals(2050L, parseRequestText("lamp \$20.50").maxBudgetCents)
        assertEquals(200L, parseRequestText("pen for 2 bucks").maxBudgetCents)
        assertEquals(2000L, parseRequestText("lamp for 20").maxBudgetCents)
        assertNull(parseRequestText("lamp 20").maxBudgetCents)
        assertNull(parseRequestText("free lamp").maxBudgetCents)
    }

    @Test
    fun stopwordOnlyInputAttemptsNoMatch() {
        val any = listing("1", "Something nice", description = "i need something")
        assertEquals(emptyList(), ids("I need something", any))
        assertEquals("", draftFromText("I need something").title)
    }

    @Test
    fun skipsOwnSoldAndWeakMatches() {
        val mine = listing("1", "Poetry anthology", owner = "me")
        val sold = listing("2", "Poetry anthology", status = ListingStatus.SOLD)
        val descOnly = listing("3", "Desk lamp", category = ListingCategory.OTHER, description = "great for poetry nights")
        val ok = listing("4", "Poetry anthology")
        assertEquals(listOf("4"), ids("poetry", mine, sold, descOnly, ok))
    }

    @Test
    fun overBudgetStaysAsALooseMatch() {
        assertTrue(ids("poetry anthology under 5 dollars", listing("1", "Poetry anthology", price = 2500)).isNotEmpty())
    }

    @Test
    fun draftFillsOnlyWhatWasSaid() {
        val d = draftFromText("english book that is in course 2a thats less than 20 dollars")
        assertEquals("English book", d.title)
        assertEquals("2A", d.courseCode)
        assertEquals("20.00", d.budgetText)
        assertEquals("english book that is in course 2a thats less than 20 dollars", d.description)
        assertEquals("", draftFromText("calculator").courseCode)
        assertEquals("", draftFromText("calculator").budgetText)
    }

    @Test
    fun draftTitleStopsAtSixtyCharactersOnAWordBoundary() {
        val long = List(20) { "elephant" }.joinToString(" ")
        val title = draftFromText(long).title
        assertTrue(title.length <= 60)
        assertTrue(title.split(" ").all { it.lowercase() == "elephant" })
    }

    @Test
    fun lowercasingIsLocaleIndependent() {
        assertEquals(listOf("island"), parseRequestText("ISLAND").keywords)
    }
}
