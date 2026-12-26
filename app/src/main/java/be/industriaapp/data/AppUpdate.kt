package be.industriaapp.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** A version of the app that is newer than the one on this phone. */
data class AppUpdate(val build: Int, val version: String) {
    companion object {
        /** Changes with each release, together with the files in downloads/. */
        private const val VERSIONS = "https://raw.githubusercontent.com/203600/industria-app/main/versions.json"
        const val PRIVACY = "https://github.com/203600/industria-app#is-it-safe"
        const val DOWNLOAD = "https://github.com/203600/industria-app/raw/main/downloads/Industria-Android.apk"

        /** The newest version in [json], or null when [installed] is that one or newer. */
        fun parse(json: String, installed: Int): AppUpdate? {
            val android = JSONObject(json).getJSONObject("android")
            return AppUpdate(android.getInt("build"), android.getString("version")).takeIf { it.build > installed }
        }

        suspend fun check(installed: Int): AppUpdate? = withContext(Dispatchers.IO) {
            val connection = URL(VERSIONS).openConnection() as HttpURLConnection
            connection.connectTimeout = 15_000
            connection.readTimeout = 15_000
            try {
                if (connection.responseCode != 200) throw IOException("HTTP ${connection.responseCode}")
                parse(connection.inputStream.bufferedReader().use { it.readText() }, installed)
            } finally {
                connection.disconnect()
            }
        }
    }
}
