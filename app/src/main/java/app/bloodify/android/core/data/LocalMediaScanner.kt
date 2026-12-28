package app.bloodify.android.core.data

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import app.bloodify.android.core.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Scans device audio via MediaStore AND user-picked SAF folders for
 * MP3, AAC, ALAC/M4A, FLAC, WAV, OGG/Vorbis, and AIFF (Bloodify local-files parity).
 */
class LocalMediaScanner(private val context: Context) {

    private val supportedExtensions = setOf("mp3", "aac", "m4a", "alac", "flac", "wav", "ogg", "opus", "aiff", "aif")

    suspend fun scanAll(folderUris: List<String>): List<Track> = withContext(Dispatchers.IO) {
        val results = LinkedHashMap<String, Track>()
        scanMediaStore().forEach { results[it.uri] = it }
        folderUris.forEach { uriStr ->
            runCatching {
                val treeUri = Uri.parse(uriStr)
                val root = DocumentFile.fromTreeUri(context, treeUri)
                if (root != null && root.exists()) {
                    walkFolder(root, results)
                }
            }
        }
        results.values.toList().sortedBy { it.title.lowercase() }
    }

    private fun scanMediaStore(): List<Track> {
        val out = mutableListOf<Track>()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.ALBUM_ID
        )
        runCatching {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                "${MediaStore.Audio.Media.IS_MUSIC} != 0",
                null,
                "${MediaStore.Audio.Media.DATE_ADDED} DESC"
            )?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val addedCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val mimeCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val sizeCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val albumIdCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)

                while (c.moveToNext()) {
                    val id = c.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                    val albumId = c.getLong(albumIdCol)
                    val artUri = ContentUris.withAppendedId(
                        Uri.parse("content://media/external/audio/albumart"),
                        albumId
                    ).toString()
                    out.add(
                        Track(
                            id = "local_ms_$id",
                            uri = contentUri.toString(),
                            title = c.getString(titleCol) ?: "Unknown Track",
                            artist = c.getString(artistCol)?.takeIf { it != "<unknown>" } ?: "Local Artist",
                            album = c.getString(albumCol)?.takeIf { it != "<unknown>" } ?: "On This Device",
                            durationMs = c.getLong(durCol),
                            coverUri = artUri,
                            isLocal = true,
                            addedMs = c.getLong(addedCol) * 1000L,
                            mimeType = c.getString(mimeCol) ?: "",
                            fileSizeBytes = c.getLong(sizeCol)
                        )
                    )
                }
            }
        }
        return out
    }

    private fun walkFolder(dir: DocumentFile, results: MutableMap<String, Track>) {
        for (file in dir.listFiles()) {
            if (file.isDirectory) {
                walkFolder(file, results)
            } else if (file.isFile) {
                val name = file.name ?: continue
                val ext = name.substringAfterLast('.', "").lowercase()
                if (ext !in supportedExtensions) continue
                val uriStr = file.uri.toString()
                if (results.containsKey(uriStr)) continue

                var title = name.substringBeforeLast('.')
                var artist = "Local Artist"
                var album = dir.name ?: "Local Folder"
                var duration = 0L

                val mmr = MediaMetadataRetriever()
                runCatching {
                    mmr.setDataSource(context, file.uri)
                    mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }?.let { title = it }
                    mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() }?.let { artist = it }
                    mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.takeIf { it.isNotBlank() }?.let { album = it }
                    mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.let { duration = it }
                }
                runCatching { mmr.release() }

                results[uriStr] = Track(
                    id = "local_saf_${uriStr.hashCode()}",
                    uri = uriStr,
                    title = title,
                    artist = artist,
                    album = album,
                    durationMs = duration,
                    coverUri = "seed:$title",
                    isLocal = true,
                    addedMs = file.lastModified(),
                    mimeType = file.type ?: "audio/$ext",
                    fileSizeBytes = file.length()
                )
            }
        }
    }
}
