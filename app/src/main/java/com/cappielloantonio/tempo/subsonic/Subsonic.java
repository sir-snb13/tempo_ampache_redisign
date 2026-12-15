package com.cappielloantonio.tempo.subsonic;

import com.cappielloantonio.tempo.ampache.AmpacheBackend;
import com.cappielloantonio.tempo.ampache.ServerType;
import com.cappielloantonio.tempo.subsonic.api.albumsonglist.AlbumSongListClient;
import com.cappielloantonio.tempo.subsonic.api.bookmarks.BookmarksClient;
import com.cappielloantonio.tempo.subsonic.api.browsing.BrowsingClient;
import com.cappielloantonio.tempo.subsonic.api.internetradio.InternetRadioClient;
import com.cappielloantonio.tempo.subsonic.api.mediaannotation.MediaAnnotationClient;
import com.cappielloantonio.tempo.subsonic.api.medialibraryscanning.MediaLibraryScanningClient;
import com.cappielloantonio.tempo.subsonic.api.mediaretrieval.MediaRetrievalClient;
import com.cappielloantonio.tempo.subsonic.api.open.OpenClient;
import com.cappielloantonio.tempo.subsonic.api.playlist.PlaylistClient;
import com.cappielloantonio.tempo.subsonic.api.podcast.PodcastClient;
import com.cappielloantonio.tempo.subsonic.api.searching.SearchingClient;
import com.cappielloantonio.tempo.subsonic.api.sharing.SharingClient;
import com.cappielloantonio.tempo.subsonic.api.system.SystemClient;
import com.cappielloantonio.tempo.subsonic.base.Version;

import java.util.HashMap;
import java.util.Map;

public class Subsonic {
    private static final Version API_MAX_VERSION = Version.of("1.15.0");

    private final Version apiVersion = API_MAX_VERSION;
    private final SubsonicPreferences preferences;

    private volatile SystemClient systemClient;
    private volatile BrowsingClient browsingClient;
    private volatile MediaRetrievalClient mediaRetrievalClient;
    private volatile PlaylistClient playlistClient;
    private volatile SearchingClient searchingClient;
    private volatile AlbumSongListClient albumSongListClient;
    private volatile MediaAnnotationClient mediaAnnotationClient;
    private volatile PodcastClient podcastClient;
    private volatile MediaLibraryScanningClient mediaLibraryScanningClient;
    private volatile BookmarksClient bookmarksClient;
    private volatile InternetRadioClient internetRadioClient;
    private volatile SharingClient sharingClient;
    private volatile OpenClient openClient;
    private volatile AmpacheBackend ampacheBackend;

    public Subsonic(SubsonicPreferences preferences) {
        this.preferences = preferences;
    }

    public boolean isAmpache() {
        return preferences.getServerType() == ServerType.AMPACHE;
    }

    public synchronized AmpacheBackend getAmpacheBackend() {
        if (ampacheBackend == null) {
            ampacheBackend = new AmpacheBackend(preferences);
        }
        return ampacheBackend;
    }

    public Version getApiVersion() {
        return apiVersion;
    }

    public synchronized SystemClient getSystemClient() {
        if (systemClient == null) {
            systemClient = new SystemClient(this);
        }
        return systemClient;
    }

    public synchronized BrowsingClient getBrowsingClient() {
        if (browsingClient == null) {
            browsingClient = new BrowsingClient(this);
        }
        return browsingClient;
    }

    public synchronized MediaRetrievalClient getMediaRetrievalClient() {
        if (mediaRetrievalClient == null) {
            mediaRetrievalClient = new MediaRetrievalClient(this);
        }
        return mediaRetrievalClient;
    }

    public synchronized PlaylistClient getPlaylistClient() {
        if (playlistClient == null) {
            playlistClient = new PlaylistClient(this);
        }
        return playlistClient;
    }

    public synchronized SearchingClient getSearchingClient() {
        if (searchingClient == null) {
            searchingClient = new SearchingClient(this);
        }
        return searchingClient;
    }

    public synchronized AlbumSongListClient getAlbumSongListClient() {
        if (albumSongListClient == null) {
            albumSongListClient = new AlbumSongListClient(this);
        }
        return albumSongListClient;
    }

    public synchronized MediaAnnotationClient getMediaAnnotationClient() {
        if (mediaAnnotationClient == null) {
            mediaAnnotationClient = new MediaAnnotationClient(this);
        }
        return mediaAnnotationClient;
    }

    public synchronized PodcastClient getPodcastClient() {
        if (podcastClient == null) {
            podcastClient = new PodcastClient(this);
        }
        return podcastClient;
    }

    public synchronized MediaLibraryScanningClient getMediaLibraryScanningClient() {
        if (mediaLibraryScanningClient == null) {
            mediaLibraryScanningClient = new MediaLibraryScanningClient(this);
        }
        return mediaLibraryScanningClient;
    }

    public synchronized BookmarksClient getBookmarksClient() {
        if (bookmarksClient == null) {
            bookmarksClient = new BookmarksClient(this);
        }
        return bookmarksClient;
    }

    public synchronized InternetRadioClient getInternetRadioClient() {
        if (internetRadioClient == null) {
            internetRadioClient = new InternetRadioClient(this);
        }
        return internetRadioClient;
    }

    public synchronized SharingClient getSharingClient() {
        if (sharingClient == null) {
            sharingClient = new SharingClient(this);
        }
        return sharingClient;
    }

    public synchronized OpenClient getOpenClient() {
        if (openClient == null) {
            openClient = new OpenClient(this);
        }
        return openClient;
    }

    public String getUrl() {
        String serverUrl = preferences.getServerUrl();
        if (serverUrl == null || serverUrl.trim().isEmpty()) {
            return "http://localhost/rest/";
        }
        String url = serverUrl.trim() + "/rest/";
        return url.replace("//rest", "/rest");
    }

    public Map<String, String> getParams() {
        Map<String, String> params = new HashMap<>();
        if (preferences.getUsername() != null) {
            params.put("u", preferences.getUsername());
        }

        if (preferences.getAuthentication() != null) {
            if (preferences.getAuthentication().getPassword() != null)
                params.put("p", preferences.getAuthentication().getPassword());
            if (preferences.getAuthentication().getSalt() != null)
                params.put("s", preferences.getAuthentication().getSalt());
            if (preferences.getAuthentication().getToken() != null)
                params.put("t", preferences.getAuthentication().getToken());
        }

        params.put("v", getApiVersion().getVersionString());
        params.put("c", preferences.getClientName());
        params.put("f", "json");

        return params;
    }
}
