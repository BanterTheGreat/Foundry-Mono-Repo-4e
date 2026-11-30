package dev.modern4e.builder

/** What tapping a Home ledger row does. */
internal enum class HomeAction { Continue, Characters }

/**
 * One row of the Home ledger.
 *
 * @param numeral Roman position among the rows currently shown.
 * @param characterId the character a [HomeAction.Continue] row opens; null for every other row.
 */
internal data class HomeRow(
    val action: HomeAction,
    val numeral: String,
    val title: String,
    val detail: String,
    val characterId: String? = null,
)

private val Numerals = listOf("I", "II")

/**
 * Builds the Home ledger: Continue (only when a character is saved, opening the most recently saved one)
 * and Characters, numbered in the order shown.
 *
 * @param read whether this list was read from storage; an empty list that was not must not claim there are none.
 */
internal fun List<CharacterSummary>.homeRows(read: Boolean = true): List<HomeRow> {
    val count = when {
        isNotEmpty() -> "$size saved"
        read -> "None yet"
        else -> "Couldn't load"
    }
    val latest = forLibrary("", LibrarySort.Recent).firstOrNull()
    val rows = listOfNotNull(
        latest?.let { Triple(HomeAction.Continue, "Continue", "${it.name} · ${it.levelDescription}") },
        Triple(HomeAction.Characters, "Characters", count),
    )
    return rows.mapIndexed { index, (action, title, detail) ->
        HomeRow(action, Numerals[index], title, detail, latest?.id.takeIf { action == HomeAction.Continue })
    }
}
