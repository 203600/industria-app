package be.industriaapp

import be.industriaapp.data.IndustriaPages
import be.industriaapp.data.Issue
import be.industriaapp.data.Magazine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.file.Files

const val MAGAZINE_PAGE = """[{"title":{"rendered":"T-magazine"},"link":"https://industria.be/en/t-magazine-en/","content":{"rendered":"<h1>T-magazine</h1><p>Example</p><div class=\"fp-albums\"><div class=\"fp-album\"><figure><a href=\"https://industria.be/a.jpg\"><img src=\"https://industria.be/a.jpg\" alt=\"\"></a></figure><h3>Week 3 &amp; 4</h3><p class=\"fp-album-more\"><a href=\"https://industria.be/a.pdf\">Read edition →</a></p></div><div class=\"fp-album\"><figure><img src=\"https://industria.be/b.jpg\" alt=\"\"></figure><h3>Week 1 &amp; 2</h3><p><a href=\"https://industria.be/b.pdf\">Read edition →</a></p></div></div><div class=\"fp-card\"><h3>Write with us</h3><p>Example</p></div>"}}]"""

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MagazineTest {
    @Test fun readsTheIssues() = assertEquals(
        listOf(
            Issue("Week 3 & 4", "https://industria.be/a.jpg", "https://industria.be/a.pdf"),
            Issue("Week 1 & 2", "https://industria.be/b.jpg", "https://industria.be/b.pdf"),
        ),
        Magazine.issues(IndustriaPages.parse(MAGAZINE_PAGE)!!),
    )

    @Test fun readsTheRealIssues() = runBlocking {
        assumeTrue(System.getenv("LIVE_SITE") != null)
        val folder = Files.createTempDirectory("magazine").toFile()
        for (slug in listOf("t-magazine", "t-magazine-en")) {
            val issues = Magazine.issues(IndustriaPages(folder).page(slug))
            println("LIVE $slug ${issues.map { it.title }}")
            assertTrue(issues.size >= 5)
        }
        val newest = Magazine.issues(IndustriaPages(folder).page("t-magazine")).first()
        assertArrayEquals("%PDF".toByteArray(), Magazine.file(newest.pdf, folder).readBytes().copyOf(4))
    }
}
