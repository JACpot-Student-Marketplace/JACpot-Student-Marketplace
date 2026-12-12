package com.example.multiplatformapplication.state

import com.example.multiplatformapplication.model.Listing
import com.example.multiplatformapplication.model.ListingCategory
import com.example.multiplatformapplication.model.ListingStatus
import com.example.multiplatformapplication.ui.screens.formatBudgetInput
import com.example.multiplatformapplication.ui.screens.parseBudgetCents

/*
 * On-device "smart assist" for the request screen: no network, no model. It reads a plain-English
 * sentence ("english book in course 2a under 20 dollars"), finds listings that loosely match it, and
 * pre-fills a request draft. Rule based, so unusual wording is simply not understood (shortcut: English
 * only, small alias maps; extend the maps below when a real miss shows up).
 */

/** A course the student named. [subject] is the letters ("engl"), null for "course 2a". */
data class CourseRef(
    val subject: String?,
    val number: String,
    /** True when the student typed the letters themselves, so [display] can show them. */
    val explicit: Boolean,
) {
    val display get() = if (explicit && subject != null) "${subject.uppercase()} ${number.uppercase()}" else number.uppercase()
}

data class ParsedRequest(
    /** Meaningful words, lowercase, in the order typed. */
    val keywords: List<String>,
    val category: ListingCategory?,
    val course: CourseRef?,
    val maxBudgetCents: Long?,
)

data class RequestDraft(
    val title: String = "",
    val description: String = "",
    val courseCode: String = "",
    val budgetText: String = "",
)

private val STOPWORDS =
    setOf(
        "a",
        "an",
        "the",
        "i",
        "me",
        "my",
        "need",
        "needs",
        "want",
        "wants",
        "looking",
        "look",
        "for",
        "find",
        "get",
        "buy",
        "some",
        "something",
        "any",
        "anyone",
        "is",
        "are",
        "was",
        "be",
        "that",
        "thats",
        "that's",
        "this",
        "it",
        "its",
        "in",
        "on",
        "at",
        "of",
        "to",
        "with",
        "and",
        "or",
        "than",
        "less",
        "more",
        "under",
        "over",
        "below",
        "about",
        "around",
        "please",
        "pls",
        "cheap",
        "good",
        "used",
        "new",
        "course",
        "class",
        "dollar",
        "dollars",
        "bucks",
        "buck",
        "cad",
        "have",
        "has",
        "max",
        "maximum",
        "most",
        "within",
        "up",
        "free",
        "can",
        "who",
        "got",
        "does",
        "you",
    )

/** Subject words to the start of the course codes they usually appear in. */
private val SUBJECTS =
    mapOf(
        "english" to "eng",
        "mathematics" to "math",
        "maths" to "math",
        "math" to "math",
        "chemistry" to "chem",
        "chem" to "chem",
        "physics" to "phys",
        "phys" to "phys",
        "biology" to "bio",
        "bio" to "bio",
        "economics" to "econ",
        "econ" to "econ",
        "psychology" to "psy",
        "psych" to "psy",
        "statistics" to "stat",
        "stats" to "stat",
    )

private val TEXTBOOK_WORDS = setOf("textbook", "textbooks", "coursebook", "coursebooks")

/** "book" alone is ambiguous (novels), so it only means textbook when a course or subject was named. */
private val BOOK_WORDS = setOf("book", "books")

private val CATEGORY_WORDS =
    buildMap {
        listOf("calculator", "pen", "pens", "binder", "notebook", "stapler", "backpack").forEach { put(it, ListingCategory.SUPPLIES) }
        listOf("laptop", "charger", "headphones", "monitor", "tablet", "keyboard", "mouse").forEach { put(it, ListingCategory.ELECTRONICS) }
        listOf("hoodie", "jacket", "coat", "shirt", "sweater").forEach { put(it, ListingCategory.CLOTHING) }
        listOf("guitar", "lego", "puzzle", "skates").forEach { put(it, ListingCategory.HOBBY) }
    }

