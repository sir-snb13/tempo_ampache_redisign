# PROJECT_MAP.md — Полная карта файлов `tempo-ampache-support`

Справочник всех исходников и ресурсов проекта. Используй его, чтобы сразу находить нужные пути без рекурсивного поиска.

---

## Корень модуля `tempo-ampache-support/`
- `build.gradle`, `settings.gradle`, `gradle.properties`, `local.properties` — конфигурация Gradle и путь к Android SDK.
- `app/build.gradle` — зависимости, `compileSdk 36`, `targetSdk 35`, `minSdk 24`, flavors (`tempo`, `notquitemy`, `play`).
- `app/src/main/AndroidManifest.xml` — разрешения, `MainActivity`, сервисы и Android Auto.
- `libs/lib-decoder-ffmpeg-release.aar` — FFmpeg-декодер для Media3.

---

## Flavor-специфичные файлы (`app/src/<flavor>/`)
### `tempo` (основной — SNB13 Music, `com.snb13.music`)
- `java/.../service/`: `MediaService.kt`, `MediaBrowserTree.kt`, `MediaLibraryServiceCallback.kt`
- `java/.../ui/fragment/`: `ToolbarFragment.java` (с поддержкой Cast и status bar insets)
- `java/.../util/`: `Flavors.java`

### `play` (`com.cappielloantonio.play.tempo`)
- `java/.../service/`: `MediaService.kt`, `MediaBrowserTree.kt`, `MediaLibraryServiceCallback.kt`
- `java/.../ui/fragment/`: `ToolbarFragment.java`
- `java/.../util/`: `Flavors.java`

### `notquitemy` (`com.cappielloantonio.notquitemy.tempo`)
- `java/.../service/`: `MediaService.kt`
- `java/.../ui/fragment/`: `ToolbarFragment.java`
- `java/.../util/`: `Flavors.java`
- `res/`: отдельные иконки (`ic_splash_logo.xml`, `ic_toolbar_tempo.xml`, `mipmap-*`) и `menu/main_page_menu.xml`

---

## Основной код (`app/src/main/java/com/cappielloantonio/tempo/`)

### Корень
- `App.java`

### `ampache/` (Ampache API)
- `AmpacheApiService.kt`, `AmpacheBackend.kt`, `AmpacheCall.kt`, `AmpacheDto.kt`, `AmpacheMapper.kt`, `AmpacheSessionManager.kt`, `ServerType.kt`

### `subsonic/` (Subsonic / OpenSubsonic API)
- Корень: `RetrofitClient.kt`, `Subsonic.java`, `SubsonicPreferences.java`
- `base/`: `ApiResponse.kt`, `Version.java`
- `utils/`: `CacheUtil.java`, `StringUtil.java`
- `api/` (пары `*Client.java` + `*Service.java`):
  - `albumsonglist/`, `bookmarks/`, `browsing/`, `internetradio/`, `mediaannotation/`, `medialibraryscanning/`, `mediaretrieval/`, `open/`, `playlist/`, `podcast/`, `searching/`, `sharing/`, `system/`
- `models/` (75 Kotlin DTO): `AlbumID3`, `AlbumInfo`, `AlbumList`, `AlbumList2`, `AlbumWithSongsID3`, `Artist`, `ArtistID3`, `ArtistInfo`, `ArtistInfo2`, `ArtistInfoBase`, `ArtistsID3`, `ArtistWithAlbumsID3`, `AudioTrack`, `Bookmark`, `Bookmarks`, `Captions`, `ChatMessage`, `ChatMessages`, `Child`, `Directory`, `DiscTitle`, `Error`, `ErrorCode`, `Genre`, `Genres`, `Index`, `Indexes`, `IndexID3`, `InternetRadioStation`, `InternetRadioStations`, `ItemDate`, `ItemGenre`, `JukeboxPlaylist`, `JukeboxStatus`, `License`, `Line`, `Lyrics`, `LyricsList`, `MediaType`, `MusicFolder`, `MusicFolders`, `NewestPodcasts`, `NowPlaying`, `NowPlayingEntry`, `OpenSubsonicExtension`, `Playlist`, `Playlists`, `PlaylistWithSongs`, `PlayQueue`, `PodcastChannel`, `PodcastEpisode`, `Podcasts`, `PodcastStatus`, `RecordLabel`, `ResponseStatus`, `ScanStatus`, `SearchResult`, `SearchResult2`, `SearchResult3`, `Share`, `Shares`, `SimilarArtistID3`, `SimilarSongs`, `SimilarSongs2`, `Songs`, `Starred`, `Starred2`, `StructuredLyrics`, `SubsonicResponse`, `TopSongs`, `User`, `Users`, `VideoConversion`, `VideoInfo`, `Videos`

