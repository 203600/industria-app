package be.industriaapp.data

import java.time.LocalDateTime

/**
 * Activities as published on app.industria.be on 25 December 2026. Shown until the first
 * successful refresh, so the app is useful on first launch without a connection.
 */
val snapshotEvents = listOf(
    IndustriaEvent(
        id = 53,
        title = "Industria Skitrip Les Sybelles 2027",
        start = LocalDateTime.of(2027, 1, 29, 20, 0),
        end = LocalDateTime.of(2027, 2, 6, 12, 0),
        location = "Les Sybelles, French Alps",
        description = "Bus, six-day ski pass and accommodation for €754.",
        imageUrl = "https://app.industria.be/files/activities/Website_banner.png",
    ),
    IndustriaEvent(
        id = 76,
        title = "Croque bevraging",
        start = LocalDateTime.of(2027, 2, 9, 11, 0),
        end = LocalDateTime.of(2027, 2, 9, 15, 0),
        location = "Atrium - Groep T",
        description = "Fill in the survey about your courses and show the confirmation at the stand for a reward.",
    ),
    IndustriaEvent(
        id = 30,
        title = "Tweedehands boekenverkoop 1",
        start = LocalDateTime.of(2027, 2, 11, 9, 0),
        end = null,
        location = "Atrium - Groep T",
        description = "Sell your old books at the second-hand book sale.",
        imageUrl = "https://app.industria.be/files/activities/07852a03-4987-4b07-9964-e1838d2d5cbf.jpeg",
    ),
    IndustriaEvent(
        id = 94,
        title = "Group T Jobfair by Industria 2027",
        start = LocalDateTime.of(2027, 2, 16, 11, 11),
        end = LocalDateTime.of(2027, 2, 16, 18, 0),
        location = "Brabanthal",
        description = "Meet more than 120 companies, followed by a reception. Shuttle buses run from Groep T and C300 in Arenberg.",
        imageUrl = "https://app.industria.be/files/activities/ondernemersdag2024-67.jpg",
    ),
    IndustriaEvent(
        id = 31,
        title = "Tweedehands boekenverkoop 2",
        start = LocalDateTime.of(2027, 2, 23, 9, 0),
        end = null,
        location = "Atrium - Groep T",
        description = "Sell your old books at the second-hand book sale.",
        imageUrl = "https://app.industria.be/files/activities/ca09f9d8-0121-426d-b409-96cbbae6a228.jpeg",
    ),
)