private val TOKEN = Regex("[a-z0-9']+")
private val NUMBER_ONLY_COURSE = Regex("""\b(?:course|class)\s+(\d{1,3}[a-z]?)\b""")
private val SUBJECT_COURSE =
    Regex("""\b(${SUBJECTS.keys.sortedByDescending { it.length }.joinToString("|")})\s*(\d{3}[a-z]?|\d{1,2}[a-z])\b""")
private val FULL_COURSE = Regex("""\b([a-z]{2,5})\s?(\d{3}[a-z]?|\d{1,2}[a-z])\b""")
private val BUDGET =
    Regex(
        """(?:\b(under|below|less than|max|maximum|up to|at most|no more than|within|for|around|about)\s+)?""" +
            """(\$)?\s*(\d+(?:\.\d{1,2})?)(?![a-z\d])\s*(dollars?|bucks?|cad|\$)?""",
    )

fun parseRequestText(text: String): ParsedRequest {
    var rest = text.lowercase().replace('’', '\'')

    // Course first, so its digits can never be read as money ("cs135 under 40").
    var course: CourseRef? = null
    NUMBER_ONLY_COURSE.find(rest)?.let { m ->
        course = CourseRef(null, m.groupValues[1], false)
        rest = rest.removeRange(m.range)
    }
    if (course == null) {
        SUBJECT_COURSE.find(rest)?.let { m ->
            course = CourseRef(SUBJECTS.getValue(m.groupValues[1]), m.groupValues[2], false)
            rest = rest.removeRange(m.range)
        }
    }
    if (course == null) {
        // "in 2a", "up 3d" and similar never count: the letters must not be a filler word.
        FULL_COURSE.findAll(rest).firstOrNull { it.groupValues[1] !in STOPWORDS }?.let { m ->
            course = CourseRef(m.groupValues[1], m.groupValues[2], true)
            rest = rest.removeRange(m.range)
        }
    }

    // A number is money only with a cue ("under 40"), a unit ("20 dollars") or a "$". A bare number is never guessed.
    var budget: Long? = null
    for (m in BUDGET.findAll(rest)) {
        val (cue, dollar, number, unit) = m.destructured
        if (cue.isEmpty() && dollar.isEmpty() && unit.isEmpty()) continue
        val cents = parseBudgetCents(number)?.takeIf { it > 0 } ?: continue
        budget = cents
        rest = rest.removeRange(m.range)
        break
    }

    val tokens =
        TOKEN
            .findAll(rest)
            .map { it.value.trim('\'') }
            .filter { it.isNotEmpty() }
            .toList()
    val keywords = tokens.filter { it !in STOPWORDS && it.length >= 3 && !it.all(Char::isDigit) }
    val knowsSubject = tokens.any { subjectOf(it) != null }
    val category =
        tokens.firstNotNullOfOrNull { t ->
            when {
                t in TEXTBOOK_WORDS -> ListingCategory.TEXTBOOKS
                t in BOOK_WORDS && (course != null || knowsSubject) -> ListingCategory.TEXTBOOKS
                else -> CATEGORY_WORDS[t]
            }
        }
    return ParsedRequest(keywords, category, course, budget)
}

/** Listings that loosely fit [text], best first, at most three. Own, sold and deleted listings are never suggested. */
fun matchListings(
    text: String,
    listings: List<Listing>,
    currentUserId: String?,
): List<Listing> {
    val parsed = parseRequestText(text)
    if (parsed.keywords.isEmpty() && parsed.course == null && parsed.category == null) return emptyList()
    return listings
        .filter { it.status == ListingStatus.ACTIVE && it.ownerId != currentUserId }
        .map { it to score(it, parsed) }
        .filter { it.second >= MIN_SCORE }
        .sortedWith(compareByDescending<Pair<Listing, Int>> { it.second }.thenByDescending { it.first.createdAt })
        .take(MAX_MATCHES)
        .map { it.first }
}

