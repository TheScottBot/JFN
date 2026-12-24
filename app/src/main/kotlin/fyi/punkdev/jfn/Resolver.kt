package fyi.punkdev.jfn

/** Could not find a destination; the message is shown to the rider. */
class Failure(override val message: String) : Exception(message)

/** A destination, with text to show the rider when it was looked up rather than given. */
data class Destination(val point: Point, val label: String? = null)

/**
 * Decides how shared text becomes a destination. The outside world comes in as functions:
 * [redirect] gives where a link points next, or null, and [lookUp] finds places by name.
 */
class Resolver(
    private val redirect: (String) -> String?,
    private val lookUp: (String) -> List<Destination>,
    private val log: (String) -> Unit = {},
) {
    fun resolve(text: String?): Destination {
        if (text == null) throw Failure("Nothing was shared")
        MapLink.exact(text)?.let { return found("shared coordinates", Destination(it)) }
        var url = (if (text.startsWith("geo:")) text else MapLink.firstUrl(text))
            ?: throw Failure("No map link in the shared text")

        for (hop in 1..MAX_HOPS) {
            if (!MapLink.isGoogle(url)) break
            url = MapLink.unwrapConsent(redirect(url) ?: break)
            MapLink.exact(url)?.let { return found("link coordinates", Destination(it)) }
            if (MapLink.placeName(url) != null) break
        }

        MapLink.placeName(url)?.let { bestMatch(it, MapLink.coarse(url)) }
            ?.let { return found("place name", it) }
        MapLink.viewport(url)
            ?.let { return found("map centre", Destination(it, "Approximate: centre of the shared map")) }
        throw Failure("Could not find that place's location")
    }

    /** Uses the link's coarse position to choose among matches and to reject wrong ones. */
    private fun bestMatch(name: String, near: Point?): Destination? {
        val matches = lookUp(name)
        val best = if (near == null) matches.firstOrNull()
        else matches.filter { near.metresTo(it.point) <= MAX_FROM_CELL_M }.minByOrNull { near.metresTo(it.point) }
        log("matches=${matches.size} accepted=${best != null}")
        return best
    }

    private fun found(how: String, destination: Destination): Destination {
        log("resolved by $how")
        return destination
    }

    companion object {
        const val MAX_HOPS = 5
        const val MAX_FROM_CELL_M = 30_000.0
    }
}
