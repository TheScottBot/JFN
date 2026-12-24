package fyi.punkdev.jfn

import java.io.IOException
import java.net.URLEncoder
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val SHORT = "https://maps.app.goo.gl/abc"
private const val CELL = "0x487604c38c8cd1d9:0xb78f2474b9a45aa9"
private const val PLACE = "https://www.google.com/maps/place/Big+Ben/data=!4m2!3m1!1s$CELL"
private val bigBen = Point(51.500729, -0.124625)

/** A pretend web and place finder that records what it was asked. */
private class World(val links: Map<String, String> = emptyMap(), val places: List<Destination> = emptyList()) {
    val visited = mutableListOf<String>()
    val searched = mutableListOf<String>()
    val logged = mutableListOf<String>()
    private val resolver = Resolver({ visited += it; links[it] }, { searched += it; places }, { logged += it })

    fun resolve(text: String?): Destination = resolver.resolve(text)
    fun failure(text: String?): String? = try {
        resolve(text)
        null
    } catch (e: Failure) {
        e.message
    }
}

fun check(what: String, ok: Boolean) = assertTrue(ok, what)

class ResolverTest {
    private val far = Destination(Point(40.0, -74.0), "wrong")
    private val nearby = Destination(Point(51.55, -0.12), "near")

    @Test
    fun `coordinates need no lookup and stay out of the log`() = World().run {
        check("point", resolve("51.5, -0.12") == Destination(Point(51.5, -0.12)))
        check("nothing was contacted", visited.isEmpty() && searched.isEmpty())
        check("log", logged.none { "51.5" in it })
    }

    @Test
    fun `text without a link is refused`() = World().run {
        check("null", failure(null) == "Nothing was shared")
        check("words", failure("hello there") == "No map link in the shared text")
    }

    @Test
    fun `only Google over https is contacted`() = World().run {
        check("other site", failure("https://example.com/x") != null)
        check("plain http", failure("http://maps.app.goo.gl/abc") != null)
        check("nothing visited", visited.isEmpty())
    }

    @Test
    fun `short link to coordinates`() = World(mapOf(SHORT to "https://www.google.com/maps/search/51.5,-0.12")).run {
        check("point", resolve("Pin $SHORT").point == Point(51.5, -0.12))
        check("no place search", searched.isEmpty())
    }

    @Test
    fun `short link to a named place`() =
        World(mapOf(SHORT to PLACE), listOf(Destination(bigBen, "Big Ben, London"))).run {
            check("destination", resolve(SHORT) == Destination(bigBen, "Big Ben, London"))
            check("searched by name", searched == listOf("Big Ben"))
            check("stops at the place, before consent", visited == listOf(SHORT))
        }

    @Test
    fun `consent page is unwrapped, never visited`() {
        val consent = "https://consent.google.com/ml?continue=" + URLEncoder.encode(PLACE, "UTF-8") + "&gl=GB"
        World(mapOf(SHORT to consent), listOf(Destination(bigBen))).run {
            check("point", resolve(SHORT).point == bigBen)
            check("name survives", searched == listOf("Big Ben"))
            check("not visited", visited.none { "consent" in it })
        }
    }

    @Test
    fun `nearest match wins`() =
        World(mapOf(SHORT to PLACE), listOf(far, nearby, Destination(bigBen, "right"))).run {
            check("label", resolve(SHORT).label == "right")
        }

    @Test
    fun `a match far from the link is rejected`() = World(mapOf(SHORT to PLACE), listOf(far)).run {
        check("message", failure(SHORT) == "Could not find that place's location")
    }

    @Test
    fun `first match is used when the link gives no position`() = World(places = listOf(far, nearby)).run {
        check("label", resolve("geo:0,0?q=Big+Ben").label == "wrong")
    }

    @Test
    fun `map centre is the last resort and says so`() = World().run {
        val shown = resolve("https://www.google.com/maps/place/X/@50.1,1.1,17z")
        check("shown", shown.point == Point(50.1, 1.1) && "Approximate" in shown.label!!)
    }

    @Test
    fun `redirect loop ends`() = World(mapOf(SHORT to SHORT)).run {
        check("failed", failure(SHORT) != null)
        check("hops", visited.size == Resolver.MAX_HOPS)
    }

    @Test
    fun `network errors reach the caller`() {
        val offline = Resolver({ throw IOException() }, { emptyList() })
        check("thrown", try { offline.resolve(SHORT); false } catch (e: IOException) { true })
    }
}
