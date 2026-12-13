package com.cappielloantonio.tempo.ampache

enum class ServerType {
    SUBSONIC,
    AMPACHE;

    companion object {
        @JvmStatic
        fun fromString(value: String?): ServerType {
            return if (value.equals(AMPACHE.name, ignoreCase = true)) {
                AMPACHE
            } else {
                SUBSONIC
            }
        }
    }
}