### `lyrics/`
- `LrcLibClient.kt`

### `github/` (проверка обновлений на GitHub)
- Корень: `Github.java`, `GithubRetrofitClient.kt`
- `api/release/`: `ReleaseClient.java`, `ReleaseService.java`
- `models/`: `Assets.kt`, `Author.kt`, `LatestRelease.kt`, `Reactions.kt`, `Uploader.kt`
- `utils/`: `UpdateUtil.java`

### `database/` (Room)
- `AppDatabase.java`
- `converter/`: `DateConverters.kt`
- `dao/`: `ChronologyDao.java`, `DownloadDao.java`, `FavoriteDao.java`, `PlaylistDao.java`, `QueueDao.java`, `RecentSearchDao.java`, `ServerDao.java`, `SessionMediaItemDao.java`

### `model/` (локальные модели)
- `Chronology.kt`, `Download.kt`, `Favorite.kt`, `HomeSector.kt`, `Queue.kt`, `RecentSearch.kt`, `ReplayGain.kt`, `Server.kt`, `SessionMediaItem.kt`

### `repository/` (19 репозиториев)
- `AlbumRepository.java`, `ArtistRepository.java`, `AutomotiveRepository.java`, `ChronologyRepository.java`, `DirectoryRepository.java`, `DownloadRepository.java`, `FavoriteRepository.java`, `GenreRepository.java`, `OpenRepository.java`, `PlaylistRepository.java`, `PodcastRepository.java`, `QueueRepository.java`, `RadioRepository.java`, `ScanRepository.java`, `SearchingRepository.java`, `ServerRepository.java`, `SharingRepository.java`, `SongRepository.java`, `SystemRepository.java`

### `service/` и `broadcast/`
- `service/`: `DownloaderManager.java`, `DownloaderService.java`, `MediaManager.java`, `OfflineScrobbleManager.kt`
- `broadcast/receiver/`: `ConnectivityStatusBroadcastReceiver.java`

### `ui/activity/`
- `MainActivity.java`, `base/BaseActivity.java`

### `ui/fragment/` (30 экранов)
- **Главная:** `HomeFragment.java`, `HomeTabMusicFragment.java`, `HomeTabPodcastFragment.java`, `HomeTabRadioFragment.java`
- **Плеер:** `PlayerBottomSheetFragment.java`, `PlayerControllerFragment.java`, `PlayerCoverFragment.java`, `PlayerLyricsFragment.java`, `PlayerQueueFragment.java`
- **Библиотека / каталоги:** `LibraryFragment.java`, `AlbumCatalogueFragment.java`, `AlbumListPageFragment.java`, `AlbumPageFragment.java`, `ArtistCatalogueFragment.java`, `ArtistListPageFragment.java`, `ArtistPageFragment.java`, `GenreCatalogueFragment.java`, `PlaylistCatalogueFragment.java`, `PlaylistPageFragment.java`, `PodcastChannelCatalogueFragment.java`, `PodcastChannelPageFragment.java`, `SongListPageFragment.java`, `DirectoryFragment.java`, `IndexFragment.java`, `FilterFragment.java`
- **Прочее:** `DownloadFragment.java`, `SearchFragment.java`, `SettingsFragment.java`, `LoginFragment.java`, `LandingFragment.java`
- **`bottomsheetdialog/`:** `AlbumBottomSheetDialog.java`, `ArtistBottomSheetDialog.java`, `DownloadedBottomSheetDialog.java`, `PodcastChannelBottomSheetDialog.java`, `PodcastEpisodeBottomSheetDialog.java`, `ShareBottomSheetDialog.java`, `SongBottomSheetDialog.java`
- **`pager/`:** `HomePager.java`, `PlayerControllerHorizontalPager.java`, `PlayerControllerVerticalPager.java`

