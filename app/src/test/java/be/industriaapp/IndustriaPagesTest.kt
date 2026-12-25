package be.industriaapp

import be.industriaapp.data.IndustriaPages
import be.industriaapp.data.PageBlock
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class IndustriaPagesTest {
    @Test fun `reads a page in order`() {
        val page = IndustriaPages.parse(javaClass.getResource("/industria-page.json")!!.readText())!!
        assertEquals("PAL – Example", page.title)
        assertEquals(
            listOf(
                PageBlock.Paragraph("Example of a page with <strong>text</strong>."),
                PageBlock.Action("Email us", "mailto:someone@example.com"),
                PageBlock.Action("Become a tutor", "https://industria.be/en/pal-tutor/"),
                PageBlock.Heading("Studying together", large = true),
            ),
            page.blocks.take(4),
        )
        val person = page.blocks.filterIsInstance<PageBlock.Group>().single { it.person }
        assertEquals(PageBlock.Picture("https://industria.be/wp-content/uploads/a.jpg", "Example", 1.5f), person.blocks.first())
        assertEquals(PageBlock.Foldout("Is it free?", listOf(PageBlock.Paragraph("Yes, always."))), page.blocks.last())
    }

    @Test fun `knows which links are pages`() {
        assertEquals("pal-tutor", IndustriaPages.slug("https://industria.be/en/pal-tutor/"))
        for (other in listOf(
            "https://industria.be/", "https://industria.be/en/", "https://industria.be/en/activities/", "https://kd.industria.be/modules/", "mailto:info@industria.be",
            "https://industria.be/wp-content/uploads/a.pdf", "https://example.com/en/pal-tutor/",
        )) assertEquals(null, IndustriaPages.slug(other))
    }

    @Test fun `reads every page the app links to`() = runBlocking {
        assumeTrue(System.getenv("LIVE_SITE") == "1")
        val pages = IndustriaPages(Files.createTempDirectory("pages").toFile())
        val slugs = listOf(
            "industrias-coursebook-service-en", "secondhand-book-sale", "peer-assisted-learning", "education",
            "industria-supports-students-facing-financial-challenges", "recup-en", "ski-en", "sport-en", "ontspanning-en",
            "media-en", "t-magazine-en", "first-year-working", "international-en", "praesidium-en", "recruitment-en", "elections", "faq-en",
        )
        for (slug in slugs) {
            val page = pages.page(slug)
            println("PAGE $slug: ${page.title}: ${page.blocks}")
            assertTrue(slug, page.blocks.size > 3)
        }
    }
}
