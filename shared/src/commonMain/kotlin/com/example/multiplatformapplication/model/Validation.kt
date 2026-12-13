package com.example.multiplatformapplication.model

private const val JAC_EMAIL_SUFFIX = "@johnabbottcollege.net"
private const val THIRTY_DAYS_MS = 30L * 24 * 60 * 60 * 1000

fun validateEmail(email: String): String? =
    if (email == email.lowercase() && email.endsWith(JAC_EMAIL_SUFFIX) && email.substringBefore("@").isNotBlank()) {
        null
    } else {
        "Use a lowercase @johnabbottcollege.net email."
    }

fun validateListing(listing: Listing): List<String> {
    val errors = mutableListOf<String>()
    if (listing.title.isBlank()) errors += "Title is required."
    if (listing.description.isBlank()) errors += "Description is required."
    if (listing.priceCents <= 0) errors += "Price must be greater than zero."
    if (listing.photoUrls.size > 5) errors += "A listing can have at most five photos."
    val hasBookDetails = listing.author != null || listing.releaseDate != null || listing.accessCodeUsed != null
    if (listing.category != ListingCategory.TEXTBOOKS && hasBookDetails) {
        errors += "Author, release date, and access code apply only to textbooks."
    }
    return errors
}

private val DATE_PATTERN = Regex("""(\d{4})-(\d{2})-(\d{2})""")

fun validateNewListing(listing: NewListing): List<String> {
    val errors = mutableListOf<String>()
    when {
        listing.title.isBlank() -> errors += "Title is required."
        listing.title.length > 100 -> errors += "Title must be 100 characters or fewer."
    }
    when {
        listing.description.isBlank() -> errors += "Description is required."
        listing.description.length > 2000 -> errors += "Description must be 2000 characters or fewer."
    }
    if (listing.priceCents <= 0) errors += "Price must be greater than zero."
    if (listing.priceCents > 1_000_000) errors += "Price must be $10,000 or less."
    if ((listing.courseCode?.length ?: 0) > 20) errors += "Course code must be 20 characters or fewer."
    if ((listing.author?.length ?: 0) > 200) errors += "Author must be 200 characters or fewer."
    listing.releaseDate?.let { date ->
        val parts = DATE_PATTERN.matchEntire(date)?.destructured
        val valid = parts != null && parts.component2().toInt() in 1..12 && parts.component3().toInt() in 1..31
        if (!valid) errors += "Release date must look like 2024-01-01."
    }
    if (listing.photoUrls.size > 5) errors += "A listing can have at most five photos."
    if (listing.photoUrls.any { !it.startsWith("https://") && !it.startsWith("http://") }) {
        errors += "Photo links must start with http:// or https://."
    }
    val hasBookDetails = listing.author != null || listing.releaseDate != null || listing.accessCodeUsed != null
    if (listing.category != ListingCategory.TEXTBOOKS && hasBookDetails) {
        errors += "Author, release date, and access code apply only to textbooks."
    }
    return errors
}

fun validateRequest(request: Request): List<String> {
    val errors = mutableListOf<String>()
    if (request.title.isBlank()) errors += "Title is required."
    if (request.description.isBlank()) errors += "Description is required."
    val hasCourse = !request.courseCode.isNullOrBlank()
    val hasBudget = request.maxBudgetCents != null
    if (!hasCourse && !hasBudget) errors += "Provide a course code or a maximum budget."
    if (request.maxBudgetCents != null && request.maxBudgetCents <= 0) {
        errors += "Budget must be greater than zero."
    }
    return errors
}

fun requestExpiresAt(
    createdAt: Long,
    neededBy: Long?,
): Long {
    val afterThirtyDays = createdAt + THIRTY_DAYS_MS
    return if (neededBy != null && neededBy < afterThirtyDays) neededBy else afterThirtyDays
}

fun validateConversation(conversation: Conversation): List<String> {
    val errors = mutableListOf<String>()
    val hasListing = conversation.listingId != null
    val hasRequest = conversation.requestId != null
    if (hasListing == hasRequest) errors += "A conversation belongs to one listing or one request."
    if (conversation.buyerId == conversation.sellerId) errors += "Buyer and seller must be different students."
    return errors
}

private val CHAT_PHOTO_NAME =
    Regex("""[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}\.jpg""")

/** True when [url] looks like a chat upload, whatever host stored it. A pasted listing or web link does not. */
fun looksLikeChatUpload(url: String): Boolean {
    val file = chatUploadFile(url) ?: return false
    return CHAT_PHOTO_NAME.matches(file)
}

/**
 * True when [url] is a chat photo [publicPrefix] would have returned for [senderId].
 * [publicPrefix] is the store's photo base, such as `https://photos.test/`.
 */
fun isOwnChatUpload(
    publicPrefix: String,
    senderId: String,
    url: String,
): Boolean {
    if (senderId.isBlank() || '/' in senderId || '\\' in senderId) return false
    val folder = publicPrefix.trimEnd('/') + "/chat/$senderId/"
    if (!url.startsWith(folder)) return false
    return CHAT_PHOTO_NAME.matches(url.removePrefix(folder))
}

private fun chatUploadFile(url: String): String? {
    if (url.any { it.isWhitespace() } || '?' in url || '#' in url) return null
    if (!url.startsWith("https://") && !url.startsWith("http://")) return null
    val marker = "/chat/"
    val at = url.indexOf(marker)
    if (at < 0) return null
    val rest = url.substring(at + marker.length)
    val slash = rest.indexOf('/')
    if (slash <= 0 || slash != rest.lastIndexOf('/')) return null
    val file = rest.substring(slash + 1)
    return file.takeIf { it.isNotEmpty() }
}

/** Inbox line for a message. A photo with no caption reads as Photo. */
fun messagePreview(
    body: String,
    imageUrl: String?,
): String {
    val text = body.trim()
    if (text.isNotEmpty()) return text
    return if (imageUrl != null && looksLikeChatUpload(imageUrl)) "Photo" else ""
}

fun validateMessage(message: Message): String? {
    val image = message.imageUrl?.takeIf { it.isNotBlank() }
    if (image != null && !looksLikeChatUpload(image)) return "Send a photo from your camera or gallery."
    if (message.body.isBlank() && image == null) return "Message text is required."
    return null
}

fun validateBuyRequest(buyRequest: BuyRequest): String? =
    when {
        buyRequest.priceCents < 0 -> "Offer price must be zero or greater."
        buyRequest.priceCents > MAX_OFFER_CENTS -> "Price must be $10,000 or less."
        else -> null
    }

/** Null means the link is fine. A blank link is allowed and removes the photo. */
fun validatePhotoUrl(url: String): String? =
    when {
        url.isBlank() -> null
        url.length > 2000 -> "Photo link must be 2000 characters or fewer."
        !url.startsWith("https://") && !url.startsWith("http://") -> "Photo link must start with http:// or https://."
        else -> null
    }