### `ui/adapter/` (30 адаптеров)
- `AlbumAdapter.java`, `AlbumArtistPageOrSimilarAdapter.java`, `AlbumCatalogueAdapter.java`, `AlbumHorizontalAdapter.java`, `ArtistAdapter.java`, `ArtistCatalogueAdapter.java`, `ArtistHorizontalAdapter.java`, `ArtistSimilarAdapter.java`, `DiscoverSongAdapter.java`, `DownloadHorizontalAdapter.java`, `GenreAdapter.java`, `GenreCatalogueAdapter.java`, `GridTrackAdapter.java`, `HomeSectorHorizontalAdapter.java`, `InternetRadioStationAdapter.java`, `MusicDirectoryAdapter.java`, `MusicFolderAdapter.java`, `MusicIndexAdapter.java`, `PlayerSongQueueAdapter.java`, `PlaylistDialogHorizontalAdapter.java`, `PlaylistDialogSongHorizontalAdapter.java`, `PlaylistHorizontalAdapter.java`, `PodcastChannelCatalogueAdapter.java`, `PodcastChannelHorizontalAdapter.java`, `PodcastEpisodeAdapter.java`, `ServerAdapter.java`, `ShareHorizontalAdapter.java`, `SimilarTrackAdapter.java`, `SongHorizontalAdapter.java`, `YearAdapter.java`

### `ui/dialog/` (18 диалогов)
- `BatteryOptimizationDialog.java`, `ConnectionAlertDialog.java`, `DeleteDownloadStorageDialog.java`, `DownloadDirectoryDialog.java`, `DownloadStorageDialog.java`, `GithubTempoUpdateDialog.java`, `HomeRearrangementDialog.java`, `PlaylistChooserDialog.java`, `PlaylistEditorDialog.java`, `PodcastChannelEditorDialog.java`, `RadioEditorDialog.java`, `RatingDialog.java`, `ServerSignupDialog.java`, `ServerUnreachableDialog.java`, `ShareUpdateDialog.java`, `StarredSyncDialog.java`, `StreamingCacheStorageDialog.java`, `TrackInfoDialog.java`

### `viewmodel/` (38 ViewModel)
- `AlbumBottomSheetViewModel`, `AlbumCatalogueViewModel`, `AlbumListPageViewModel`, `AlbumPageViewModel`, `ArtistBottomSheetViewModel`, `ArtistCatalogueViewModel`, `ArtistListPageViewModel`, `ArtistPageViewModel`, `DirectoryViewModel`, `DownloadViewModel`, `FilterViewModel`, `GenreCatalogueViewModel`, `HomeRearrangementViewModel`, `HomeViewModel`, `IndexViewModel`, `LibraryViewModel`, `LoginViewModel`, `MainViewModel`, `PlayerBottomSheetViewModel`, `PlaylistCatalogueViewModel`, `PlaylistChooserViewModel`, `PlaylistEditorViewModel`, `PlaylistPageViewModel`, `PodcastChannelBottomSheetViewModel`, `PodcastChannelCatalogueViewModel`, `PodcastChannelEditorViewModel`, `PodcastChannelPageViewModel`, `PodcastEpisodeBottomSheetViewModel`, `PodcastViewModel`, `RadioEditorViewModel`, `RadioViewModel`, `RatingViewModel`, `SearchViewModel`, `SettingViewModel`, `ShareBottomSheetViewModel`, `SongBottomSheetViewModel`, `SongListPageViewModel`, `StarredSyncViewModel` (все `.java`)

