package local.roamshare

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.location.Geocoder
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.widget.TextView
import android.widget.Toast
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.concurrent.thread

/** Turns a shared map location into Wahoo's own "send location to ELEMNT" link. */
class ShareActivity : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        setContentView(TextView(this).apply {
            text = "Finding destination…"
            setPadding(64, 64, 64, 64)
        })

        val shared = if (intent.action == Intent.ACTION_VIEW) intent.dataString
        else intent.getStringExtra(Intent.EXTRA_TEXT)
        thread {
            try {
                val destination = Resolver(::redirect, ::lookUp) { Log.i(TAG, it) }.resolve(shared)
                runOnUiThread { open(destination) }
            } catch (e: Failure) {
                runOnUiThread { fail(e.message) }
            } catch (e: Exception) {
                if (e !is IOException && e !is RuntimeException) throw e
                Log.w(TAG, "lookup failed: ${e.javaClass.simpleName}")
                runOnUiThread { fail("Lookup failed. Check the connection and try again.") }
            }
        }
    }

    private fun redirect(url: String): String? {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 8000
            connection.readTimeout = 8000
            if (connection.responseCode !in 300..399) return null
            return connection.getHeaderField("Location")?.let { URL(URL(url), it).toString() }
        } finally {
            connection.disconnect()
        }
    }

    @Suppress("DEPRECATION")
    private fun lookUp(name: String): List<Destination> =
        Geocoder(this, Locale.getDefault()).getFromLocationName(name, 5).orEmpty()
            .map { Destination(Point(it.latitude, it.longitude), it.getAddressLine(0)) }

    private fun open(destination: Destination) {
        destination.label?.let { Toast.makeText(this, it, Toast.LENGTH_LONG).show() }
        try {
            startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(MapLink.wahooUri(destination.point)))
                    .setPackage("com.wahoofitness.fitness")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            finish()
        } catch (e: ActivityNotFoundException) {
            fail("The Wahoo app is not installed")
        }
    }

    private fun fail(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        finish()
    }

    private companion object {
        const val TAG = "RoamShare"
    }
}
