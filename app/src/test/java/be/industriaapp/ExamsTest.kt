package be.industriaapp

import be.industriaapp.data.Exam
import be.industriaapp.data.ExamPeriod
import be.industriaapp.data.Findable
import be.industriaapp.data.HomeSection
import be.industriaapp.data.PersonalItem
import be.industriaapp.data.Plan
import be.industriaapp.data.PlanKind
import be.industriaapp.data.Search
import be.industriaapp.data.Settings
import be.industriaapp.data.Songs
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ExamsTest {
    @Test fun readsExamsFromKuLoket() {
        // 1799712000000 is 12 January 2027 in UTC.
        val answer = """{"d":{"results":[
            {"moduleCode":"X2","moduleTitle":"Later","examDate":"20270120","examBegtime":"PT00H00M00S","examEndtime":"PT00H00M00S","groupInfo":"See Toledo"},
            {"moduleCode":"X1","moduleTitle":"Example","evaluationText":"Written","examDate":"/Date(1799712000000)/","examBegtime":"PT09H00M00S","examEndtime":"PT12H30M00S",
             "toLocation":{"results":[{"roomName":"Large hall","mnemonic":"GT 00.01.02","buildingName":"Campus X"},{"roomName":"Campus X A102","mnemonic":"a102","buildingName":"Campus X"}]}},
            {"moduleCode":"X3","moduleTitle":"No date yet","examDate":null}]}}"""
        val exams = Exam.parse(answer)!!
        assertEquals(
            listOf(
                Exam("Example", LocalDateTime.of(2027, 1, 12, 9, 0), LocalDateTime.of(2027, 1, 12, 12, 30), "Large hall, GT 00.01.02, Campus X; Campus X A102", "Written"),
                Exam("Later", LocalDateTime.of(2027, 1, 20, 0, 0), null, "See Toledo", allDay = true),
            ), exams,
        )
        assertEquals(exams, Exam.read(Exam.write(exams)))
        assertEquals(emptyList<Exam>(), Exam.parse("""{"d":{"results":[]}}"""))
        assertEquals(null, Exam.parse("Log in"))
        assertEquals(null, Exam.parse("""{"error":{"code":"x"}}"""))
    }

    @Test fun examsBelongToAPeriod() {
        fun period(year: Int, month: Int, day: Int) = ExamPeriod.of(LocalDate.of(year, month, day))
        assertEquals(List(3) { ExamPeriod.WINTER to 2027 }, listOf(period(2026, 11, 9), period(2027, 1, 11), period(2027, 2, 5)))
        assertEquals(listOf(ExamPeriod.SUMMER to 2027, ExamPeriod.SUMMER to 2027, ExamPeriod.RESIT to 2027, ExamPeriod.RESIT to 2027), listOf(period(2027, 6, 1), period(2027, 7, 2), period(2027, 8, 16), period(2027, 9, 4)))
    }

    @Test fun examsJoinThePlan() {
        val now = LocalDateTime.of(2027, 1, 10, 8, 0)
        val own = PersonalItem(1, "Oral", now.plusDays(1), now.plusDays(1).plusHours(1), exam = true)
        assertEquals(listOf(own), PersonalItem.read(PersonalItem.write(listOf(own))))
        val written = Exam("Written", now.plusDays(2), null)
        val items = Plan.items(emptyList(), emptyList(), listOf(own), emptyList(), now, exams = listOf(written))
        assertEquals(listOf("Oral" to PlanKind.EXAM, "Written" to PlanKind.EXAM), items.map { it.title to it.kind })
    }

    @Test fun newHomePartsGetTheirPlace() {
        val old = Settings.read("""{"reminders":{},"home":["PHOTOS","ACTIVITIES","SHORTCUTS","TODAY","MAGAZINE","RECUP","ALMA","LIBRARY"],"hidden":[],"almaRestaurant":"groep-t","favouriteDishes":[]}""")
        assertEquals(listOf(HomeSection.PHOTOS, HomeSection.ACTIVITIES, HomeSection.SHORTCUTS, HomeSection.EXAMS, HomeSection.TODAY), old.home.take(5))
        assertEquals(HomeSection.entries.size, old.home.size)
        val chosen = Settings(phoneCalendars = setOf(3, 12))
        assertEquals(chosen, Settings.read(chosen.write()))
    }

    @Test fun searchIgnoresAccentsAndOrder() {
        fun item(title: String, words: String = "") = Findable(title, "", words) {}
        val all = listOf(item("Beginselen van chemie"), item("Désiré Collen", "bib"), item("Chemie"), item("Labo", "chemie"))
        fun find(query: String) = Search.find(query, all).map { it.title }
        assertEquals(listOf("Chemie", "Beginselen van chemie", "Labo"), find("chemie"))
        assertEquals(listOf("Désiré Collen"), find("collen DESIRE"))
        assertEquals(listOf("Désiré Collen"), find("bib"))
        assertEquals(emptyList<String>(), find("  "))
    }

    @Test fun shippedSongsAreComplete() {
        val songs = Songs.read(File("src/main/assets/songs.json").readText())
        assertTrue(songs.size >= 50)
        songs.forEach { assertTrue(it.title, it.text.length > 100 && it.origin != null) }
        assertEquals(songs.size, songs.map { it.title }.toSet().size)
        assertEquals(songs, Songs.read(Songs.write(songs)))
    }
}
