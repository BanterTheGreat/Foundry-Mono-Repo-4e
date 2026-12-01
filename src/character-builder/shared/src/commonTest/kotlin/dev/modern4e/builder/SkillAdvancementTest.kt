package dev.modern4e.builder

import kotlin.coroutines.*
import kotlin.test.*
import kotlinx.serialization.json.Json

/** 2.0 Skill Points: pools, prices, rank caps, expiry, replay after earlier changes and the saved decisions. */
class SkillAdvancementTest {
    private fun raise(skill: Skill, rank: SkillRank) = SkillIncrease(skill, rank)

    private fun grant(skill: Skill, rank: SkillRank, level: Int = 1) = SkillGrant(skill, rank, level)

    /** Four starting Trained skills and a theme's Novice skill. */
    private val starting = listOf(grant(Skill.ATHLETICS, SkillRank.TRAINED), grant(Skill.ACROBATICS, SkillRank.TRAINED),
        grant(Skill.ENDURANCE, SkillRank.TRAINED), grant(Skill.INSIGHT, SkillRank.TRAINED),
        grant(Skill.CULTURE, SkillRank.NOVICE))

    private fun List<SkillIncreaseStep>.at(level: Int) = single { it.level == level }

    @Test
    fun milestonesGrantTheirOwnPoolsAndTierCaps() {
        val pools = AdvancementRules.schedule.mapNotNull { row -> row.skillPoints?.let { row.level to (it.points to it.cap) } }
        assertEquals(listOf(
            3 to (3 to SkillRank.EXPERT), 5 to (1 to SkillRank.EXPERT),
            7 to (3 to SkillRank.EXPERT), 9 to (1 to SkillRank.EXPERT),
            11 to (5 to SkillRank.ADEPT), 13 to (5 to SkillRank.ADEPT), 15 to (3 to SkillRank.ADEPT),
            17 to (5 to SkillRank.ADEPT), 19 to (3 to SkillRank.ADEPT),
            21 to (8 to SkillRank.MASTER), 23 to (8 to SkillRank.MASTER), 25 to (5 to SkillRank.MASTER),
            27 to (8 to SkillRank.MASTER), 29 to (5 to SkillRank.MASTER)), pools)
        assertEquals(pools.map { it.first }, SkillAdvancement.levels)
        for (level in 1..30) {
            assertEquals(level in SkillAdvancement.levels,
                AdvancementRules.rootSlot(level, SlotCategory.SkillIncrease) != null, "level $level")
        }
    }

    @Test
    fun promotionsCostOneTwoThreeFiveAndEight() {
        assertEquals(listOf(1, 2, 3, 5, 8),
            SkillRank.entries.zipWithNext { from, to -> SkillAdvancement.cost(from, to) })
        assertEquals(3, SkillAdvancement.cost(SkillRank.UNTRAINED, SkillRank.TRAINED))
        assertEquals(8, SkillAdvancement.cost(SkillRank.TRAINED, SkillRank.ADEPT))
    }

    @Test
    fun normalSkillDcUsesThePlaytestBenchmarksAtEveryLevel() {
        assertEquals(listOf(
            12, 13, 13, 16, 16, 17, 17, 18, 18, 19,
            21, 22, 22, 24, 24, 25, 25, 26, 26, 27,
            29, 30, 30, 31, 31, 32, 32, 34, 34, 35,
        ), (1..30).map(AdvancementRules::normalSkillDc))
    }

    @Test
    fun smallerAwardsKeepTheirOwnBudgetAndTheCurrentTierCap() {
        val heroic = SkillAdvancement.step(5, emptyMap(), listOf(raise(Skill.NATURE, SkillRank.TRAINED)))
        assertEquals(listOf(SkillIncreaseIssue.OverBudget(3, 1)), heroic.issues)
        val paragon = SkillAdvancement.step(15, mapOf(Skill.NATURE to SkillRank.EXPERT),
            listOf(raise(Skill.NATURE, SkillRank.ADEPT)))
        assertEquals(listOf(SkillIncreaseIssue.OverBudget(5, 3)), paragon.issues)
        val epic = SkillAdvancement.step(25, mapOf(Skill.NATURE to SkillRank.ADEPT),
            listOf(raise(Skill.NATURE, SkillRank.MASTER)))
        assertEquals(listOf(SkillIncreaseIssue.OverBudget(8, 5)), epic.issues)
    }

