package com.fusionlab.fusionmusic.ui.navigation

import android.net.Uri
import androidx.compose.ui.graphics.vector.ImageVector
import com.fusionlab.fusionmusic.R
import com.fusionlab.fusionmusic.ui.icons.FusionIcons

enum class TopDestination(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector,
    val selectedIcon: ImageVector
) {
    DISCOVER("discover", R.string.nav_discover, FusionIcons.Explore, FusionIcons.ExploreFill),
    ROAM("roam", R.string.nav_roam, FusionIcons.Radio, FusionIcons.RadioFill),
    SEARCH("search", R.string.nav_search, FusionIcons.Search, FusionIcons.SearchFill),
    LIBRARY("library", R.string.nav_library, FusionIcons.LibraryMusic, FusionIcons.LibraryMusicFill),
    DOWNLOADS("downloads", R.string.nav_downloads, FusionIcons.Download, FusionIcons.DownloadFill)
}

object Routes {
    const val NOW_PLAYING = "now_playing"
    const val SETTINGS = "settings"
    const val LOGIN = "login"
    const val WEB_LOGIN = "web_login"
    const val DESKTOP_SCAN = "desktop_scan"
    const val LOCAL = "local"
    const val PLAYLIST_DETAIL = "playlist/{playlistId}"
    const val ARTIST_DETAIL = "artist/{artistId}?name={name}"
    const val ALBUM_DETAIL = "album/{albumId}?name={name}&artist={artist}"
    const val WIKI = "wiki"
    const val LEGAL_TERMS = "legal/terms"
    const val LEGAL_PRIVACY = "legal/privacy"

    fun playlist(playlistId: String): String = "playlist/" + Uri.encode(playlistId)

    fun artist(artistId: String, name: String): String {
        return "artist/" + Uri.encode(artistId.ifBlank { EMPTY_ID }) + "?name=" + Uri.encode(name)
    }

    fun album(albumId: String, name: String, artist: String): String {
        return "album/" + Uri.encode(albumId.ifBlank { EMPTY_ID }) +
            "?name=" + Uri.encode(name) + "&artist=" + Uri.encode(artist)
    }

    const val EMPTY_ID = "_"
}
