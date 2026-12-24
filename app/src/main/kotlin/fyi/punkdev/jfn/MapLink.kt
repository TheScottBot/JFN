package fyi.punkdev.jfn

import java.net.URI
import java.net.URLDecoder
import java.util.Locale
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class Point(val lat: Double, val lng: Double) {
    fun metresTo(other: Point): Double {
        val from = Math.toRadians(lat)
        val to = Math.toRadians(other.lat)
        val h = sin((to - from) / 2).pow(2) +
            cos(from) * cos(to) * sin(Math.toRadians(other.lng - lng) / 2).pow(2)
        return 12_742_000 * asin(sqrt(h))
    }
}

/** Pure parsing of shared map text. No Android or network dependencies. */
object MapLink {
    private const val NUM = """(-?\d{1,3}(?:\.\d+)?)"""
    private const val SEP = """\s*,[\s+]*\+?"""
    private val url = Regex("""https?://\S+""")
    private val pin = Regex("!3d$NUM!4d$NUM")
    private val geo = Regex("^geo:$NUM,$NUM")
    private val param = Regex(
        """[?&](?:destination|daddr|query|q|coordinate|ll)=(?:loc:)?$NUM$SEP$NUM(?=[&#(\s]|$)"""
    )
    private val path = Regex("""/(?:search|place)/$NUM$SEP$NUM(?=[/?#]|$)""")
    private val plain = Regex("""^\s*$NUM\s*,\s*$NUM\s*$""")
    private val centre = Regex("/@$NUM,$NUM")
    private val place = Regex("/place/([^/?#]+)")
    private val nameParam = Regex("[?&](?:destination|daddr|query|q)=([^&#]+)")
    private val feature = Regex("0x([0-9a-f]{1,16})(?::|%3A)0x[0-9a-f]+", RegexOption.IGNORE_CASE)
    private val consentTarget = Regex("[?&]continue=([^&#]+)")
    private val googleHost = Regex("""(?:[a-z0-9-]+\.)*google\.(?:com|[a-z]{2}|com?\.[a-z]{2})""")

    fun firstUrl(text: String): String? = url.find(text)?.value

    /** Exact destination coordinates; never the map viewport. */
    fun exact(s: String): Point? {
        val decoded = if ("://" in s) decode(s, plusIsSpace = false) else s
        return pin.lastPoint(s)
            ?: geo.lastPoint(s)?.takeUnless { it.lat == 0.0 && it.lng == 0.0 }
            ?: param.lastPoint(decoded)
            ?: path.lastPoint(decoded)
            ?: plain.lastPoint(s)
    }

    /** Map centre from "/@lat,lng": only near the destination. */
    fun viewport(s: String): Point? = centre.lastPoint(s)

    fun placeName(url: String): String? =
        (place.find(url) ?: nameParam.find(url))?.let { decode(it.groupValues[1]).trim() }

    /** Coarse position (observed error up to a few km) from the S2 cell in a Google feature id. */
    fun coarse(url: String): Point? =
        feature.find(url)?.let { s2Centre(it.groupValues[1].toULong(16).toLong()) }

    /** Unwraps a consent.google page (its continue= parameter) without visiting it. */
    fun unwrapConsent(url: String): String {
        if (host(url)?.startsWith("consent.google.") != true) return url
        return consentTarget.find(url)?.let { decode(it.groupValues[1]) } ?: url
    }

    fun isGoogle(url: String): Boolean {
        val host = host(url) ?: return false
        return url.startsWith("https://") &&
            (host == "goo.gl" || host.endsWith(".goo.gl") || googleHost.matches(host))
    }

    fun wahooUri(p: Point): String = String.format(
        Locale.US, "wahooapp://import_route_from_location/locationToElemnt?lat=%.6f&lng=%.6f", p.lat, p.lng
    )

    private fun host(url: String): String? = try {
        URI.create(url.split('?', '#', limit = 2)[0]).host?.lowercase(Locale.ROOT)
    } catch (e: IllegalArgumentException) {
        null
    }

    private fun decode(s: String, plusIsSpace: Boolean = true): String = try {
        URLDecoder.decode(if (plusIsSpace) s else s.replace("+", "%2B"), "UTF-8")
    } catch (e: IllegalArgumentException) {
        s
    }

    private fun Regex.lastPoint(s: String): Point? = findAll(s)
        .map { Point(it.groupValues[1].toDouble(), it.groupValues[2].toDouble()) }
        .lastOrNull { abs(it.lat) <= 90 && abs(it.lng) <= 180 }

    private val posToIj = arrayOf(
        intArrayOf(0, 1, 3, 2), intArrayOf(0, 2, 3, 1), intArrayOf(3, 2, 0, 1), intArrayOf(3, 1, 0, 2)
    )
    private val posToOrient = intArrayOf(1, 0, 0, 3)

    private fun s2Centre(id: Long): Point? {
        val face = (id ushr 61).toInt()
        if (id == 0L || face > 5) return null
        val level = 30 - id.countTrailingZeroBits() / 2
        var orient = face and 1
        var i = 0L
        var j = 0L
        for (k in 0 until level) {
            val pos = (id ushr (59 - 2 * k)).toInt() and 3
            val ij = posToIj[orient][pos]
            i = (i shl 1) or (ij shr 1).toLong()
            j = (j shl 1) or (ij and 1).toLong()
            orient = orient xor posToOrient[pos]
        }
        val cells = (1L shl level).toDouble()
        val u = faceCoordinate((i + 0.5) / cells)
        val v = faceCoordinate((j + 0.5) / cells)
        val (x, y, z) = when (face) {
            0 -> Triple(1.0, u, v)
            1 -> Triple(-u, 1.0, v)
            2 -> Triple(-u, -v, 1.0)
            3 -> Triple(-1.0, -v, -u)
            4 -> Triple(v, -1.0, -u)
            else -> Triple(v, u, -1.0)
        }
        return Point(Math.toDegrees(atan2(z, hypot(x, y))), Math.toDegrees(atan2(y, x)))
    }

    private fun faceCoordinate(s: Double): Double =
        if (s >= 0.5) (4 * s * s - 1) / 3 else (1 - 4 * (1 - s) * (1 - s)) / 3
}