    @Test
    fun aPoolCanBeSplitOrSpentOnSuccessiveRanks() {
        val split = SkillAdvancement.step(3, mapOf(Skill.CULTURE to SkillRank.NOVICE),
            listOf(raise(Skill.CULTURE, SkillRank.TRAINED), raise(Skill.STEALTH, SkillRank.NOVICE)))
        assertEquals(3, split.spent)
        assertEquals(0, split.left)
        assertEquals(emptyList(), split.issues)
        assertFalse(split.needsAttention)

        val successive = SkillAdvancement.step(3, emptyMap(), listOf(raise(Skill.STEALTH, SkillRank.TRAINED)))
        assertEquals(3, successive.spent)
        assertEquals(SkillRank.TRAINED, successive.rankAfter(Skill.STEALTH))

        val paragon = SkillAdvancement.step(11, mapOf(Skill.ARCANA to SkillRank.TRAINED),
            listOf(raise(Skill.ARCANA, SkillRank.EXPERT), raise(Skill.NATURE, SkillRank.TRAINED)))
        assertEquals(listOf(3, 3), paragon.purchases.map { it.cost })
        assertEquals(listOf(SkillIncreaseIssue.OverBudget(6, 5)), paragon.issues)
    }

    @Test
    fun ranksAboveTheTierCapAreFlaggedAndNotApplied() {
        val step = SkillAdvancement.step(3, mapOf(Skill.ARCANA to SkillRank.EXPERT), listOf(raise(Skill.ARCANA, SkillRank.ADEPT)))
        assertEquals(listOf(SkillIncreaseIssue.AboveCap(Skill.ARCANA, SkillRank.ADEPT, SkillRank.EXPERT)), step.issues)
        assertEquals(SkillRank.EXPERT, step.rankAfter(Skill.ARCANA))
        assertEquals(0, step.spent)
    }

    @Test
    fun leftoverPointsKeepALevelOpenOnlyWhileTheyCanBuySomething() {
        val untouched = SkillAdvancement.step(3, emptyMap(), emptyList())
        assertTrue(untouched.canAfford)
        // One point left still buys Novice.
        assertTrue(SkillAdvancement.step(3, mapOf(Skill.ARCANA to SkillRank.NOVICE),
            listOf(raise(Skill.ARCANA, SkillRank.TRAINED))).needsAttention)
        // With no Untrained skill left, one point buys nothing: a Novice promotion costs 2.
        val crowded = Skill.catalog.associateWith { SkillRank.NOVICE }
        val stuck = SkillAdvancement.step(3, crowded, listOf(raise(Skill.ARCANA, SkillRank.TRAINED)))
        assertEquals(1, stuck.left)
        assertFalse(stuck.canAfford)
        assertFalse(stuck.needsAttention)
    }

    @Test
    fun unspentPointsNeverCarryToTheNextMilestone() {
        val steps = SkillAdvancement.replay(starting, mapOf(7 to listOf(raise(Skill.ATHLETICS, SkillRank.EXPERT),
            raise(Skill.STEALTH, SkillRank.NOVICE))))
        assertEquals(3, steps.at(3).left)
        assertEquals(3, steps.at(7).pool)
        assertEquals(listOf(SkillIncreaseIssue.OverBudget(4, 3)), steps.at(7).issues)
    }

    @Test
    fun theRulebookExampleReplaysThroughLevelThirteen() {
        val steps = SkillAdvancement.replay(starting, mapOf(
            3 to listOf(raise(Skill.ATHLETICS, SkillRank.EXPERT)),
            7 to listOf(raise(Skill.ENDURANCE, SkillRank.EXPERT)),
            11 to listOf(raise(Skill.ATHLETICS, SkillRank.ADEPT)),
            13 to listOf(raise(Skill.INSIGHT, SkillRank.EXPERT), raise(Skill.CULTURE, SkillRank.TRAINED))), through = 13)
        assertEquals(listOf(3, 5, 7, 9, 11, 13), steps.map { it.level })
        assertTrue(steps.filter { it.pool > 1 }.all { it.issues.isEmpty() && it.left == 0 })
        assertEquals(SkillRank.ADEPT, steps.last().rankAfter(Skill.ATHLETICS))
        assertEquals(SkillRank.TRAINED, steps.last().rankAfter(Skill.CULTURE))
        assertEquals(SkillRank.TRAINED, steps.last().rankAfter(Skill.ACROBATICS))
    }