/** Fields for the request form from what the student typed. Anything not said stays empty. */
fun draftFromText(text: String): RequestDraft {
    val parsed = parseRequestText(text)
    // Whole words only, cut at 60 characters; no words left means an empty title, never garbled text.
    var title = ""
    for (word in parsed.keywords) {
        val next = if (title.isEmpty()) word else "$title $word"
        if (next.length > MAX_TITLE) break
        title = next
    }
    return RequestDraft(
        title = title.replaceFirstChar { it.uppercase() },
        description = text.trim(),
        courseCode = parsed.course?.display.orEmpty(),
        budgetText = parsed.maxBudgetCents?.let { formatBudgetInput(it) }.orEmpty(),
    )
}

private const val MIN_SCORE = 3
private const val MAX_MATCHES = 3
private const val MAX_TITLE = 60

private fun score(
    listing: Listing,
    parsed: ParsedRequest,
): Int {
    val strong = words("${listing.title} ${listing.author.orEmpty()} ${listing.courseCode.orEmpty()}")
    val weak = words(listing.description)
    val code = listing.courseCode?.let { norm(it) }.orEmpty()
    var total = 0
    parsed.course?.let { if (courseMatches(it, code)) total += 6 }
    if (parsed.category != null && parsed.category == listing.category) total += 3
    for (word in parsed.keywords) {
        val subject = subjectOf(word)
        total +=
            when {
                word in strong -> 3
                word in weak -> 1
                subject != null && code.startsWith(subject) -> 3
                // Typos only count when there is no exact hit, so "book" never drifts to "boot".
                strong.any { isTypoOf(word, it) } -> 3
                weak.any { isTypoOf(word, it) } -> 1
                else -> 0
            }
    }
    if (parsed.maxBudgetCents != null && listing.priceCents > parsed.maxBudgetCents) total -= 2
    return total
}

/** Compares on a token boundary: "2a" fits "ENGL 2A" and "ENGL2A", not "ENGL 12A" or "MATH 102A". */
private fun courseMatches(
    course: CourseRef,
    listingCode: String,
): Boolean {
    if (listingCode.isEmpty()) return false
    val number = course.number.lowercase()
    val trailing = Regex("""(\d+[a-z]?)$""").find(listingCode)?.value
    return when {
        course.subject == null -> trailing == number
        else -> listingCode == course.subject + number || (listingCode.startsWith(course.subject) && trailing == number)
    }
}

private fun norm(code: String) = code.lowercase().filter { it.isLetterOrDigit() }

private fun words(text: String): Set<String> = TOKEN.findAll(text.lowercase()).map { it.value }.toSet()

private fun subjectOf(word: String): String? = SUBJECTS[word] ?: SUBJECTS.entries.firstOrNull { isTypoOf(word, it.key) }?.value

/** Typo tolerance for words of 5+ letters: same first letter and one edit (two for 8+ letters). */
private fun isTypoOf(
    word: String,
    other: String,
): Boolean {
    if (word.length < 5 || word == other || word[0] != other.firstOrNull()) return false
    return editDistance(word, other) <= if (word.length <= 7) 1 else 2
}

/** Edit distance where swapping two neighbouring letters ("calcualtor") counts as one edit. */
private fun editDistance(
    a: String,
    b: String,
): Int {
    val d =
        Array(a.length + 1) { i ->
            IntArray(b.length + 1) { j ->
                if (i == 0) {
                    j
                } else if (j == 0) {
                    i
                } else {
                    0
                }
            }
        }
    for (i in 1..a.length) {
        for (j in 1..b.length) {
            val cost = if (a[i - 1] == b[j - 1]) 0 else 1
            d[i][j] = minOf(d[i - 1][j] + 1, d[i][j - 1] + 1, d[i - 1][j - 1] + cost)
            if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) d[i][j] = minOf(d[i][j], d[i - 2][j - 2] + 1)
        }
    }
    return d[a.length][b.length]
}
