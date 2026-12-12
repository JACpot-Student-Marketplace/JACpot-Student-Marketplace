package com.example.multiplatformapplication.model

val ListingCategory.label: String
    get() =
        when (this) {
            ListingCategory.TEXTBOOKS -> "Textbooks"
            ListingCategory.SUPPLIES -> "School supplies"
            ListingCategory.CLOTHING -> "Clothing"
            ListingCategory.ELECTRONICS -> "Electronics"
            ListingCategory.HOBBY -> "Hobby"
            ListingCategory.OTHER -> "Other"
        }

val ItemCondition.label: String
    get() =
        when (this) {
            ItemCondition.NEW -> "New"
            ItemCondition.LIKE_NEW -> "Like new"
            ItemCondition.GOOD -> "Good"
            ItemCondition.FAIR -> "Fair"
            ItemCondition.POOR -> "Poor"
        }

// In cad prices from cents, so 100 is $1. 1250 would be $12.50
fun formatPrice(cents: Long): String {
    val dollars = cents / 100
    val rest = cents % 100
    return if (rest == 0L) "\$$dollars" else "\$$dollars.${rest.toString().padStart(2, '0')}"
}

fun formatPostedAgo(
    createdAt: Long,
    now: Long,
): String {
    val minutes = (now - createdAt).coerceAtLeast(0) / 60_000
    return when {
        minutes < 1 -> "Just now"
        minutes < 60 -> "${minutes}m ago"
        minutes < 60 * 24 -> "${minutes / 60}h ago"
        minutes < 60 * 24 * 7 -> "${minutes / (60 * 24)}d ago"
        else -> "${minutes / (60 * 24 * 7)}w ago"
    }
}

val MeetupZone.label: String
    get() =
        when (this) {
            MeetupZone.LIBRARY_ENTRANCE -> "Library Entrance"
            MeetupZone.STEWART_CAFETERIA -> "Cafeteria"
            MeetupZone.AME_ENTRANCE -> "AME Entrance"
            MeetupZone.CASGRAIN_LOUNGE -> "Casgrain Student Lounge"
        }

val OfferStatus.label: String
    get() =
        when (this) {
            OfferStatus.PENDING -> "Pending"
            OfferStatus.ACCEPTED -> "Accepted"
            OfferStatus.DECLINED -> "Declined"
        }

/** Inbox line for an offer. Pending names the spot; a decision names the outcome. */
fun buyRequestPreview(buyRequest: BuyRequest): String {
    val price = formatPrice(buyRequest.priceCents)
    return when (buyRequest.status) {
        OfferStatus.PENDING -> "Buy request · $price · ${buyRequest.meetupZone.label}"
        OfferStatus.ACCEPTED -> "Offer accepted · $price"
        OfferStatus.DECLINED -> "Offer declined · $price"
    }
}

/** When this offer last changed, so a decision sorts ahead of the original send. */
fun buyRequestActivityAt(buyRequest: BuyRequest): Long =
    buyRequest.decidedAt?.let { maxOf(it, buyRequest.createdAt) } ?: buyRequest.createdAt

val RequestStatus.label: String
    get() =
        when (this) {
            RequestStatus.ACTIVE -> "Active"
            RequestStatus.CLOSED -> "Closed"
            RequestStatus.FULFILLED -> "Fulfilled"
            RequestStatus.EXPIRED -> "Expired"
        }
