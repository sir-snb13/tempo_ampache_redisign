package com.cappielloantonio.tempo.model

import android.os.Parcelable
import androidx.annotation.Keep
import androidx.annotation.Nullable
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.cappielloantonio.tempo.ampache.ServerType
import kotlinx.parcelize.Parcelize

@Keep
@Parcelize
@Entity(tableName = "server")
data class Server @JvmOverloads constructor(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val serverId: String,

    @ColumnInfo(name = "server_name")
    val serverName: String,

    @ColumnInfo(name = "username")
    val username: String,

    @ColumnInfo(name = "password")
    val password: String,

    @ColumnInfo(name = "address")
    val address: String,

    @ColumnInfo(name = "local_address")
    val localAddress: String?,

    @ColumnInfo(name = "timestamp")
    val timestamp: Long,

    @ColumnInfo(name = "low_security", defaultValue = "false")
    val isLowSecurity: Boolean,

    @ColumnInfo(name = "server_type", defaultValue = "'SUBSONIC'")
    val serverType: String = ServerType.SUBSONIC.name
) : Parcelable {
    fun isAmpache(): Boolean = ServerType.fromString(serverType) == ServerType.AMPACHE
}