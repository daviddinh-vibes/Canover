/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.data

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.content.edit
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** A user-defined shortcut tile on the Canover Flex New Tab start page. */
@Serializable
data class FlexNewTabShortcut(
    val id: String,
    val name: String,
    val url: String,
    val icon: String = "",
)

@Serializable
enum class FlexWallpaperType {
    NONE,
    LOCAL_FILE,
    WEB_URL,
}

@Serializable
enum class FlexWallpaperFitMode {
    CROP,
    FIT,
}

/** Persistent wallpaper configuration for the Canover Flex New Tab start page. */
@Serializable
data class FlexNewTabWallpaper(
    val type: FlexWallpaperType = FlexWallpaperType.NONE,
    val value: String = "",
    val zoom: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val fitMode: FlexWallpaperFitMode = FlexWallpaperFitMode.CROP,
    val updatedAtMs: Long = 0L,
) {
    val isSet: Boolean
        get() = type != FlexWallpaperType.NONE && value.isNotBlank()

    fun sanitized(): FlexNewTabWallpaper = copy(
        zoom = if (zoom.isFinite()) zoom.coerceIn(MIN_WALLPAPER_ZOOM, MAX_WALLPAPER_ZOOM) else 1f,
        offsetX = if (offsetX.isFinite()) offsetX.coerceIn(-1f, 1f) else 0f,
        offsetY = if (offsetY.isFinite()) offsetY.coerceIn(-1f, 1f) else 0f,
    )

    companion object {
        const val MIN_WALLPAPER_ZOOM = 0.5f
        const val MAX_WALLPAPER_ZOOM = 4.0f
    }
}

/**
 * Persistent storage for Canover Flex New Tab shortcuts and wallpaper (local photo or web URL).
 */
