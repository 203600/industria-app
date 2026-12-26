package be.industriaapp.data

import org.json.JSONObject
import org.jsoup.nodes.Document
import java.text.Normalizer
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * The 3D cartoon figures of the praesidium. Each one is locked with the name of its owner, so the app only opens
 * the figure of the person who is logged in, and its files hold no readable names. This is no strong protection:
 * whoever knows a name can open that figure. avatars/seal.mjs makes the file; the iPhone app has the same in Figure.swift.
 */
object Figure {
    const val FILE = "figures/figures.json"
    const val VIEWER = "file:///android_asset/figures/index.html"

    /** How the figure of the person on this account [page] looks, for the viewer. Null for anyone without a figure. */
    fun of(page: Document, figures: String): String? {
        fun field(name: String) = page.selectFirst("input[name=profile-$name]")?.`val`().orEmpty()
        return open(field("first_name") + field("last_name"), figures)
    }

    fun open(name: String, figures: String): String? {
        val sealed = JSONObject(figures)
        // Accents, spaces and capitals don't matter.
        val key = Normalizer.normalize(name, Normalizer.Form.NFD).lowercase().filter { it in 'a'..'z' }
        if (key.isEmpty() || sealed.length() == 0) return null
        val secret = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(key.toCharArray(), "industria-figure".toByteArray(), 100_000, 48 * 8)).encoded
        val id = secret.take(16).joinToString("") { "%02x".format(it) }
        val look = sealed.optString(id).ifEmpty { return null }.let { Base64.getDecoder().decode(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(secret, 16, 32, "AES"), GCMParameterSpec(128, look, 0, 12))
        return JSONObject(String(cipher.doFinal(look, 12, look.size - 12))).toString()
    }
}
