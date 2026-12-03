package dev.modern4e.builder

/** The catalogs read one page at a time in the Swipe Folio, with how their entries are named. */
internal enum class SwipeFolioKind(val one: String, val many: String) {
    POWER("power", "powers"),
    THEME("theme", "themes"),
    PARAGON_PATH("path", "paths"),
}

/**
 * Whether a choice uses the Swipe Folio. Power-only pools, Theme and Paragon Path do; everything else keeps its layout.
 *
 * @param rootCategory the category of a baseline choice slot, or null for authored choices.
 * @return null when the choice uses another picker, including when nothing is offered.
 */
internal fun swipeFolioKind(rows: List<BuilderOptionRow>?, rootCategory: EntryCategory?): SwipeFolioKind? = when {
    rows.isNullOrEmpty() -> null
    rootCategory == EntryCategory.THEME -> SwipeFolioKind.THEME
    rootCategory == EntryCategory.PARAGON_PATH -> SwipeFolioKind.PARAGON_PATH
    usesPowerReader(rows) -> SwipeFolioKind.POWER
    else -> null
}

/** What the header above the folio says is being chosen. */
internal data class SwipeFolioHeader(val title: String, val subtitle: String)

/**
 * Names the choice, taking a power's frequency and kind from the offered pool so a mixed pool is not mislabelled.
 *
 * @param replacing whether this sheet swaps an earlier power.
 * @param replacedTitle the earlier power being swapped out, once picked.
 */
internal fun swipeFolioHeader(
    kind: SwipeFolioKind, level: Int, rows: List<BuilderOptionRow>, replacing: Boolean = false, replacedTitle: String? = null,
): SwipeFolioHeader {
    if (kind == SwipeFolioKind.THEME) {
        return SwipeFolioHeader("Theme", "Choose 1 theme")
    }
    if (kind == SwipeFolioKind.PARAGON_PATH) {
        return SwipeFolioHeader("Paragon path", "Choose 1 paragon path")
    }
    if (replacing) {
        return SwipeFolioHeader("Level $level replacement",
            replacedTitle?.let { "Replace $it" } ?: "Choose the earlier power to replace")
    }
    val profiles = rows.mapNotNull { it.option?.entry?.entry?.mechanics?.powerProfile }
    val utility = profiles.isNotEmpty() && profiles.all { it.powerKind == "UTILITY" }
    val attack = profiles.isNotEmpty() && profiles.all { it.powerKind == "ATTACK" }
    val usage = profiles.map { it.usage }.distinct().singleOrNull()?.lowercase()?.replace('_', '-')
    val name = when {
        utility -> "utility power"
        usage != null -> "$usage power"
        else -> "power"
    }
    val choice = if (attack && usage != null) "$usage attack" else name
    return SwipeFolioHeader("Level $level $name", "Choose 1 $choice")
}

/** The folio opens on the saved entry, or on the first page when nothing offered is saved. */
internal fun swipeFolioStartPage(visible: List<BuilderOptionRow>, saved: String?): Int =
    visible.indexOfFirst { it.metadata.metadata.id == saved }.coerceAtLeast(0)

/** The footer's one Save button, which chooses and saves the open page. */
internal data class SwipeFolioSave(val label: String, val enabled: Boolean)

/**
 * @param row the open page.
 * @param cleared whether Save would remove the saved choice instead of picking the open page.
 * @param replacementReady false until a replacement sheet knows which earlier power it swaps.
 * @param indexOpen the full list covers the page, so there is no open page to save.
 */
internal fun swipeFolioSave(
    row: BuilderOptionRow?, taken: Set<String>, saved: String?, cleared: Boolean, replacementReady: Boolean,
    indexOpen: Boolean,
): SwipeFolioSave {
    if (indexOpen) {
        return SwipeFolioSave("Save", false)
    }
    if (cleared) {
        return SwipeFolioSave("Save", true)
    }
    if (row != null && row.metadata.metadata.id == saved) {
        return SwipeFolioSave("✓ Saved", false)
    }
    // Ineligible entries can be saved; Validation reports what they fail.
    return SwipeFolioSave("Save", row?.powerDraftOnTap(taken, saved, replacementReady, allowIneligible = true) != null)
}