    @Test
    fun anEarlierChangeRepricesLaterIncreasesAndKeepsTheirRanks() {
        val later = mapOf(11 to listOf(raise(Skill.ATHLETICS, SkillRank.ADEPT)),
            13 to listOf(raise(Skill.STEALTH, SkillRank.TRAINED), raise(Skill.NATURE, SkillRank.NOVICE)))
        val before = SkillAdvancement.replay(starting, later + (3 to listOf(raise(Skill.ATHLETICS, SkillRank.EXPERT))))
        assertEquals(emptyList(), before.at(11).issues)

        val after = SkillAdvancement.replay(starting, later)
        assertEquals(8, after.at(11).spent)
        assertEquals(listOf(SkillIncreaseIssue.OverBudget(8, 5)), after.at(11).issues)
        // The saved rank still counts, so the problem stays on the one milestone.
        assertEquals(SkillRank.ADEPT, after.at(13).rankBefore(Skill.ATHLETICS))
        assertEquals(emptyList(), after.at(13).issues)
    }

    @Test
    fun anIncreaseTheCharacterAlreadyHasIsFlaggedAtNoCost() {
        val steps = SkillAdvancement.replay(starting + grant(Skill.STEALTH, SkillRank.TRAINED, level = 6),
            mapOf(7 to listOf(raise(Skill.STEALTH, SkillRank.TRAINED))))
        assertEquals(listOf(SkillIncreaseIssue.AlreadyHeld(Skill.STEALTH, SkillRank.TRAINED)), steps.at(7).issues)
        assertEquals(0, steps.at(7).spent)
        // A grant acquired later does not reach back to an earlier milestone.
        assertEquals(SkillRank.UNTRAINED, steps.at(3).rankBefore(Skill.STEALTH))
    }

    private fun entry(id: String, category: EntryCategory, mechanics: Mechanics = Mechanics()) =
        ContentEntry(id, category, Presentation(id), mechanics, Coverage(CoverageStatus.SUPPORTED))

    private val warlord = entry("warlord", EntryCategory.CLASS, Mechanics(
        choices = listOf(ChoiceDefinition.MainAbility("main", listOf(Ability.STRENGTH))),
        grants = listOf(Grant.Proficiency(ModernCreation.CLASS_SKILL_CHOICE, Skill.COMMAND))))
    private val schooled = entry("schooled", EntryCategory.FEAT,
        Mechanics(version = 2, prerequisites = listOf(Prerequisite.Proficiency(Skill.NATURE))))

    private fun resolved(entry: ContentEntry) = ResolvedEntry(entry, PackageRevision("standard", "1"), ContractCodec.fingerprint(entry))

    private fun selected(entry: ContentEntry, instance: String, slot: ChoiceSlotId) =
        EntryChoice(instance, slot, SavedSelection(entry.id, entry.id, "standard", ContractCodec.fingerprint(entry)))

    /** A Warlord with Command, three free Trained skills and optionally a feat taken at [featLevel]. */
    private fun character(level: Int, increases: Map<Int, List<SkillIncrease>> = emptyMap(), featLevel: Int? = null,
        feat: ContentEntry = schooled) =
        CharacterDocument(
            id = "points", savedAt = "2026-11-28T10:00:00Z", identity = CharacterIdentity("Points"), packages = emptyList(),
            level = level,
            abilities = AbilityAllocation(ChoiceSlotId("class", "main", 0), Ability.STRENGTH, mapOf(Ability.STRENGTH to 4,
                Ability.DEXTERITY to 2, Ability.CONSTITUTION to 0, Ability.INTELLIGENCE to 2, Ability.WISDOM to 0,
                Ability.CHARISMA to 1)),
            levels = (1..maxOf(level, increases.keys.maxOrNull() ?: 1)).map { number ->
                LevelDecisions(number,
                    entries = listOfNotNull(
                        selected(warlord, "class", AdvancementRules.classSlot).takeIf { number == 1 },
                        featLevel?.takeIf { it == number }?.let {
                            selected(feat, "feat", requireNotNull(AdvancementRules.rootSlot(it, EntryCategory.FEAT)))
                        }),
                    proficiencies = if (number == 1) {
                        listOf(Skill.ARCANA, Skill.INSIGHT, Skill.STEALTH).mapIndexed { index, skill ->
                            ProficiencyChoice(ModernCreation.freeSkillSlot(index), skill)
                        }
                    } else {
                        emptyList()
                    },
                    skillIncreases = increases[number].orEmpty())
            })

