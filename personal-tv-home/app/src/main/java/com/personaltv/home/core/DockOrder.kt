package com.personaltv.home.core

import java.text.Collator
import java.util.Locale

/** What the dock logic needs to know about an installed app. */
data class AppRef(val key: String, val packageName: String, val label: String)

/** Pure rules for the dock's favourites list (keys are package names). */
object DockOrder {

    const val SUGGESTED_COUNT = 8

    /**
     * The streaming and music apps people most often keep within reach, in the order a new dock
     * offers them. Anything not installed is simply skipped.
     */
    val PREFERRED_PACKAGES = listOf(
        "com.google.android.youtube.tv",
        "com.netflix.ninja",
        "com.amazon.amazonvideo.livingroom",
        "com.disney.disneyplus",
        "com.wbd.stream",
        "com.hbo.hbonow",
        "com.apple.atve.androidtv.appletv",
        "com.hulu.livingroomplus",
        "com.peacocktv.peacockandroid",
        "com.cbs.ott",
        "com.spotify.tv.android",
        "com.google.android.youtube.tvmusic",
        "com.plexapp.android",
        "com.google.android.apps.youtube.unplugged",
        "com.crunchyroll.crunchyroid",
        "tv.twitch.android.app",
        "com.google.android.videos",
    )

    fun suggested(installed: List<AppRef>, limit: Int = SUGGESTED_COUNT): List<String> {
        val byPackage = installed.associateBy { it.packageName }
        val preferred = PREFERRED_PACKAGES.mapNotNull { byPackage[it]?.key }
        if (preferred.size >= limit) return preferred.take(limit)
        val collator = Collator.getInstance(Locale.getDefault())
        val rest = installed
            .filter { it.key !in preferred }
            .sortedWith { a, b -> collator.compare(a.label, b.label) }
            .map { it.key }
        return (preferred + rest).take(limit)
    }

    /** Keeps only keys that are still installed, preserving the saved order. */
    fun resolve(saved: List<String>, installedKeys: Set<String>): List<String> =
        saved.filter { it in installedKeys }.distinct()

    fun add(list: List<String>, key: String): List<String> = if (key in list) list else list + key

    fun remove(list: List<String>, key: String): List<String> = list - key

    /** Moves [key] by [delta] places, clamped to the ends of the list. */
    fun move(list: List<String>, key: String, delta: Int): List<String> {
        val from = list.indexOf(key)
        if (from < 0 || delta == 0) return list
        val to = (from + delta).coerceIn(0, list.lastIndex)
        if (to == from) return list
        val out = list.toMutableList()
        out.removeAt(from)
        out.add(to, key)
        return out
    }

    /** Most recent first, without duplicates, capped at [max]. */
    fun recordLaunch(recent: List<String>, key: String, max: Int = 12): List<String> =
        (listOf(key) + recent.filter { it != key }).take(max)
}
