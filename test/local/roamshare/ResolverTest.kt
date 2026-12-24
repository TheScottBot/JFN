package local.roamshare

import java.io.IOException
import java.net.URLEncoder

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

fun resolverTests() {
    World().run {
        check("coordinates need no lookup", resolve("51.5, -0.12") == Destination(Point(51.5, -0.12)))
        check("nothing was contacted", visited.isEmpty() && searched.isEmpty())
        check("coordinates stay out of the log", logged.none { "51.5" in it })
    }
    World().run {
        check("null share", failure(null) == "Nothing was shared")
        check("no link", failure("hello there") == "No map link in the shared text")
        check("other sites are never contacted", failure("https://example.com/x") != null && visited.isEmpty())
        check("plain http is never contacted", failure("http://maps.app.goo.gl/abc") != null && visited.isEmpty())
    }
    World(mapOf(SHORT to "https://www.google.com/maps/search/51.5,-0.12")).run {
        check("short link to coordinates", resolve("Pin $SHORT").point == Point(51.5, -0.12))
        check("no place search", searched.isEmpty())
    }
    World(mapOf(SHORT to PLACE), listOf(Destination(bigBen, "Big Ben, London"))).run {
        check("short link to a place", resolve(SHORT) == Destination(bigBen, "Big Ben, London"))
        check("searched by name", searched == listOf("Big Ben"))
        check("stops at the place, before consent", visited == listOf(SHORT))
    }
    val consent = "https://consent.google.com/ml?continue=" + URLEncoder.encode(PLACE, "UTF-8") + "&gl=GB"
    World(mapOf(SHORT to consent), listOf(Destination(bigBen))).run {
        check("consent page is unwrapped", resolve(SHORT).point == bigBen)
        check("name survives the consent page", searched == listOf("Big Ben"))
        check("consent page is not visited", visited.none { "consent" in it })
    }
    val far = Destination(Point(40.0, -74.0), "wrong")
    val nearby = Destination(Point(51.55, -0.12), "near")
    World(mapOf(SHORT to PLACE), listOf(far, nearby, Destination(bigBen, "right"))).run {
        check("nearest match wins", resolve(SHORT).label == "right")
    }
    World(mapOf(SHORT to PLACE), listOf(far)).run {
        check("a match far from the link is rejected", failure(SHORT) == "Could not find that place's location")
    }
    World(places = listOf(far, nearby)).run {
        check("first match without a position", resolve("geo:0,0?q=Big+Ben").label == "wrong")
    }
    World().run {
        val shown = resolve("https://www.google.com/maps/place/X/@50.1,1.1,17z")
        check("map centre is the last resort", shown.point == Point(50.1, 1.1) && "Approximate" in shown.label!!)
    }
    World(mapOf(SHORT to SHORT)).run {
        check("redirect loop ends", failure(SHORT) != null && visited.size == Resolver.MAX_HOPS)
    }
    val offline = Resolver({ throw IOException() }, { emptyList() })
    check("network errors reach the caller", try { offline.resolve(SHORT); false } catch (e: IOException) { true })
}