### `glide/`, `helper/`, `interfaces/`, `util/`
- `glide/`: `ArtistCoverArtHelper.java`, `CustomGlideModule.java`, `CustomGlideRequest.java`
- `helper/`: `ThemeHelper.java`, `recyclerview/` (`CustomLinearSnapHelper.java`, `DotsIndicatorDecoration.java`, `FastScrollbar.java`, `GridItemDecoration.java`, `NestedScrollableHost.kt`, `PaginationScrollListener.java`, `SquareLayout.java`)
- `interfaces/`: `ClickCallback.java`, `DecadesCallback.java`, `DialogClickCallback.java`, `MediaCallback.java`, `MediaIndexCallback.java`, `PlaylistCallback.java`, `PodcastCallback.java`, `RadioCallback.java`, `ScanCallback.java`, `StarCallback.java`, `SystemCallback.java`
- `util/`: `Constants.kt`, `DownloadUtil.java`, `IndexUtil.java`, `MappingUtil.java`, `MusicUtil.java`, `NetworkUtil.java`, `OpenSubsonicExtensionsUtil.java`, `Preferences.kt`, `ReplayGainUtil.java`, `StreamingCacheDataSource.kt`, `UIUtil.java`, `Util.java`

---

## Ресурсы (`app/src/main/res/`)
- **`layout/` (94 файла):**
  - Activity & общие: `activity_main.xml`, `fragment_toolbar.xml`, `layout_toolbar.xml`, `layout_fast_scrollbar.xml`, `chip_search_filter_genre.xml`
  - Экраны (`fragment_*.xml`): `album_catalogue`, `album_list_page`, `album_page`, `artist_catalogue`, `artist_list_page`, `artist_page`, `directory`, `download`, `filter`, `genre_catalogue`, `home`, `home_tab_music`, `home_tab_podcast`, `home_tab_radio`, `index`, `landing`, `library`, `login`, `player_bottom_sheet`, `playlist_catalogue`, `playlist_page`, `podcast_channel_catalogue`, `podcast_channel_page`, `search`, `settings`, `song_list_page`
  - Плеер (`inner_fragment_player_*.xml` + `player_*_bottom_sheet.xml`): `controller`, `controller_layout`, `cover`, `lyrics`, `queue`, `player_body_bottom_sheet`, `player_header_bottom_sheet`
  - Bottom sheets (`bottom_sheet_*_dialog.xml`): `album`, `artist`, `downloaded`, `podcast_channel`, `podcast_episode`, `share`, `song`
  - Диалоги (`dialog_*.xml`): `battery_optimization`, `connection_alert`, `delete_download_storage`, `download_directory`, `download_storage`, `github_tempo_update`, `home_rearrangement`, `playlist_chooser`, `playlist_editor`, `podcast_channel_editor`, `radio_editor`, `rating`, `server_signup`, `server_unreachable`, `share_update`, `starred_sync`, `streaming_cache_storage`, `track_info`
  - Элементы списков (`item_*.xml`): `home_*`, `horizontal_*`, `library_*`, `login_server`, `player_queue_song`, `search_suggestion`
- **`navigation/`:** 1 граф навигации.
- **`values/`:** `colors.xml`, `dimens.xml`, `ids_ampache.xml`, `strings.xml`, `styles.xml`, `typography.xml`, `arrays.xml` (+ `values-night/`, `values-v35/`, `values-night-v35/`, локализации `ru`, `de`, `fr`, `it`, `ko`, `pt`, `zh`).
- **`xml/`:** `auto_app_desc.xml`, `global_preferences.xml`, `locale_config.xml`, `network_security_config.xml`.
- **`drawable/` (87 файлов)**, **`menu/` (17 файлов)**, **`font/` (10 файлов)**, **`mipmap-*`**.
