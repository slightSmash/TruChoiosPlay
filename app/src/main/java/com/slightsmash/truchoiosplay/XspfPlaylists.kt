/*
Copyright (C) 2026  slightSmash

This program is free software: you can redistribute it and/or modify
it under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or
(at your option) any later version.

This program is distributed in the hope that it will be useful,
but WITHOUT ANY WARRANTY; without even the implied warranty of
MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
GNU General Public License for more details.

You should have received a copy of the GNU General Public License
along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package com.slightsmash.truchoiosplay

import android.net.Uri
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.File

/** One playlist file. `tracks` are absolute file paths. */
data class PlaylistInfo(val file: File, val title: String, val tracks: List<String>)

/**
 * Reads/writes XSPF playlist files in the shared playlists folder.
 * C++ reads/writes the SAME files (core/XspfFile.h), so keep both in sync if you
 * change the format. Only title + track locations are kept when a file is rewritten.
 */
object XspfPlaylists {
    const val EXTENSION = "xspf"

    fun list(dir: File): List<PlaylistInfo> {
        val files = dir.listFiles() ?: return emptyList()
        return files
            .filter { it.isFile && it.extension.equals(EXTENSION, ignoreCase = true) }
            .mapNotNull { read(it) }
            .sortedBy { it.title.lowercase() }
    }

    fun read(file: File): PlaylistInfo? = try {
        file.inputStream().use { input ->
            val parser = Xml.newPullParser()
            parser.setInput(input, null)
            var title = ""
            val tracks = mutableListOf<String>()
            var inTrack = false
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG) {
                    when (parser.name) {
                        "track" -> inTrack = true
                        "title" -> {
                            val text = parser.nextText()
                            if (!inTrack && title.isEmpty()) title = text.trim()
                        }
                        "location" -> {
                            val path = locationToPath(parser.nextText().trim())
                            if (inTrack && path != null) tracks += path
                        }
                    }
                } else if (event == XmlPullParser.END_TAG && parser.name == "track") {
                    inTrack = false
                }
                event = parser.next()
            }
            PlaylistInfo(file, title.ifBlank { file.nameWithoutExtension }, tracks)
        }
    } catch (e: Exception) {
        null
    }

    /** Writes the whole file (temp file + rename). Returns false on failure. */
    fun write(file: File, title: String, tracks: List<String>): Boolean = try {
        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        sb.append("<playlist version=\"1\" xmlns=\"http://xspf.org/ns/0/\">\n")
        sb.append("  <title>").append(escape(title)).append("</title>\n")
        sb.append("  <trackList>\n")
        for (path in tracks) {
            sb.append("    <track>\n")
            sb.append("      <location>").append(escape(pathToLocation(path))).append("</location>\n")
            sb.append("      <title>").append(escape(File(path).nameWithoutExtension)).append("</title>\n")
            sb.append("    </track>\n")
        }
        sb.append("  </trackList>\n</playlist>\n")

        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(sb.toString(), Charsets.UTF_8)
        if (!tmp.renameTo(file)) {
            file.writeText(sb.toString(), Charsets.UTF_8)
            tmp.delete()
        }
        true
    } catch (e: Exception) {
        false
    }

    /** Creates a new empty playlist file with a unique name. */
    fun create(dir: File, title: String): File? {
        dir.mkdirs()
        val base = title.trim()
            .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_")
            .take(80)
            .ifBlank { "playlist" }
        var file = File(dir, "$base.$EXTENSION")
        var n = 2
        while (file.exists()) {
            file = File(dir, "$base ($n).$EXTENSION")
            n++
        }
        return if (write(file, title.trim(), emptyList())) file else null
    }

    // ---- helpers ----
    fun pathToLocation(path: String): String = Uri.fromFile(File(path)).toString()

    fun locationToPath(location: String): String? = when {
        location.startsWith("file:") -> Uri.parse(location).path
        location.startsWith("/") -> location
        else -> null
    }

    private fun escape(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
