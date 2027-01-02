package dev.naison.crossfin.data.jellyfin

import dev.naison.crossfin.core.Secret
import io.ktor.http.HttpMethod

// The calls the app makes, one function for each. The parameters of a query are those the Jellyfin
// SDK sent (1.9.4), in its order: the ones the app gives, and the ones the SDK always sent with a
// value of its own, which are written here with that value.

internal suspend fun Api.publicSystemInfo(): PublicSystemInfo = get("/System/Info/Public")

internal suspend fun Api.publicUsers(): List<UserDto> = get("/Users/Public")

internal suspend fun Api.currentUser(): UserDto = get("/Users/Me")

internal suspend fun Api.updateUserConfiguration(userId: String, configuration: UserConfiguration) {
    post("/Users/Configuration", configuration, "userId" to userId)
}

internal suspend fun Api.authenticateUserByName(
    userName: String,
    password: Secret,
): AuthenticationResult =
    post("/Users/AuthenticateByName", AuthenticateUserByName(userName, password)).read()

internal suspend fun Api.quickConnectEnabled(): Boolean = get("/QuickConnect/Enabled")

internal suspend fun Api.initiateQuickConnect(): QuickConnectResult =
    request(HttpMethod.Post, urlOf("/QuickConnect/Initiate")).read()

internal suspend fun Api.quickConnectState(secret: Secret): QuickConnectResult =
    get("/QuickConnect/Connect", "secret" to secret.reveal())

internal suspend fun Api.authenticateWithQuickConnect(secret: Secret): AuthenticationResult =
    post("/Users/AuthenticateWithQuickConnect", QuickConnectDto(secret)).read()

internal suspend fun Api.reportSessionEnded() {
    request(HttpMethod.Post, urlOf("/Sessions/Logout"))
}

internal suspend fun Api.sessions(deviceId: String): List<SessionInfoDto> =
    get("/Sessions", "deviceId" to deviceId)

internal suspend fun Api.userViews(userId: String): BaseItemDtoQueryResult =
    get("/UserViews", "userId" to userId, "includeHidden" to false)

internal suspend fun Api.item(itemId: String, userId: String): BaseItemDto =
    get("/Items/$itemId", "userId" to userId)

internal suspend fun Api.items(
    userId: String,
    maxOfficialRating: String? = null,
    hasParentalRating: Boolean? = null,
    startIndex: Int? = null,
    limit: Int? = null,
    recursive: Boolean? = null,
    searchTerm: String? = null,
    sortOrder: List<String> = emptyList(),
    parentId: String? = null,
    fields: List<String> = emptyList(),
    includeItemTypes: List<String> = emptyList(),
    imageTypes: List<String> = emptyList(),
    sortBy: List<String> = emptyList(),
    enableUserData: Boolean? = null,
    personIds: List<String> = emptyList(),
    ids: List<String> = emptyList(),
    nameLessThan: String? = null,
    maxPremiereDate: String? = null,
    watched: Boolean? = null,
    genres: List<String> = emptyList(),
    years: List<Int> = emptyList(),
    enableTotalRecordCount: Boolean = true,
    enableImages: Boolean = true,
): BaseItemDtoQueryResult =
    get(
        "/Items",
        "userId" to userId,
        "maxOfficialRating" to maxOfficialRating,
        "hasParentalRating" to hasParentalRating,
        "startIndex" to startIndex,
        "limit" to limit,
        "recursive" to recursive,
        "searchTerm" to searchTerm,
        "sortOrder" to sortOrder,
        "parentId" to parentId,
        "fields" to fields,
        "includeItemTypes" to includeItemTypes,
        "imageTypes" to imageTypes,
        "sortBy" to sortBy,
        "enableUserData" to enableUserData,
        "personIds" to personIds,
        "ids" to ids,
        "nameLessThan" to nameLessThan,
        "maxPremiereDate" to maxPremiereDate,
        "isPlayed" to watched,
        // One value: a genre's name can hold a comma.
        "genres" to genres.joinToString("|").ifEmpty { null },
        "years" to years,
        "enableTotalRecordCount" to enableTotalRecordCount,
        "enableImages" to enableImages,
    )

internal suspend fun Api.filters(
    userId: String,
    parentId: String,
    includeItemTypes: List<String>,
): QueryFiltersLegacy =
    get(
        "/Items/Filters",
        "userId" to userId,
        "parentId" to parentId,
        "includeItemTypes" to includeItemTypes,
    )

internal suspend fun Api.resumeItems(
    userId: String,
    mediaTypes: List<String>,
    includeItemTypes: List<String>,
): BaseItemDtoQueryResult =
    get(
        "/UserItems/Resume",
        "userId" to userId,
        "mediaTypes" to mediaTypes,
        "enableUserData" to true,
        "includeItemTypes" to includeItemTypes,
        "enableTotalRecordCount" to true,
        "enableImages" to true,
        "excludeActiveSessions" to false,
    )

