package dev.modern4e.builder

import kotlin.test.*

class AdvancementRulesTest {
    private val main = ChoiceSlotId("class-instance", "main", 0)
    private val definition = ContentEntry("test.class", EntryCategory.CLASS, Presentation("Test class"),
        Mechanics(version = 2, choices = listOf(ChoiceDefinition.MainAbility("main", listOf(Ability.STRENGTH)))),
        Coverage(CoverageStatus.SUPPORTED))
    private val saved = SavedSelection(definition.id, "Test class", "standard", ContractCodec.fingerprint(definition))
    private val resolved = ResolvedEntry(definition, PackageRevision("standard", "1"), ContractCodec.fingerprint(definition))

    private fun document(level: Int, second: Ability = Ability.DEXTERITY): CharacterDocument = CharacterDocument(
        id = "advancement", savedAt = "2026-11-19T12:00:00Z", identity = CharacterIdentity("Progression"),
        packages = emptyList(), level = level,
        abilities = AbilityAllocation(main, Ability.STRENGTH, mapOf(Ability.STRENGTH to 4,
            Ability.DEXTERITY to 2, Ability.CONSTITUTION to 2, Ability.INTELLIGENCE to 1)),
        levels = (1..level).map { n -> LevelDecisions(n,
            entries = if (n == 1) listOf(EntryChoice("class-instance", ChoiceSlotId("creation", "class", 0), saved)) else emptyList(),
            abilityAdvancements = if (AdvancementRules.choosesAbilityIncrease(n)) listOf(
                AbilityAdvancement(AdvancementRules.abilitySlot(n),
                    mapOf(Ability.STRENGTH to 1, second to 1, Ability.CONSTITUTION to 1))) else emptyList()) })

    private fun evaluate(document: CharacterDocument) = RulesEngine.evaluate(document,
        RulesContent(mapOf(definition.id to ContractResult.Available(resolved)), mapOf(saved to ContractResult.Available(resolved))))
    private fun total(rules: EngineResult, ability: Ability) = assertIs<ContractResult.Available<CalculatedValue>>(rules.ability(ability)).value.total

    @Test
    fun earnedAbilityIncreasesApplyAtTheirMilestonesAndReachSkills() {
        for (level in 1..30) {
            val rules = evaluate(document(level))
            val strength = if (level >= 28) 6 else if (level >= 14) 5 else 4
            val dexterity = if (level >= 28) 5 else if (level >= 14) 4 else if (level >= 8) 3 else 2
            assertEquals(strength, total(rules, Ability.STRENGTH), "level $level")
            assertEquals(dexterity, total(rules, Ability.DEXTERITY), "level $level")
            assertEquals(if (level >= 21) 1 else 0, total(rules, Ability.CHARISMA), "level $level")
            assertEquals(level / 2, assertIs<ContractResult.Available<CalculatedValue>>(rules.skill(Skill.ACROBATICS)).value.total)
        }
    }

    @Test
    fun invalidAndMissingAbilityBoostsRemainVisibleAndDoNotInventTotals() {
        val doubled = document(8).let { it.copy(levels = it.levels.map { row ->
            if (row.level == 8) row.copy(abilityAdvancements = listOf(
                AbilityAdvancement(AdvancementRules.abilitySlot(8), mapOf(Ability.STRENGTH to 2)))) else row
        }) }
        val invalid = evaluate(doubled)
        assertTrue(invalid.diagnostics.any { it.code == "engine.abilityAdvancement" })
        assertIs<ContractResult.Unavailable>(invalid.ability(Ability.STRENGTH))
        assertEquals(4, invalid.overviewAbilityTotals[Ability.STRENGTH])
        val missing = document(14).let { it.copy(levels = it.levels.map { row ->
            if (row.level == 14) row.copy(abilityAdvancements = emptyList()) else row
        }) }
        assertTrue(evaluate(missing).diagnostics.any { it.code == "engine.missingAdvancement" && it.slot == AdvancementRules.abilitySlot(14) })
    }

    @Test
    fun aFormerPairKeepsItsBoostsAndAsksForTheThird() {
        val pair = AbilityAdvancement(AdvancementRules.abilitySlot(8), mapOf(Ability.DEXTERITY to 1, Ability.WISDOM to 1))
        val saved = document(8).let { it.copy(levels = it.levels.map { row ->
            if (row.level == 8) row.copy(abilityAdvancements = listOf(pair)) else row
        }) }
        val result = evaluate(saved)

        assertEquals(3, result.overviewAbilityTotals[Ability.DEXTERITY])
        assertEquals(1, result.overviewAbilityTotals[Ability.WISDOM])
        assertTrue(result.diagnostics.any { it.code == "engine.missingAdvancement" && it.slot == pair.slot })
        assertFalse(result.diagnostics.any { it.code == "engine.abilityAdvancement" })
        assertTrue(result.choices.single { it.slot == pair.slot }.missing)
        assertTrue(AdvancementRules.usableAdvancement(8, pair))
        assertFalse(AdvancementRules.validAdvancement(8, pair))
    }

