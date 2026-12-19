package com.personal.musicapp.data.model

enum class TrackSortOrder(val label: String) {
    NAME_ASC("Nome (A–Z)"),
    NAME_DESC("Nome (Z–A)"),
    DATE_ADDED_DESC("Data de adição (Mais recentes)"),
    DATE_ADDED_ASC("Data de adição (Mais antigas)"),
    ARTIST_ASC("Artista (A–Z)"),
    ALBUM_ASC("Álbum (A–Z)"),
    DURATION_DESC("Duração (Maior → Menor)"),
    DURATION_ASC("Duração (Menor → Maior)"),
    MOST_PLAYED("Mais tocadas")
}

object TrackSorter {

    fun <T> sortByFields(
        items: List<T>,
        order: TrackSortOrder,
        idOf: (T) -> Long,
        titleOf: (T) -> String,
        artistOf: (T) -> String,
        albumOf: (T) -> String,
        dateAddedSecOf: (T) -> Long,
        durationMsOf: (T) -> Long,
        playCounts: Map<Long, Int> = emptyMap()
    ): List<T> {
        return when (order) {
            TrackSortOrder.NAME_ASC -> items.sortedBy { titleOf(it).lowercase() }
            TrackSortOrder.NAME_DESC -> items.sortedByDescending { titleOf(it).lowercase() }
            TrackSortOrder.DATE_ADDED_DESC -> items.sortedWith(
                compareByDescending<T> { dateAddedSecOf(it) }.thenBy { titleOf(it).lowercase() }
            )
            TrackSortOrder.DATE_ADDED_ASC -> items.sortedWith(
                compareBy<T> { dateAddedSecOf(it) }.thenBy { titleOf(it).lowercase() }
            )
            TrackSortOrder.ARTIST_ASC -> items.sortedWith(
                compareBy<T> { artistOf(it).lowercase() }.thenBy { titleOf(it).lowercase() }
            )
            TrackSortOrder.ALBUM_ASC -> items.sortedWith(
                compareBy<T> { albumOf(it).lowercase() }.thenBy { titleOf(it).lowercase() }
            )
            TrackSortOrder.DURATION_DESC -> items.sortedWith(
                compareByDescending<T> { durationMsOf(it) }.thenBy { titleOf(it).lowercase() }
            )
            TrackSortOrder.DURATION_ASC -> items.sortedWith(
                compareBy<T> { durationMsOf(it) }.thenBy { titleOf(it).lowercase() }
            )
            TrackSortOrder.MOST_PLAYED -> items.sortedWith(
                compareByDescending<T> { playCounts[idOf(it)] ?: 0 }.thenBy { titleOf(it).lowercase() }
            )
        }
    }

    fun sortTracks(
        tracks: List<Track>,
        order: TrackSortOrder,
        playCounts: Map<Long, Int> = emptyMap()
    ): List<Track> = sortByFields(
        items = tracks,
        order = order,
        idOf = { it.id },
        titleOf = { it.title },
        artistOf = { it.artist },
        albumOf = { it.album },
        dateAddedSecOf = { it.dateAddedSec },
        durationMsOf = { it.durationMs },
        playCounts = playCounts
    )
}
