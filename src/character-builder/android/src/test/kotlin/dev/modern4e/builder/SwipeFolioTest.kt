package dev.modern4e.builder

import org.junit.Assert.*
import org.junit.Test

class SwipeFolioTest {
    private fun row(
        id: String, category: EntryCategory = EntryCategory.POWER, profile: PowerProfile? = null,
        eligibility: Eligibility = Eligibility.ELIGIBLE, checked: Boolean = true,
    ): BuilderOptionRow {
        val supplier = PackageRevision("standard", "1")
        val entry = ContentEntry(id, category, Presentation(id), Mechanics(powerProfile = profile),
            Coverage(CoverageStatus.SUPPORTED))
        return BuilderOptionRow(CatalogEntry(EntryMetadata(id, category, id, "powers"), supplier),
            BuilderOption(ResolvedEntry(entry, supplier, "fingerprint"), eligibility, emptyList()), checked = checked)
    }

    private fun power(usage: String, kind: String = "ATTACK", id: String = "$usage-$kind") =
        row(id, profile = PowerProfile(9, usage, kind))

    @Test fun onlyPowersThemesAndParagonPathsUseTheFolio() {
        val powers = listOf(row("power"))
        assertEquals(SwipeFolioKind.POWER, swipeFolioKind(powers, null))
        assertEquals(SwipeFolioKind.THEME,
            swipeFolioKind(listOf(row("theme", EntryCategory.THEME)), EntryCategory.THEME))
        assertEquals(SwipeFolioKind.PARAGON_PATH,
            swipeFolioKind(listOf(row("path", EntryCategory.PARAGON_PATH)), EntryCategory.PARAGON_PATH))
        assertNull(swipeFolioKind(listOf(row("elf", EntryCategory.ANCESTRY)), EntryCategory.ANCESTRY))
        assertNull(swipeFolioKind(listOf(row("destiny", EntryCategory.EPIC_DESTINY)), null))
        assertNull(swipeFolioKind(powers + row("feature", EntryCategory.FEATURE), null))
        assertNull(swipeFolioKind(powers + row("feat", EntryCategory.FEAT), null))
    }

    @Test fun nothingOfferedKeepsTheListThatCanSaySo() {
        assertNull(swipeFolioKind(null, EntryCategory.THEME))
        assertNull(swipeFolioKind(emptyList(), EntryCategory.PARAGON_PATH))
        assertNull(swipeFolioKind(emptyList(), null))
    }

    @Test fun headersNameThePoolsFrequencyAndKind() {
        fun header(vararg rows: BuilderOptionRow) = swipeFolioHeader(SwipeFolioKind.POWER, 9, rows.toList())
        assertEquals(SwipeFolioHeader("Level 9 daily power", "Choose 1 daily attack"), header(power("DAILY")))
        assertEquals(SwipeFolioHeader("Level 9 at-will power", "Choose 1 at-will attack"), header(power("AT_WILL")))
        assertEquals(SwipeFolioHeader("Level 9 utility power", "Choose 1 utility power"),
            header(power("DAILY", "UTILITY"), power("ENCOUNTER", "UTILITY")))
        // A mixed pool, or one without profiles, claims no frequency.
        assertEquals(SwipeFolioHeader("Level 9 power", "Choose 1 power"), header(power("DAILY"), power("ENCOUNTER")))
        assertEquals(SwipeFolioHeader("Level 9 power", "Choose 1 power"), header(row("plain")))
    }

    @Test fun themePathAndReplacementHeaders() {
        assertEquals(SwipeFolioHeader("Theme", "Choose 1 theme"),
            swipeFolioHeader(SwipeFolioKind.THEME, 1, emptyList()))
        assertEquals(SwipeFolioHeader("Paragon path", "Choose 1 paragon path"),
            swipeFolioHeader(SwipeFolioKind.PARAGON_PATH, 11, emptyList()))
        assertEquals(SwipeFolioHeader("Level 9 replacement", "Replace Burning Blade"),
            swipeFolioHeader(SwipeFolioKind.POWER, 9, listOf(power("DAILY")), true, "Burning Blade"))
        assertEquals("Choose the earlier power to replace",
            swipeFolioHeader(SwipeFolioKind.POWER, 9, emptyList(), true).subtitle)
    }

    @Test fun theFolioOpensOnTheSavedPage() {
        val rows = listOf(row("first"), row("second"), row("third"))
        assertEquals(2, swipeFolioStartPage(rows, "third"))
        assertEquals(0, swipeFolioStartPage(rows, null))
        assertEquals(0, swipeFolioStartPage(rows, "gone"))
        assertEquals(0, swipeFolioStartPage(emptyList(), "gone"))
    }

    @Test fun saveChoosesTheOpenPageIncludingAnIneligibleOne() {
        val open = row("open")
        val blocked = row("blocked", eligibility = Eligibility.INELIGIBLE)
        assertEquals(SwipeFolioSave("Save", true), swipeFolioSave(open, emptySet(), null, false, true, false))
        assertEquals(SwipeFolioSave("Save", true), swipeFolioSave(blocked, emptySet(), "open", false, true, false))
        assertEquals(SwipeFolioSave("✓ Saved", false), swipeFolioSave(open, emptySet(), "open", false, true, false))
    }

    @Test fun saveWaitsForAPageItCanActOn() {
        val open = row("open")
        assertFalse(swipeFolioSave(null, emptySet(), null, false, true, false).enabled)
        assertFalse(swipeFolioSave(row("pending", checked = false), emptySet(), null, false, true, false).enabled)
        assertFalse(swipeFolioSave(open, emptySet(), null, false, replacementReady = false, indexOpen = false).enabled)
        assertEquals(SwipeFolioSave("Save", false), swipeFolioSave(open, emptySet(), null, false, true, indexOpen = true))
    }

    @Test fun aPendingClearIsSavedEvenFromTheSavedPage() {
        val saved = row("saved")
        assertEquals(SwipeFolioSave("Save", true), swipeFolioSave(saved, emptySet(), "saved", true, true, false))
        assertFalse(swipeFolioSave(saved, emptySet(), "saved", true, true, indexOpen = true).enabled)
    }
}
