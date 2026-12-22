package dev.naison.crossfin.core

/** What a server and this device's settings give the UI. */
interface Repositories {
    val accounts: AccountRepository
    val home: HomeRepository
    val library: LibraryRepository
    val details: DetailsRepository
    val search: SearchRepository
    val images: ImageUrls
    val settings: SettingsRepository
    val playback: PlaybackRepository
    val screensaver: ScreensaverRepository
    val changes: ChangesRepository
}