    private fun evaluate(document: CharacterDocument, feat: ContentEntry = schooled): EngineResult {
        val all = listOf(warlord, feat).associateBy { it.id }
        return RulesEngine.evaluate(document, RulesContent(all.mapValues { ContractResult.Available(resolved(it.value)) },
            document.levels.flatMap { it.entries }.associate { it.selection to
                ContractResult.Available(resolved(all.getValue(it.selection.entryId))) }))
    }

    private fun EngineResult.offer(level: Int) = choices.single { it.slot == SkillAdvancement.slot(level) }

    private fun EngineResult.bonus(skill: Skill) =
        assertIs<ContractResult.Available<CalculatedValue>>(displayedSkill(skill)).value.total

    private fun EngineResult.codes(level: Int) =
        diagnostics.filter { it.slot == SkillAdvancement.slot(level) }.map { it.code }

    @Test
    fun reachedIncreasesRaiseRanksAndSkillTotals() {
        val result = evaluate(character(8, mapOf(3 to listOf(raise(Skill.ARCANA, SkillRank.EXPERT)),
            7 to listOf(raise(Skill.NATURE, SkillRank.TRAINED)))))

        assertEquals(SkillRank.EXPERT, result.skillRank(Skill.ARCANA))
        assertEquals(SkillRank.TRAINED, result.skillRank(Skill.NATURE))
        // Half level 4 plus the rank bonus.
        assertEquals(9, result.bonus(Skill.ARCANA))
        assertEquals(7, result.bonus(Skill.NATURE))
        assertEquals(9, assertIs<ContractResult.Available<CalculatedValue>>(result.skill(Skill.ARCANA)).value.total)
        assertEquals(listOf(3, 5, 7), result.skillIncreases.map { it.level })
        assertTrue(listOf(3, 7).all { result.offer(it).filled })
    }

    @Test
    fun anUntouchedOrPartlySpentMilestoneStaysRequired() {
        val result = evaluate(character(8, mapOf(7 to listOf(raise(Skill.CULTURE, SkillRank.NOVICE)))))

        assertTrue(result.offer(3).missing)
        assertTrue(result.offer(7).missing)
        assertEquals(listOf("engine.unspentSkillPoints"), result.codes(3))
        assertEquals("Spend the level 7 Skill Points: 2 left.",
            result.diagnostics.single { it.slot == SkillAdvancement.slot(7) }.message)
        assertEquals(SkillRank.NOVICE, result.skillRank(Skill.CULTURE))
        assertEquals(setOf(Skill.CULTURE), result.noviceSkills.keys)
    }

    @Test
    fun anIllegalMilestoneReportsWhyAndStaysRequired() {
        val result = evaluate(character(8, mapOf(3 to listOf(raise(Skill.ARCANA, SkillRank.ADEPT)),
            7 to listOf(raise(Skill.COMMAND, SkillRank.TRAINED)))))

        assertEquals(listOf("engine.skillRankCap"), result.codes(3))
        assertEquals(listOf("engine.skillRankHeld"), result.codes(7))
        assertTrue(result.offer(3).missing && result.offer(7).missing)
        assertEquals(SkillRank.TRAINED, result.skillRank(Skill.ARCANA))
    }

    @Test
    fun plansAboveTheCharacterLevelStaySavedWithoutEffect() {
        val plans = mapOf(3 to listOf(raise(Skill.ARCANA, SkillRank.EXPERT)), 11 to listOf(raise(Skill.ARCANA, SkillRank.ADEPT)))
        val lowered = character(4, plans)
        val result = evaluate(lowered)

        assertEquals(SkillRank.EXPERT, result.skillRank(Skill.ARCANA))
        assertEquals(listOf(3), result.skillIncreases.map { it.level })
        assertEquals(plans, lowered.skillIncreaseDecisions())
        assertEquals(SkillRank.ADEPT, evaluate(lowered.copy(level = 11)).skillRank(Skill.ARCANA))
        // Grants plus every saved plan price the upcoming milestone without raising the character's level.
        val upcoming = SkillAdvancement.replay(result.skillGrants, lowered.skillIncreaseDecisions()).at(11)
        assertEquals(5, upcoming.spent)
        assertEquals(emptyList(), upcoming.issues)
    }

