package be.industriaapp.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.jsoup.HttpStatusException
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.io.IOException
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.seconds

data class Dish(
    val name: String,
    val category: String,
    /** Prices for KU Leuven students and staff, other students, and everyone else. */
    val prices: List<String>,
    val labels: List<String>,
    val imageUrl: String?,
)

/** A day's menu, and the days that the restaurant opens. */
data class AlmaDay(val menu: List<Dish>, val dates: List<LocalDate> = emptyList())

/** A site asks the app to slow down. */
class SiteBusy : IOException()

/** The day's menu from the public pages of alma.be. */
object Alma {
    val restaurants = listOf(
        "groep-t" to "Groep T", "alma-1" to "Alma 1", "alma-2" to "Alma 2", "alma-3" to "Alma 3",
        "alma-gasthuisberg" to "Gasthuisberg", "alma-quadrivium" to "Quadrivium", "de-moete" to "De Moete",
        "t-academisch-kwartier" to "'t Academisch Kwartier", "esat2" to "ESAT", "kulak-restaurant" to "KULAK",
    )

    /** Pages of this session. Alma refuses visitors who ask for many pages at once. */
    private val loaded = ConcurrentHashMap<Pair<String, LocalDate>, AlmaDay>()

    suspend fun day(restaurant: String, day: LocalDate): AlmaDay = loaded[restaurant to day] ?: withContext(Dispatchers.IO) {
        val url = "https://www.alma.be/nl/restaurants/$restaurant?date=$day"
        suspend fun page(waits: List<Int>): Document = try {
            Jsoup.parse(Kept.page(url) { Jsoup.connect(url).timeout(20_000).get().outerHtml() }, url)
        } catch (e: HttpStatusException) {
            if (e.statusCode != 429) throw e
            delay((waits.firstOrNull() ?: throw SiteBusy()).seconds)
            page(waits.drop(1))
        }
        val page = page(waits = listOf(3, 6))
        AlmaDay(parse(page), dates(page)).also { loaded[restaurant to day] = it }
    }

    /** The first day from [from] that has a menu, with that menu. Null when nothing is planned. */
    suspend fun nextMenu(
        restaurant: String, from: LocalDate, day: suspend (String, LocalDate) -> AlmaDay = ::day,
    ): Pair<LocalDate, List<Dish>>? {
        val today = day(restaurant, from)
        if (today.menu.isNotEmpty()) return from to today.menu
        // The page lists the days that Alma opens. One without a menu yet can be among them.
        for (next in today.dates.filter { it > from }.sorted().take(4)) {
            val menu = day(restaurant, next).menu
            if (menu.isNotEmpty()) return next to menu
        }
        return null
    }

    fun dates(doc: Document): List<LocalDate> = Regex("""\d{4}-\d{2}-\d{2}""")
        .findAll(doc.selectFirst("[data-dates]")?.attr("data-dates").orEmpty()).map { LocalDate.parse(it.value) }.toList()

    fun parse(doc: Document): List<Dish> {
        var category = ""
        val dishes = mutableListOf<Dish>()
        for (element in doc.select(".text-custom-title[id], .js-menu")) {
            if (!element.hasClass("js-menu")) {
                category = element.text().replace(Regex("""\s*\(\d+\)$"""), "")
                continue
            }
            dishes += Dish(
                name = element.selectFirst("h4")?.text() ?: continue,
                category = category,
                prices = listOf("kul", "notKul", "other").mapNotNull { type ->
                    element.selectFirst(".js-price[data-type=$type]")?.text()?.replace(" ", "")
                },
                // The second group of icons is the climate score, whose names mean little on their own.
                labels = element.select("div.absolute img").filter { "Iconen" in it.attr("src") || "label" in it.attr("src") }
                    .map { it.attr("alt") }.distinct(),
                imageUrl = element.selectFirst("picture source[srcset], picture img[srcset]")
                    ?.attr("srcset")?.substringBefore(' ')?.ifEmpty { null }?.let { "https://www.alma.be$it" },
            )
        }
        return dishes
    }
}
