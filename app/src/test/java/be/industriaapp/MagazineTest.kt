package be.industriaapp

import be.industriaapp.data.Album
import be.industriaapp.data.Albums
import be.industriaapp.data.IndustriaPages
import be.industriaapp.data.Issue
import be.industriaapp.data.Magazine
import be.industriaapp.data.Photo
import be.industriaapp.data.PictureCard
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

const val MAGAZINE_PAGE = """[{"title":{"rendered":"T-magazine"},"link":"https://industria.be/en/t-magazine-en/","content":{"rendered":"<h1>T-magazine</h1><p>Example</p><div class=\"fp-albums\"><div class=\"fp-album\"><figure><a href=\"https://industria.be/a.jpg\"><img src=\"https://industria.be/a.jpg\" alt=\"\"></a></figure><h3>Week 3 &amp; 4</h3><p class=\"fp-album-more\"><a href=\"https://industria.be/a.pdf\">Read edition →</a></p></div><div class=\"fp-album\"><figure><img src=\"https://industria.be/b.jpg\" alt=\"\"></figure><h3>Week 1 &amp; 2</h3><p><a href=\"https://industria.be/b.pdf\">Read edition →</a></p></div></div><div class=\"fp-card\"><h3>Write with us</h3><p>Example</p></div>"}}]"""

const val MEDIA_PAGE = """[{"title":{"rendered":"Media"},"link":"https://industria.be/en/media-en/","content":{"rendered":"<h1>Media</h1><div class=\"fp-albums\"><div class=\"fp-album\"><figure><img src=\"https://industria.be/c.jpg\" alt=\"\"></figure><h3>Example party</h3><p class=\"fp-album-date\">30 October 2026</p><p><a href=\"https://media.industria.be/example/\">View album →</a></p></div><div class=\"fp-album\"><figure><img src=\"https://industria.be/d.jpg\" alt=\"\"></figure><h3>Example trip</h3><p>7 October 2026</p><p><a href=\"https://media.industria.be/trip/\">View album →</a></p></div><div class=\"fp-album\"><figure><img src=\"https://industria.be/e.jpg\" alt=\"\"></figure><h3>Film</h3><p>Aftermovie</p><p><a href=\"https://www.youtube.com/watch?v=1\">Watch →</a></p></div></div>"}}]"""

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

    @Test fun readsTheAlbums() = assertEquals(
        listOf(
            PictureCard("Example party", "https://industria.be/c.jpg", "https://media.industria.be/example/", "30 October 2026"),
            PictureCard("Example trip", "https://industria.be/d.jpg", "https://media.industria.be/trip/", "7 October 2026"),
        ),
        Albums.on(IndustriaPages.parse(MEDIA_PAGE)!!),
    )

    @Test fun readsAnAlbum() {
        assertEquals(
            Album.Info("Example party", "12", "example2026", listOf("highlights", "bar")),
            Album.parse("""<h1 class="cover">Example party</h1><script>init({'collectionId':12,'collectionUrlKey':'example2026','allGalleries':[{'rank':0,'slug':'highlights'},{'rank':1,'slug':'bar'}],'a':[{'slug':'no'}]})</script>"""),
        )
        assertEquals(null, Album.parse("<h1>Password</h1>"))
        assertEquals(
            listOf(Photo("https://images.example/a-medium.jpg", "https://images.example/a-xxlarge.jpg")) to false,
            Album.photos("""{"status":"success","content":"[{\"pathMedium\":\"\/\/images.example\/a-medium.jpg\",\"pathXxlarge\":\"\/\/images.example\/a-xxlarge.jpg\"}]","isLastPage":false}"""),
        )
    }

    @Test fun readsARealAlbum() = runBlocking {
        assumeTrue(System.getenv("LIVE_SITE") != null)
        val album = Album("https://media.industria.be/goldents2025/")
        val parts = generateSequence { runBlocking { album.next() }.takeIf { it.photos.isNotEmpty() } }.toList()
        println("LIVE album ${parts.map { it.photos.size }} ${parts.first().title} ${parts.first().photos.first()}")
        assertEquals(21, parts.flatMap { it.photos }.distinct().size)
    }

    @Test fun readsTheRealAlbums() = runBlocking {
        assumeTrue(System.getenv("LIVE_SITE") != null)
        for (slug in listOf("media", "media-en")) {
            val albums = Albums.on(IndustriaPages(Files.createTempDirectory("albums").toFile()).page(slug))
            println("LIVE $slug $albums")
            assertTrue(albums.size >= 5 && albums.all { it.text != null })
        }
    }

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