    @Test
    fun advancedRankPrerequisitesNeedThatRankByTheSelectionLevel() {
        val required = Prerequisite.Proficiency(Skill.ARCANA, SkillRank.EXPERT)
        val expert = entry("expert", EntryCategory.FEAT, Mechanics(version = 2, prerequisites = listOf(required)))
        fun eligibility(level: Int, featLevel: Int, vararg increases: Pair<Int, SkillRank>) = evaluate(
            character(level, increases.associate { (at, rank) -> at to listOf(raise(Skill.ARCANA, rank)) }, featLevel, expert),
            expert).entryEligibility.getValue("feat")

        // Arcana is only Trained here.
        val trained = eligibility(6, featLevel = 6)
        assertEquals(Eligibility.INELIGIBLE, trained.status)
        assertEquals(listOf<UnmetCondition>(UnmetCondition.Failed(required)), trained.unmet)
        assertEquals(Eligibility.ELIGIBLE, eligibility(6, 6, 3 to SkillRank.EXPERT).status)
        // A higher rank also meets the requirement.
        assertEquals(Eligibility.ELIGIBLE, eligibility(12, 12, 3 to SkillRank.EXPERT, 11 to SkillRank.ADEPT).status)
        // A rank bought after the selection does not reach back to it.
        assertEquals(Eligibility.INELIGIBLE, eligibility(8, 6, 7 to SkillRank.EXPERT).status)
        assertEquals(Eligibility.INELIGIBLE, eligibility(8, 2, 3 to SkillRank.EXPERT).status)
    }

    @Test
    fun prerequisiteRanksDefaultToTrainedAndCannotBeLower() {
        fun encode(prerequisite: Prerequisite) = Json.encodeToString(Prerequisite.serializer(), prerequisite)
        val trained = """{"type":"proficiency","skill":"NATURE"}"""
        assertEquals(trained, encode(Prerequisite.Proficiency(Skill.NATURE)))
        assertEquals(Prerequisite.Proficiency(Skill.NATURE), Json.decodeFromString(Prerequisite.serializer(), trained))
        val master = Prerequisite.Proficiency(Skill.NATURE, SkillRank.MASTER)
        assertEquals("""{"type":"proficiency","skill":"NATURE","rank":"MASTER"}""", encode(master))
        assertEquals(master, Json.decodeFromString(Prerequisite.serializer(), encode(master)))
        for (rank in listOf(SkillRank.UNTRAINED, SkillRank.NOVICE)) {
            assertFailsWith<IllegalArgumentException> { Prerequisite.Proficiency(Skill.NATURE, rank) }
        }
    }

    @Test
    fun trainingBoughtWithPointsMeetsTrainedPrerequisitesFromItsLevel() {
        val bought = mapOf(3 to listOf(raise(Skill.NATURE, SkillRank.TRAINED)))
        fun status(document: CharacterDocument) = evaluate(document).entryEligibility.getValue("feat").status

        assertEquals(Eligibility.ELIGIBLE, status(character(6, bought, featLevel = 6)))
        assertEquals(Eligibility.ELIGIBLE, status(character(4, bought, featLevel = 4)))
        // A feat taken before the increase cannot rely on it.
        assertEquals(Eligibility.INELIGIBLE, status(character(6, bought, featLevel = 2)))
        assertEquals(Eligibility.INELIGIBLE,
            status(character(6, mapOf(3 to listOf(raise(Skill.NATURE, SkillRank.NOVICE))), featLevel = 6)))
        val result = evaluate(character(3, bought))
        assertEquals(listOf(SkillAdvancement.slot(3)), result.proficiencies.getValue(Skill.NATURE))
        assertEquals(Skill.catalog, result.choices.single { it.slot == ModernCreation.freeSkillSlot(0) }.skills)
    }

    @Test
    fun increasesSurviveExportAndReopenAndOldSavesStayUnchanged() {
        val document = character(8, mapOf(7 to listOf(raise(Skill.NATURE, SkillRank.TRAINED))))
        val text = ContractCodec.encode(document)

        assertEquals(document, assertIs<ContractResult.Available<CharacterDocument>>(ContractCodec.decode(text)).value)
        assertFalse("skillIncreases" in ContractCodec.encode(character(7)))
        assertFailsWith<IllegalArgumentException> {
            LevelDecisions(3, skillIncreases = listOf(raise(Skill.NATURE, SkillRank.NOVICE), raise(Skill.NATURE, SkillRank.TRAINED)))
        }
    }