    @Test
    fun aBoostFromFourIsBankedAndTheNextOneAddsThePoint() {
        assertEquals(AbilityScore(4), AbilityScore(3).boosted())
        assertEquals(AbilityScore(4, banked = true), AbilityScore(4).boosted())
        assertEquals(AbilityScore(5), AbilityScore(4, banked = true).boosted())
        assertEquals(AbilityScore(0), AbilityScore(-1).boosted())
    }

    @Test
    fun theOverhaulExampleReplaysThroughEveryMilestone() {
        val chosen = listOf(Ability.STRENGTH, Ability.CONSTITUTION, Ability.WISDOM)
        val start = mapOf(Ability.STRENGTH to 4, Ability.CONSTITUTION to 3, Ability.WISDOM to 2,
            Ability.DEXTERITY to 1, Ability.CHARISMA to -1)
        val decisions = listOf(8, 14, 28).map { level -> LevelDecisions(level, abilityAdvancements = listOf(
            AbilityAdvancement(AdvancementRules.abilitySlot(level), chosen.associateWith { 1 }))) }
        fun row(level: Int) = AbilityBoosts.scores(start, decisions, level).let { scores ->
            Ability.entries.joinToString(" ") { "${scores.getValue(it).points}" + if (scores.getValue(it).banked) "*" else "" }
        }

        // Strength, Dexterity, Constitution, Intelligence, Wisdom, Charisma; * marks a banked boost.
        assertEquals("4 1 3 0 2 -1", row(1))
        assertEquals("4* 1 4 0 3 -1", row(8))
        assertEquals("5 1 4* 0 4 -1", row(14))
        assertEquals("5* 2 5 1 4* 0", row(21))
        assertEquals("6 2 5* 1 5 0", row(28))
        assertEquals(row(28), row(30))
    }

    @Test
    fun formerMilestoneDecisionsRemainSavedWithoutAffectingTotals() {
        val original = document(19)
        val old = AbilityAdvancement(AdvancementRules.abilitySlot(4), mapOf(Ability.CHARISMA to 1))
        val updated = original.copy(levels = original.levels.map { row ->
            if (row.level == 4) row.copy(abilityAdvancements = listOf(old)) else row
        })
        val reopened = assertIs<ContractResult.Available<CharacterDocument>>(
            ContractCodec.decode(ContractCodec.encode(updated))).value
        assertEquals(updated, reopened)
        val result = evaluate(reopened)
        assertEquals(evaluate(original).overviewAbilityTotals, result.overviewAbilityTotals)
        assertFalse(result.diagnostics.any { it.code == "engine.abilityAdvancement" })
    }

    @Test
    fun laterAbilityIncreasesCannotQualifyAnEarlierFeat() {
        val feat = ContentEntry("test.feat", EntryCategory.FEAT, Presentation("Dexterity feat"),
            Mechanics(version = 2, prerequisites = listOf(Prerequisite.AbilityPoints(Ability.DEXTERITY, 4))),
            Coverage(CoverageStatus.SUPPORTED))
        val featResolved = ResolvedEntry(feat, PackageRevision("standard", "1"), ContractCodec.fingerprint(feat))
        val featSaved = SavedSelection(feat.id, feat.presentation.title, "standard", featResolved.fingerprint)
        val original = document(19)
        val slot = ChoiceSlotId("advancement.10", "feat", 0)
        val selected = original.copy(levels = original.levels.map { row ->
            if (row.level == 10) row.copy(entries = listOf(EntryChoice("feat-instance", slot, featSaved))) else row
        })
        val result = RulesEngine.evaluate(selected, RulesContent(
            mapOf(definition.id to ContractResult.Available(resolved), feat.id to ContractResult.Available(featResolved)),
            mapOf(saved to ContractResult.Available(resolved), featSaved to ContractResult.Available(featResolved))))
        assertEquals(4, total(result, Ability.DEXTERITY))
        assertEquals(Eligibility.INELIGIBLE, result.entryEligibility.getValue("feat-instance").status)
    }

    @Test
    fun rootsMatchTheLocalTableAndRejectOtherLevelsAndOrdinals() {
        for (level in 2..20) {
            val slot = ChoiceSlotId("advancement.$level", "feat", 0)
            assertEquals(if (AdvancementRules.level(level).feat) EntryCategory.FEAT else null,
                AdvancementRules.rootCategory(level, slot))
            assertNull(AdvancementRules.rootCategory(level, slot.copy(ordinal = 1)))
        }
        assertEquals(EntryCategory.PARAGON_PATH, AdvancementRules.rootCategory(11, ChoiceSlotId("advancement.11", "paragon-path", 0)))
        assertNull(AdvancementRules.rootCategory(12, ChoiceSlotId("advancement.11", "paragon-path", 0)))
    }
}