class FlexNewTabStore(
    private val prefs: SharedPreferences,
    private val filesDir: File? = null,
) {
    constructor(context: Context) : this(
        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
        filesDir = context.applicationContext.filesDir,
    )

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun getShortcuts(): List<FlexNewTabShortcut> {
        val raw = prefs.getString(KEY_SHORTCUTS, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<FlexNewTabShortcut>>(raw) }.getOrDefault(emptyList())
    }

    fun addShortcut(name: String, rawUrl: String, icon: String = ""): FlexNewTabShortcut {
        val cleanUrl = normalizeAddress(rawUrl)
        val cleanName = name.trim().ifEmpty { deriveNameFromUrl(cleanUrl) }
        val shortcut = FlexNewTabShortcut(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            url = cleanUrl,
            icon = icon.trim(),
        )
        val updated = getShortcuts() + shortcut
        prefs.edit { putString(KEY_SHORTCUTS, json.encodeToString(updated)) }
        return shortcut
    }

    fun deleteShortcut(id: String) {
        val current = getShortcuts()
        current.firstOrNull { it.id == id }?.icon?.let { iconPath ->
            if (iconPath.startsWith("/")) {
                runCatching { File(iconPath).delete() }
            }
        }
        val updated = current.filterNot { it.id == id }
        prefs.edit { putString(KEY_SHORTCUTS, json.encodeToString(updated)) }
    }

    /**
     * Copies a user-uploaded shortcut icon image [uri] into app-internal storage so it stays
     * readable across restarts. Returns the saved absolute file path, or null on failure.
     */
    fun saveShortcutIconFromUri(context: Context, uri: Uri): String? {
        val targetDir = filesDir ?: context.applicationContext.filesDir
        val destFile = File(targetDir, "flex_shortcut_icon_${UUID.randomUUID()}.img")
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return null
            destFile.absolutePath
        }.getOrNull()
    }

    fun getWallpaper(): FlexNewTabWallpaper {
        val raw = prefs.getString(KEY_WALLPAPER, null) ?: return FlexNewTabWallpaper()
        return runCatching { json.decodeFromString<FlexNewTabWallpaper>(raw).sanitized() }
            .getOrDefault(FlexNewTabWallpaper())
    }

    fun setWebWallpaper(
        rawUrl: String,
        zoom: Float = 1f,
        offsetX: Float = 0f,
        offsetY: Float = 0f,
        fitMode: FlexWallpaperFitMode = FlexWallpaperFitMode.CROP,
    ): FlexNewTabWallpaper {
        val cleanUrl = normalizeAddress(rawUrl)
        val wp = FlexNewTabWallpaper(
            type = FlexWallpaperType.WEB_URL,
            value = cleanUrl,
            zoom = zoom,
            offsetX = offsetX,
            offsetY = offsetY,
            fitMode = fitMode,
            updatedAtMs = System.currentTimeMillis(),
        ).sanitized()
        prefs.edit { putString(KEY_WALLPAPER, json.encodeToString(wp)) }
        return wp
    }

    fun setLocalWallpaperPath(
        path: String,
        zoom: Float = 1f,
        offsetX: Float = 0f,
        offsetY: Float = 0f,
        fitMode: FlexWallpaperFitMode = FlexWallpaperFitMode.CROP,
    ): FlexNewTabWallpaper {
        val wp = FlexNewTabWallpaper(
            type = FlexWallpaperType.LOCAL_FILE,
            value = path,
            zoom = zoom,
            offsetX = offsetX,
            offsetY = offsetY,
            fitMode = fitMode,
            updatedAtMs = System.currentTimeMillis(),
        ).sanitized()
        prefs.edit { putString(KEY_WALLPAPER, json.encodeToString(wp)) }
        return wp
    }

    fun updateWallpaperFraming(
        zoom: Float,
        offsetX: Float,
        offsetY: Float,
        fitMode: FlexWallpaperFitMode,
    ): FlexNewTabWallpaper {
        val current = getWallpaper()
        if (!current.isSet) return current
        val updated = current.copy(
            zoom = zoom,
            offsetX = offsetX,
            offsetY = offsetY,
            fitMode = fitMode,
        ).sanitized()
        prefs.edit { putString(KEY_WALLPAPER, json.encodeToString(updated)) }
        return updated
    }

    /**
     * Copies a user-picked photo [uri] into app-internal storage so it remains readable across
     * restarts even after temporary SAF/picker URI grants expire.
     */
    fun savePhotoFromUri(context: Context, uri: Uri): FlexNewTabWallpaper? {
        val targetDir = filesDir ?: context.applicationContext.filesDir
        val destFile = File(targetDir, WALLPAPER_FILENAME)
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return null
            setLocalWallpaperPath(destFile.absolutePath)
        }.getOrNull()
    }

    fun clearWallpaper(): FlexNewTabWallpaper {
        filesDir?.let { dir ->
            runCatching { File(dir, WALLPAPER_FILENAME).delete() }
        }
        val cleared = FlexNewTabWallpaper()
        prefs.edit { putString(KEY_WALLPAPER, json.encodeToString(cleared)) }
        return cleared
    }

    companion object {
        const val PREFS_NAME = "canover_flex_newtab"
        private const val KEY_SHORTCUTS = "flex_newtab_shortcuts_json"
        private const val KEY_WALLPAPER = "flex_newtab_wallpaper_json"
        private const val WALLPAPER_FILENAME = "flex_newtab_wallpaper.img"

        private val EXPLICIT_SCHEME_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://.*")
        private val LOCALHOST_REGEX = Regex("^localhost(:\\d+)?(/.*)?$", RegexOption.IGNORE_CASE)
        private val IPV4_REGEX = Regex("^(\\d{1,3}\\.){3}\\d{1,3}(:\\d+)?(/.*)?$")
        private val IPV6_REGEX = Regex("^\\[[0-9a-fA-F:]+\\](:\\d+)?(/.*)?$")
        private val LOCAL_TLD_REGEX = Regex("^[a-zA-Z0-9-]+\\.(local|lan|home|internal)(:\\d+)?(/.*)?$", RegexOption.IGNORE_CASE)
        private val faviconCache = ConcurrentHashMap<String, Bitmap>()
        private val webWallpaperCache = ConcurrentHashMap<String, Bitmap>()
        private const val BROWSER_USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64; rv:136.0) Gecko/20100101 Firefox/136.0"
        private const val MAX_WALLPAPER_BYTES = 20 * 1024 * 1024
        private const val MAX_WALLPAPER_DIMENSION = 2048

        /**
         * Safely decodes and downsamples a local wallpaper file so large camera photos never
         * exceed Android's GPU bitmap draw limit.
         */
        fun loadLocalWallpaperBitmap(path: String): Bitmap? = runCatching {
            val file = File(path)
            if (!file.exists()) return@runCatching null
            val bytes = file.readBytes()
            decodeSampledBitmap(bytes, MAX_WALLPAPER_DIMENSION)
        }.getOrNull()

        /**
         * Fetches and safely downsamples a web wallpaper image (following HTTP/HTTPS redirects,
         * sending a real browser User-Agent so CDNs/Unsplash/Wikimedia don't return 403, and
         * falling back to `og:image` / `twitter:image` if the user pasted an HTML page URL).
         */
        fun loadWebWallpaperBitmap(rawUrl: String): Bitmap? {
            val normalized = normalizeAddress(rawUrl)
            if (normalized.isBlank()) return null
            webWallpaperCache[normalized]?.let { return it }

            val downloaded = fetchBytesWithRedirects(normalized) ?: return null
            val (bytes, contentType, finalUrl) = downloaded
            val imageBytes = if (contentType.startsWith("text/html", ignoreCase = true)) {
                val html = String(bytes, Charsets.UTF_8)
                val ogUrl = extractMetaImageUrl(html, finalUrl) ?: return null
                fetchBytesWithRedirects(ogUrl)?.first ?: return null
            } else {
                bytes
            }

            val bmp = decodeSampledBitmap(imageBytes, MAX_WALLPAPER_DIMENSION) ?: return null
            webWallpaperCache[normalized] = bmp
            return bmp
        }

        private fun fetchBytesWithRedirects(
            startUrl: String,
            maxRedirects: Int = 5,
        ): Triple<ByteArray, String, String>? = runCatching {
            var currentUrl = startUrl
            for (hop in 0..maxRedirects) {
                val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 12000
                    instanceFollowRedirects = false
                    setRequestProperty("User-Agent", BROWSER_USER_AGENT)
                    setRequestProperty("Accept", "image/webp,image/apng,image/*,*/*;q=0.8")
                }
                try {
                    val code = conn.responseCode
                    if (code in listOf(301, 302, 303, 307, 308)) {
                        val location = conn.getHeaderField("Location") ?: return@runCatching null
                        currentUrl = URL(URL(currentUrl), location).toString()
                        continue
                    }
                    if (code !in 200..299) return@runCatching null
                    val contentType = conn.contentType.orEmpty()
                    val out = java.io.ByteArrayOutputStream()
                    conn.inputStream.use { input ->
                        val buf = ByteArray(16 * 1024)
                        var total = 0
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            total += read
                            if (total > MAX_WALLPAPER_BYTES) return@runCatching null
                            out.write(buf, 0, read)
                        }
                    }
                    return@runCatching Triple(out.toByteArray(), contentType, currentUrl)
                } finally {
                    conn.disconnect()
                }
            }
            null
        }.getOrNull()

        private fun extractMetaImageUrl(html: String, baseUrl: String): String? {
            val patterns = listOf(
                Regex("""<meta[^>]+property=["']og:image["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
                Regex("""<meta[^>]+content=["']([^"']+)["'][^>]+property=["']og:image["']""", RegexOption.IGNORE_CASE),
                Regex("""<meta[^>]+name=["']twitter:image["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
                Regex("""<meta[^>]+content=["']([^"']+)["'][^>]+name=["']twitter:image["']""", RegexOption.IGNORE_CASE),
            )
            for (regex in patterns) {
                val match = regex.find(html)?.groupValues?.getOrNull(1)?.trim()
                if (!match.isNullOrBlank()) {
                    return runCatching { URL(URL(baseUrl), match).toString() }.getOrNull()
                }
            }
            return null
        }

        private fun decodeSampledBitmap(bytes: ByteArray, maxDimension: Int): Bitmap? {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val width = bounds.outWidth
            val height = bounds.outHeight
            if (width <= 0 || height <= 0) return null

            var sampleSize = 1
            while (width / sampleSize > maxDimension || height / sampleSize > maxDimension) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
        }

        /** Returns the origin-based `/favicon.ico` URL for [siteUrl], or null if invalid. */
        fun faviconUrlFor(siteUrl: String): String? = runCatching {
            val uri = URI(normalizeAddress(siteUrl))
            val scheme = uri.scheme ?: return null
            val host = uri.host ?: return null
            val portPart = if (uri.port > 0) ":${uri.port}" else ""
            "$scheme://$host$portPart/favicon.ico"
        }.getOrNull()

        /**
         * Fetches a favicon bitmap for [siteUrl] (blocking — call on `Dispatchers.IO`):
         * 1. Checks in-memory cache.
         * 2. Tries `<origin>/favicon.ico` (works for both public and local/LAN servers).
         * 3. For public hosts, falls back to a high-res PNG favicon service.
         */
        fun loadFaviconBitmap(siteUrl: String): Bitmap? {
            val normalized = normalizeAddress(siteUrl)
            if (normalized.isBlank()) return null
            faviconCache[normalized]?.let { return it }

            val directFavicon = faviconUrlFor(normalized)
            if (directFavicon != null) {
                fetchBitmap(directFavicon)?.let { bmp ->
                    faviconCache[normalized] = bmp
                    return bmp
                }
            }

            val host = runCatching { URI(normalized).host.orEmpty() }.getOrDefault("")
            val isLocalHost = host.equals("localhost", ignoreCase = true) ||
                IPV4_REGEX.matches(host) ||
                host.endsWith(".local", ignoreCase = true) ||
                host.endsWith(".lan", ignoreCase = true) ||
                host.endsWith(".home", ignoreCase = true) ||
                host.endsWith(".internal", ignoreCase = true)

            if (!isLocalHost && host.isNotBlank()) {
                val origin = runCatching {
                    val uri = URI(normalized)
                    "${uri.scheme}://${uri.host}"
                }.getOrDefault(normalized)
                val fallbackUrl = "https://www.google.com/s2/favicons?sz=64&domain_url=${
                    URLEncoder.encode(origin, "UTF-8")
                }"
                fetchBitmap(fallbackUrl)?.let { bmp ->
                    faviconCache[normalized] = bmp
                    return bmp
                }
            }
            return null
        }

        private fun fetchBitmap(imageUrl: String): Bitmap? = runCatching {
            val conn = (URL(imageUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 3500
                readTimeout = 3500
                instanceFollowRedirects = true
            }
            try {
                if (conn.responseCode in 200..299) {
                    conn.inputStream.use { BitmapFactory.decodeStream(it) }
                } else {
                    null
                }
            } finally {
                conn.disconnect()
            }
        }.getOrNull()

        /**
         * Returns true if [raw] looks like a direct web or local network address
         * (including `localhost:3000`, `192.168.1.50:8855`, `[::1]:8080`, `nas.local:8080`, or `example.com`).
         */
        fun isDirectAddress(raw: String): Boolean {
            val trimmed = raw.trim()
            if (trimmed.isEmpty() || trimmed.contains(' ')) return false
            return EXPLICIT_SCHEME_REGEX.matches(trimmed) ||
                trimmed.startsWith("about:", ignoreCase = true) ||
                LOCALHOST_REGEX.matches(trimmed) ||
                IPV4_REGEX.matches(trimmed) ||
                IPV6_REGEX.matches(trimmed) ||
                LOCAL_TLD_REGEX.matches(trimmed) ||
                trimmed.contains('.')
        }

        /**
         * Normalizes a shortcut or direct address into a navigable URL.
         * Local/LAN hosts (`localhost:#`, IPv4 `192.168.x.x:8855`, IPv6 `[::1]:8080`, `.local`)
         * default to `http://`; public domains default to `https://`.
         */
        fun normalizeAddress(raw: String): String {
            val trimmed = raw.trim()
            return when {
                trimmed.isEmpty() -> ""
                EXPLICIT_SCHEME_REGEX.matches(trimmed) ||
                    trimmed.startsWith("about:", ignoreCase = true) -> trimmed
                LOCALHOST_REGEX.matches(trimmed) ||
                    IPV4_REGEX.matches(trimmed) ||
                    IPV6_REGEX.matches(trimmed) ||
                    LOCAL_TLD_REGEX.matches(trimmed) -> "http://$trimmed"
                else -> "https://$trimmed"
            }
        }

        private fun deriveNameFromUrl(url: String): String =
            url.removePrefix("https://")
                .removePrefix("http://")
                .substringBefore('/')
                .ifBlank { url }
    }
}