    @Test
    fun retiredPoolsMigrateOnDecodeWithoutDroppingOtherDecisions() {
        val purchase = listOf(raise(Skill.NATURE, SkillRank.TRAINED))
        val saved = character(8, mapOf(4 to purchase), featLevel = 4)
        fun reopen(document: CharacterDocument) = assertIs<ContractResult.Available<CharacterDocument>>(
            ContractCodec.decode(ContractCodec.encode(document))).value

        val migrated = reopen(saved)
        assertEquals(mapOf(3 to purchase), migrated.skillIncreaseDecisions())
        assertEquals(saved.levels.single { it.level == 4 }.entries, migrated.levels.single { it.level == 4 }.entries)
        assertEquals(SkillRank.TRAINED, evaluate(migrated).skillRank(Skill.NATURE))
        assertEquals(migrated, reopen(migrated))

        val withDestination = character(8, mapOf(3 to listOf(raise(Skill.ARCANA, SkillRank.EXPERT)), 4 to purchase))
        assertEquals(withDestination, reopen(withDestination))
    }

    @Test
    fun editingReplacesAMilestoneAndRejectsIllegalSpending() = synchronous {
        val operations = operations()
        suspend fun apply(document: CharacterDocument, level: Int, vararg increases: SkillIncrease) =
            operations.apply(document, BuilderEdit.SkillIncreases(level, increases.toList()))
        val start = character(7)

        val bought = apply(start, 3, raise(Skill.ARCANA, SkillRank.EXPERT))
        assertTrue(bought.applied)
        assertEquals(SkillRank.EXPERT, bought.state.rules.skillRank(Skill.ARCANA))

        for (rejected in listOf(
            apply(start, 5, raise(Skill.ARCANA, SkillRank.EXPERT)),
            apply(start, 3, raise(Skill.NATURE, SkillRank.EXPERT)),
            apply(start, 3, raise(Skill.ARCANA, SkillRank.ADEPT)),
            apply(start, 3, raise(Skill.COMMAND, SkillRank.TRAINED)),
            apply(start, 3, raise(Skill.PERCEPTION, SkillRank.NOVICE)),
        )) {
            assertFalse(rejected.applied)
            assertEquals(start, rejected.state.document)
        }

        val cleared = apply(bought.state.document, 3)
        assertTrue(cleared.applied)
        assertEquals(emptyMap(), cleared.state.document.skillIncreaseDecisions())
    }

    @Test
    fun anUpcomingMilestoneCanBePlannedAndEarlierEditsCanBreakIt() = synchronous {
        val operations = operations()
        val first = operations.apply(character(3), BuilderEdit.SkillIncreases(3, listOf(raise(Skill.ARCANA, SkillRank.EXPERT))))
        val planned = operations.apply(first.state.document,
            BuilderEdit.SkillIncreases(11, listOf(raise(Skill.ARCANA, SkillRank.ADEPT))))
        assertTrue(planned.applied)
        assertEquals(3, planned.state.document.level)

        // Clearing level 3 is allowed even though it leaves the level 11 plan over budget.
        val cleared = operations.apply(planned.state.document, BuilderEdit.SkillIncreases(3, emptyList()))
        assertTrue(cleared.applied)
        val reopened = SkillAdvancement.replay(cleared.state.rules.skillGrants,
            cleared.state.document.skillIncreaseDecisions()).at(11)
        assertEquals(listOf(SkillIncreaseIssue.OverBudget(8, 5)), reopened.issues)
    }

    private suspend fun operations(): BuilderOperations {
        val definitions = listOf(warlord, schooled)
        val source = object : ContentSource {
            override suspend fun listPackages() = ContractResult.Available(listOf(PackageManifest(
                id = "standard", revision = "1", title = "Standard", indexes = listOf("index"), chunks = listOf("chunk"))))
            override suspend fun loadIndex(packageId: String, indexId: String) = ContractResult.Available(ContentIndex(
                definitions.map { EntryMetadata(it.id, it.category, it.presentation.title, "chunk") }))
            override suspend fun loadChunk(packageId: String, chunkId: String) =
                ContractResult.Available(EntryChunk("chunk", definitions))
        }
        return BuilderOperations(assertIs<ContractResult.Available<ContentCatalog>>(
            ContentCatalog.open(source, "standard", emptyList())).value)
    }

    private fun synchronous(block: suspend () -> Unit) {
        var completed = false
        block.startCoroutine(object : Continuation<Unit> {
            override val context = EmptyCoroutineContext
            override fun resumeWith(result: Result<Unit>) {
                result.getOrThrow()
                completed = true
            }
        })
        assertTrue(completed)
    }
}