internal suspend fun Api.nextUp(
    userId: String,
    fields: List<String>,
    showId: String?,
    cutoff: String?,
): BaseItemDtoQueryResult =
    get(
        "/Shows/NextUp",
        "userId" to userId,
        "fields" to fields,
        "seriesId" to showId,
        "enableUserData" to true,
        "nextUpDateCutoff" to cutoff,
        "enableTotalRecordCount" to false,
        "enableResumable" to false,
        "enableRewatching" to true,
    )

internal suspend fun Api.episodes(
    showId: String,
    userId: String,
    fields: List<String> = emptyList(),
    season: Int? = null,
    seasonId: String? = null,
    isMissing: Boolean? = null,
    adjacentTo: String? = null,
    startItemId: String? = null,
    limit: Int? = null,
    enableUserData: Boolean? = null,
): BaseItemDtoQueryResult =
    get(
        "/Shows/$showId/Episodes",
        "userId" to userId,
        "fields" to fields,
        "season" to season,
        "seasonId" to seasonId,
        "isMissing" to isMissing,
        "adjacentTo" to adjacentTo,
        "startItemId" to startItemId,
        "limit" to limit,
        "enableUserData" to enableUserData,
    )

internal suspend fun Api.seasons(
    showId: String,
    userId: String,
    fields: List<String> = emptyList(),
): BaseItemDtoQueryResult =
    get(
        "/Shows/$showId/Seasons",
        "userId" to userId,
        "fields" to fields,
        "enableUserData" to true,
    )

internal suspend fun Api.persons(
    limit: Int,
    searchTerm: String,
    userId: String,
): BaseItemDtoQueryResult =
    get(
        "/Persons",
        "limit" to limit,
        "searchTerm" to searchTerm,
        "userId" to userId,
        "enableImages" to true,
    )

/** [date]: when the item was watched, as [offsetDateTime] writes it. */
internal suspend fun Api.markWatched(itemId: String, userId: String, date: String) {
    request(
        HttpMethod.Post,
        urlOf("/UserPlayedItems/$itemId", "userId" to userId, "datePlayed" to date),
    )
}

internal suspend fun Api.markUnwatched(itemId: String, userId: String) {
    request(HttpMethod.Delete, urlOf("/UserPlayedItems/$itemId", "userId" to userId))
}

internal suspend fun Api.parentalRatings(): List<ParentalRating> =
    get("/Localization/ParentalRatings")

internal suspend fun Api.itemImageInfos(itemId: String): List<ImageInfo> =
    get("/Items/$itemId/Images")

internal suspend fun Api.itemSegments(itemId: String): MediaSegmentDtoQueryResult =
    get("/MediaSegments/$itemId")

internal suspend fun Api.playbackInfo(itemId: String, body: PlaybackInfoDto): PlaybackInfoResponse =
    post("/Items/$itemId/PlaybackInfo", body).read()

internal suspend fun Api.reportPlaybackStart(info: PlaybackProgressInfo) {
    post("/Sessions/Playing", info)
}

internal suspend fun Api.reportPlaybackProgress(info: PlaybackProgressInfo) {
    post("/Sessions/Playing/Progress", info)
}

internal suspend fun Api.reportPlaybackStopped(info: PlaybackStopInfo) {
    post("/Sessions/Playing/Stopped", info)
}

internal fun Api.itemImageUrl(
    itemId: String,
    imageType: String,
    maxWidth: Int,
    maxHeight: Int,
    tag: String,
    imageIndex: Int?,
): String =
    urlOf(
        "/Items/$itemId/Images/$imageType",
        "maxWidth" to maxWidth,
        "maxHeight" to maxHeight,
        "tag" to tag,
        "imageIndex" to imageIndex,
    )

/** The file itself, as it is on the server. */
internal fun Api.videoStreamUrl(
    itemId: String,
    container: String?,
    mediaSourceId: String?,
    playSessionId: String?,
    tag: String?,
): String {
    // The SDK refused a container that the server's route does not take (VideosController).
    if (container != null && !CONTAINER.matches(container)) unusable("container")
    return urlOf(
        "/Videos/$itemId/stream",
        "container" to container,
        "static" to true,
        "tag" to tag,
        "playSessionId" to playSessionId,
        "mediaSourceId" to mediaSourceId,
        // The SDK wrote its empty map of stream options as this text.
        "streamOptions" to "{}",
        "enableAudioVbrEncoding" to true,
    )
}

private val CONTAINER = Regex("""^[a-zA-Z0-9\-\._,|]{0,40}$""")

internal fun Api.subtitleUrl(itemId: String, mediaSourceId: String, index: Int): String =
    urlOf(
        "/Videos/$itemId/${mediaSourceId.pathEncoded()}/Subtitles/$index/Stream.srt",
        "copyTimestamps" to false,
        "addVttTimeMap" to false,
        "startPositionTicks" to 0,
    )

internal fun Api.trickplaySheetUrl(itemId: String, width: Int, index: Int): String =
    urlOf("/Videos/$itemId/Trickplay/$width/$index.jpg")
