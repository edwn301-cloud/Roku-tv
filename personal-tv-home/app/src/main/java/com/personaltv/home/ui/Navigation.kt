package com.personaltv.home.ui

import com.personaltv.home.data.TitleCollection
import com.personaltv.home.data.TitleItem
import com.personaltv.home.data.TvApp

/** Full-screen destinations. Home is always at the bottom of the stack. */
sealed interface Route {
    data object Home : Route
    data object Discover : Route
    data object MySpace : Route
    data object Apps : Route
    data object Search : Route
    data object Wallpapers : Route
    data object Appearance : Route
    data object NowPlaying : Route
    data class Collection(val id: String) : Route
}

/** Small glass sheets that float over the current screen. */
sealed interface Sheet {
    data class AppOptions(val app: TvApp, val inDock: Boolean) : Sheet
    data class TitleOptions(val title: TitleItem, val collectionId: String? = null) : Sheet
    data class AddToCollection(val title: TitleItem) : Sheet
    data class NewCollection(val firstTitle: TitleItem?) : Sheet
    data class CollectionOptions(val collection: TitleCollection) : Sheet
    data object Location : Sheet
    data object MediaAccess : Sheet
}
