package com.cappielloantonio.tempo.model

import androidx.annotation.Keep
import androidx.media3.common.MediaItem
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.cappielloantonio.tempo.subsonic.models.Child
import com.cappielloantonio.tempo.util.Preferences
import kotlinx.parcelize.Parcelize
import java.util.*

@Keep
@Parcelize
@Entity(tableName = "chronology")
class Chronology(@PrimaryKey override val id: String) : Child(id) {
    @ColumnInfo(name = "timestamp")
    var timestamp: Long = System.currentTimeMillis()

    @ColumnInfo(name = "server")
    var server: String? = null

    constructor(mediaItem: MediaItem) : this(mediaItem.mediaMetadata.extras?.getString("id") ?: mediaItem.mediaId) {
        val extras = mediaItem.mediaMetadata.extras
        parentId = extras?.getString("parentId")
        isDir = extras?.getBoolean("isDir") ?: false
        title = extras?.getString("title") ?: mediaItem.mediaMetadata.title?.toString()
        album = extras?.getString("album") ?: mediaItem.mediaMetadata.albumTitle?.toString()
        artist = extras?.getString("artist") ?: mediaItem.mediaMetadata.artist?.toString()
        track = extras?.getInt("track") ?: 0
        year = extras?.getInt("year") ?: 0
        genre = extras?.getString("genre")
        coverArtId = extras?.getString("coverArtId")
        size = extras?.getLong("size") ?: 0L
        contentType = extras?.getString("contentType")
        suffix = extras?.getString("suffix")
        transcodedContentType = extras?.getString("transcodedContentType")
        transcodedSuffix = extras?.getString("transcodedSuffix")
        duration = extras?.getInt("duration") ?: 0
        bitrate = extras?.getInt("bitrate") ?: 0
        path = extras?.getString("path")
        isVideo = extras?.getBoolean("isVideo") ?: false
        userRating = extras?.getInt("userRating") ?: 0
        averageRating = extras?.getDouble("averageRating") ?: 0.0
        playCount = extras?.getLong("playCount") ?: 0L
        discNumber = extras?.getInt("discNumber") ?: 0
        val createdMs = extras?.getLong("created", 0L) ?: 0L
        created = if (createdMs > 0L) Date(createdMs) else null
        val starredMs = extras?.getLong("starred", 0L) ?: 0L
        starred = if (starredMs > 0L) Date(starredMs) else null
        albumId = extras?.getString("albumId")
        artistId = extras?.getString("artistId")
        type = extras?.getString("type")
        bookmarkPosition = extras?.getLong("bookmarkPosition") ?: 0L
        originalWidth = extras?.getInt("originalWidth") ?: 0
        originalHeight = extras?.getInt("originalHeight") ?: 0
        server = Preferences.getServerId()
        timestamp = Date().time
    }
}