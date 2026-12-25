package fyi.punkdev.jfn

import java.net.URL
import kotlin.math.abs
import org.junit.jupiter.api.Test

private fun at(s: String, lat: Double, lng: Double) {
    val p = MapLink.exact(s)
    check("$s -> $p", p != null && abs(p.lat - lat) < 1e-6 && abs(p.lng - lng) < 1e-6)
}

private fun none(s: String) = check("expected none: $s", MapLink.exact(s) == null)

class MapLinkTest {
    @Test
    fun `coordinates are read`() {
        at("geo:51.5,-0.12", 51.5, -0.12)
        at("geo:0,0?q=51.5,-0.12(Label)", 51.5, -0.12)
        at("51.5, -0.12", 51.5, -0.12)
        at("https://www.google.com/maps/search/?api=1&query=51.5%2C-0.12", 51.5, -0.12)
        at("https://www.google.com/maps/search/51.5,+-0.12?entry=tts", 51.5, -0.12)
        at("https://www.google.com/maps/dir/?api=1&origin=1,2&destination=51.5,-0.12", 51.5, -0.12)
        at("https://maps.apple.com/?ll=51.5,-0.12&q=Pin", 51.5, -0.12)
        // The pin wins over the viewport.
        at("https://www.google.com/maps/place/X/@50.1,1.1,17z/data=!3m1!4b1!8m2!3d51.5!4d-0.12", 51.5, -0.12)
        at("geo:-33.85,151.2?z=17", -33.85, 151.2)
        at("https://maps.google.com/?q=loc:51.5,-0.12", 51.5, -0.12)
        at("https://maps.apple.com/?coordinate=51.5,-0.12&name=Pin", 51.5, -0.12)
    }

    @Test
    fun `text without exact coordinates gives none`() {
        none("https://www.google.com/maps/place/X/@50.1,1.1,17z/")
        none("https://maps.app.goo.gl/VFGK2S")
        none("https://maps.google.com/?q=10+Downing+Street,+London")
        none("https://maps.google.com/?q=12,+34+High+Street")
        none("geo:0,0?q=Big+Ben")
        none("91.0, 10.0")
        none("")
        none("https://www.google.com/maps/dir/1,2,3/")
        none("geo:0,0")
        none("51.5, -190.0")
    }

    @Test
    fun `names, hosts and links`() {
        check("name", "Big Ben, London SW1A 0AA" == MapLink.placeName(
                "https://www.google.com/maps/place/Big+Ben,+London+SW1A+0AA/data=!4m2!3m1!1s0x1:0x2"))
        check("geo name", "Big Ben" == MapLink.placeName("geo:0,0?q=Big+Ben"))
        check("consent", "https://www.google.com/maps/place/A+B/data=x" == MapLink.unwrapConsent(
                "https://consent.google.com/ml?continue=https://www.google.com/maps/place/A%2BB/data%3Dx&gl=GB"))
        check("first url", MapLink.firstUrl("Big Ben https://maps.app.goo.gl/a b") == "https://maps.app.goo.gl/a")
        check("no url", MapLink.firstUrl("Big Ben") == null)
        check("viewport", MapLink.viewport("https://www.google.com/maps/@50.1,1.1,17z") == Point(50.1, 1.1))
        check("bad escape survives", MapLink.placeName("https://www.google.com/maps/place/100%/data=x") == "100%")
        check("no feature id", MapLink.coarse("https://www.google.com/maps/place/X") == null)
        check("google", MapLink.isGoogle("https://maps.app.goo.gl/a") && MapLink.isGoogle("https://www.google.co.uk/maps"))
        check("not google", !MapLink.isGoogle("https://google.com.evil.example/") && !MapLink.isGoogle("http://google.com/") &&
                !MapLink.isGoogle("https://evilgoogle.com/"))
        check("uri", "wahooapp://import_route_from_location/locationToElemnt?lat=-0.000010&lng=5.000000" ==
                MapLink.wahooUri(Point(-0.00001, 5.0)))
    }

    /** The only guard on what the app connects to, so every link it allows must really go to Google. */
    @Test
    fun `disguised links are not taken for Google`() {
        listOf(
            "https://google.com.evil.example/", "https://www.google.evil.com/", "https://google.co.evil/",
            "https://google.zip/", "https://google.ab.cd/", "https://evil-google.com/", "https://evilgoo.gl/",
            "https://google.com@evil.com/", "https://google.com:80@evil.com/", "https://a@evil.com@google.com/",
            "https://evil.com\\@google.com/", "https://evil.com#@google.com/", "https://evil.com?@google.com/",
            "https://evil.com%00.google.com/", "https://evil.com/https://google.com/",
            "https://127.0.0.1/", "https://[::1]/", "https:///google.com/", "http://google.com/",
        ).forEach { check("refuses $it", !MapLink.isGoogle(it)) }
        listOf(
            "https://google.com?@evil.com/", "https://google.com#@evil.com/", "https://evil.com:443@google.com/",
            "https://evil.com%2f@google.com/",
        ).forEach { check("$it goes to Google", MapLink.isGoogle(it) && URL(it).host == "google.com") }
    }

    @Test
    fun `coarse position is near the landmark`() {
        var c = MapLink.coarse("data=!1s0x487604c38c8cd1d9:0xb78f2474b9a45aa9")
        check("coarse", c!!.metresTo(Point(51.500729, -0.124625)) < 1000)
        c = MapLink.coarse("!1s0x89c25090129c363d:0x40c6a5770d25022b")
        check("coarse high bit", c!!.metresTo(Point(40.689249, -74.0445)) < 1000)
    }
}
