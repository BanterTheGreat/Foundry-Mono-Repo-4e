package dev.modern4e.builder

enum class Eligibility { ELIGIBLE, INELIGIBLE, INCOMPLETE, UNRESOLVED }

/** Why a condition could not be checked; the candidate stays unproven rather than failed. */
enum class UncheckedReason {
    /** A required definition or calculation is unavailable (`engine.prerequisiteUnavailable`). */
    DEFINITIONS_UNAVAILABLE,
    /** A legacy class has no shared source/proficiency facts (`engine.classFactsUnavailable`). */
    CLASS_FACTS_UNAVAILABLE,
    /** Ancestry size is missing or ambiguous (`engine.sizeFactsUnavailable`). */
    SIZE_FACTS_UNAVAILABLE,
    /** A selected power has no structured profile (`engine.selectedFactsUnavailable`). */
    SELECTED_FACTS_UNAVAILABLE,
    /** The condition depends on the candidate itself or on unavailable history (`engine.prerequisiteDependency`). */
    DEPENDENCY,
}

/**
 * One prerequisite or access condition a candidate fails, could not be checked against, or that awaits adaptation.
 * Callers decide and explain from these; the matching diagnostics are only for presentation.
 */
sealed class UnmetCondition {
    /** A supported leaf is provably false (`engine.prerequisite`). */
    data class Failed(val leaf: Prerequisite) : UnmetCondition()
    /** A campaign condition denies access (`engine.unavailableCondition`). */
    data class Unavailable(val leaf: Prerequisite.Unavailable) : UnmetCondition()
    /** An authored condition is known but not decidable by the engine (`engine.unresolvedCondition`). */
    data class Unresolved(val leaf: Prerequisite.Unresolved) : UnmetCondition()
    /** Imported prerequisite text still needs adaptation (`engine.unadaptedPrerequisite`). */
    data class Unadapted(val leaf: Prerequisite.Unadapted) : UnmetCondition()
    /** The facts needed for a condition could not be established. */
    data class Unchecked(val reason: UncheckedReason) : UnmetCondition()
}

/**
 * A reason a saved decision does not fit its slot. [EngineResult.slotIssues] carries these for editors to decide
 * rejection; the matching diagnostics stay the presentation surface.
 */
sealed class SlotIssue {
    /** The decision is recorded at the wrong level (`engine.replacementTiming` as invalid, `engine.valueTiming`). */
    data object Timing : SlotIssue()
    /** The saved [value] is no longer offered, is already known, or repeats (`engine.valueOption`). */
    data class InvalidOption(val value: String) : SlotIssue()
    /** The saved decision has no active granting source or slot (`engine.orphanValue`). */
    data object Orphan : SlotIssue()
    /** [count] selections remain unmade in this choice set (`engine.selectionRemaining`). */
    data class Remaining(val count: Int) : SlotIssue()
}

/** [unmet] is the typed account of the conditions behind [status]; it is not serialized. */
@kotlinx.serialization.Serializable
data class EntryEligibility(
    val entryId: String,
    val status: Eligibility,
    val diagnostics: List<Diagnostic>,
    @kotlinx.serialization.Transient val unmet: List<UnmetCondition> = emptyList(),
)

/** How a slot offer's candidate entries are produced. */
enum class SlotListing {
    /** The engine evaluates the candidates into [EngineChoice.entries] on every evaluation. */
    INLINE,
    /** Candidates come from the catalog only when asked for, through [BuilderOptionListing]; `entries` stays empty. */
    DEFERRED,
}

/**
 * A slot offer: a slot the rules present for a decision. Inner offers (opened by an entry) list their options
 * inline; root offers (opened by the advancement schedule) carry a [category] and a deferred listing.
 * Options include ineligible/unknown entries; interfaces filter ELIGIBLE by default.
 *
 * [category], [required], [filled] and [listing] are not serialized, so the web JSON keeps its shape.
 */
@kotlinx.serialization.Serializable
data class EngineChoice(
    val slot: ChoiceSlotId,
    val entries: List<EntryEligibility> = emptyList(),
    val skills: List<Skill> = emptyList(),
    val abilities: List<Ability> = emptyList(),
    val optional: Boolean = false,
    val acquisitionLevel: Int? = null,
    val values: List<ValueOption> = emptyList(),
    val valueKind: FactKind? = null,
    /** The rank a skill slot grants; null for other offers. A skill slot can be offered before it has options. */
    @kotlinx.serialization.Transient val skillRank: SkillRank? = null,
    /** What a root offer decides; null for inner offers. */
    @kotlinx.serialization.Transient val category: SlotCategory? = null,
    /** Whether the character is incomplete until this slot holds a decision. */
    @kotlinx.serialization.Transient val required: Boolean = false,
    /** Whether the slot holds a saved decision; an ability increase counts only when it is a valid pair of increases. */
    @kotlinx.serialization.Transient val filled: Boolean = false,
    @kotlinx.serialization.Transient val listing: SlotListing = SlotListing.INLINE,
) {
    /** A required slot still waiting for its decision. */
    val missing: Boolean get() = required && !filled
}

@kotlinx.serialization.Serializable
data class EngineEntry(val instanceId: String, val slot: ChoiceSlotId, val definition: ResolvedEntry, val granted: Boolean)

data class EngineResult(
    val statistics: Map<ModifierTarget, StatisticCalculation>,
    val entries: List<EngineEntry>,
    val choices: List<EngineChoice>,
    val proficiencies: Map<Skill, List<ChoiceSlotId>>,
    val coverage: Map<String, Coverage>,
    val diagnostics: List<Diagnostic>,
    val conditionalModifiers: List<ConditionalContribution> = emptyList(),
    val entryEligibility: Map<String, EntryEligibility> = emptyMap(),
    val selectionSets: List<SelectionSetResult> = emptyList(),
    val overviewAbilityTotals: Map<Ability, Int> = emptyMap(),
    val equipmentProficiencies: Map<String, List<ChoiceSlotId>> = emptyMap(),
    val facts: List<StructuredFact> = emptyList(),
    internal val overviewStatistics: Map<Statistic, ContractResult<CalculatedValue>> = emptyMap(),
    /** Typed reasons saved decisions do not fit their slots, keyed by the slot their diagnostics name. */
    val slotIssues: Map<ChoiceSlotId, List<SlotIssue>> = emptyMap(),
    /** Definitions of occurrences a saved replacement retired, from the occurrence timeline; full evaluations only. */
    internal val retired: List<ContentEntry> = emptyList(),
    /** Skills held at Novice, keyed like [proficiencies], which lists the skills held at Trained or higher. */
    val noviceSkills: Map<Skill, List<ChoiceSlotId>> = emptyMap(),
    /** The ranks starting choices, features and feats give, with the level each applies from; not serialized. */
    val skillGrants: List<SkillGrant> = emptyList(),
    /** Every Skill Increase milestone the character has reached, priced from its saved increases; not serialized. */
    val skillIncreases: List<SkillIncreaseStep> = emptyList(),
) {
    fun ability(ability: Ability) = statistics.getValue(ModifierTarget(Statistic.ABILITY_POINTS, ability = ability)).value
    fun skill(skill: Skill) = statistics.getValue(skillTarget(skill.catalogSkill())).value

    /** The highest rank any active source or Skill Increase gives [skill]. */
    fun skillRank(skill: Skill): SkillRank {
        val current = skill.catalogSkill()
        val granted = when (current) {
            in proficiencies -> SkillRank.TRAINED
            in noviceSkills -> SkillRank.NOVICE
            else -> SkillRank.UNTRAINED
        }
        // Expert and above come only from increases; grants after the last milestone stop at Trained.
        return maxOf(granted, skillIncreases.lastOrNull()?.rankAfter(current) ?: SkillRank.UNTRAINED)
    }

    /** Show known defense totals while the character has unfinished choices. */
    fun displayedDefense(statistic: Statistic): ContractResult<CalculatedValue> {
        require(statistic in defenseStatistics)
        return displayedStatistic(statistic)
    }

    /** Show totals from known inputs while choices elsewhere on the sheet are unfinished. */
    fun displayedStatistic(statistic: Statistic): ContractResult<CalculatedValue> =
        overviewStatistics[statistic] ?: statistics[ModifierTarget(statistic)]?.value
            ?: ContractResult.Unavailable(listOf(diagnostic("missingBase", DiagnosticKind.INCOMPLETE_AUTOMATION,
                "$statistic has no calculation.")))

    /**
     * A skill's total bonus from known inputs: floored half level, the rank bonus and the skill's other bonuses.
     * No ability is included, because the approach picks one when the check is made.
     *
     * @param skill the skill that fits the task.
     * @param rank the committed rank, or a picker's draft rank.
     */
    fun displayedSkill(skill: Skill, rank: SkillRank = skillRank(skill)): ContractResult<CalculatedValue> {
        val current = skill.catalogSkill()
        val rankKey = skillRankKey(current)
        val known = statistics.getValue(skillTarget(current)).modifiers.map { it.contribution }.filter { it.sourceKey != rankKey }
        val source = proficiencies[current]?.firstOrNull() ?: noviceSkills[current]?.firstOrNull()
        return ModifierCalculator.calculate(skillBase(), skillTraining(current, rank, source) + known).value
    }
}

private val partialStatistics = setOf(Statistic.SPEED, Statistic.HIT_POINTS, Statistic.HEALING_SURGES)

/** The contributor label for the rank bonus, which interfaces show beside the rank instead. */
const val SKILL_RANK_LABEL = "Skill rank"

private fun Skill.catalogSkill(): Skill = requireNotNull(current) { "$title is not a 2.0 skill." }

private fun skillTarget(skill: Skill) = ModifierTarget(Statistic.SKILL_CHECK, skill = skill)

/** Every skill total starts from nothing; all of it comes from named contributions. */
private fun skillBase() = ContractResult.Available(CalculatedValue(0, emptyList()))

private fun skillRankKey(skill: Skill) = "modern.skill-rank:$skill"

private fun skillTraining(skill: Skill, rank: SkillRank, source: ChoiceSlotId?): List<ModifierContribution> =
    if (rank == SkillRank.UNTRAINED) emptyList() else listOf(ModifierContribution(
        TypedModifier(skillTarget(skill), ModifierOperation.ADD, rank.bonus, BonusType.PROFICIENCY),
        SKILL_RANK_LABEL, skillRankKey(skill), source))

/** Shared baseline choice identities match the portable v1 fixtures. */
object ModernCreation {
    val environments = linkedMapOf(
        "nomadic" to listOf(Skill.DIPLOMACY, Skill.ACROBATICS, Skill.MEDICINE, Skill.NATURE),
        "rural" to listOf(Skill.CRAFTING, Skill.RELIGION, Skill.DIPLOMACY, Skill.PERCEPTION),
        "wilderness" to listOf(Skill.CRAFTING, Skill.NATURE, Skill.ACROBATICS, Skill.MEDICINE),
        "urban" to listOf(Skill.BLUFF, Skill.SOCIETY, Skill.INSIGHT, Skill.INTIMIDATE),
        "secluded" to listOf(Skill.CRAFTING, Skill.ARCANA, Skill.RELIGION, Skill.SOCIETY),
    )
    val upbringings = linkedMapOf(
        "academic" to listOf(Skill.ARCANA, Skill.SOCIETY, Skill.CRAFTING, Skill.MEDICINE),
        "militaristic" to listOf(Skill.ENDURANCE, Skill.MEDICINE, Skill.ATHLETICS, Skill.DIPLOMACY),
        "lawless" to listOf(Skill.STEALTH, Skill.THIEVERY, Skill.INTIMIDATE, Skill.INSIGHT),
        "labor" to listOf(Skill.ATHLETICS, Skill.CRAFTING, Skill.ENDURANCE, Skill.PERCEPTION),
        "spiritual" to listOf(Skill.RELIGION, Skill.DIPLOMACY, Skill.MEDICINE, Skill.NATURE),
        "creative" to listOf(Skill.BLUFF, Skill.ACROBATICS, Skill.CRAFTING, Skill.DIPLOMACY),
    )

    /**
     * The 2.0 playtest turns Environment and Upbringing and their skill grants off. Their data and
     * implementation stay, and saved background decisions remain in the file without effect.
     */
    val BACKGROUNDS_ENABLED: Boolean = false

    /** The choice or grant ID a class uses for its Trained skill. */
    const val CLASS_SKILL_CHOICE = "modern4e.choice.class-skill"

    /** The choice ID a theme uses for its Novice skill. */
    const val THEME_SKILL_CHOICE = "modern4e.choice.theme-skill"

    /** Trained skills chosen freely, in addition to the class skill. */
    const val FREE_SKILL_COUNT = 4

    /** The class skill and the free skills; the theme's Novice pick is offered only once all are held. */
    const val STARTING_TRAINED_SKILLS = FREE_SKILL_COUNT + 1

    /** The slot of one freely chosen Trained skill. */
    fun freeSkillSlot(ordinal: Int) = ChoiceSlotId("creation", "free-skill", ordinal)

    /** Stable across saves and package reordering; grantId is scoped to its parent occurrence. */
    fun grantInstance(parent: String, grantId: String) = "grant:${parent.length}:$parent:${grantId.length}:$grantId"
}

/** Pure proof engine. No IO, clocks, ID generators, scripts, or vanilla score conversion. */
object RulesEngine {
    fun evaluate(document: CharacterDocument, content: RulesContent): EngineResult =
        Evaluation(document.atLevel(document.level), content).run()

    /** Candidate validation activates the same mechanics without evaluating unrelated offered choices or totals. */
    internal fun evaluateChoice(document: CharacterDocument, content: RulesContent, instanceId: String): EngineResult =
        Evaluation(document.atLevel(document.level), content, targetInstance = instanceId).run()

    /** A picker may reuse activation and selection-time facts for mechanically passive root feats. */
    internal fun prepareFeatChoices(document: CharacterDocument, level: Int, slot: ChoiceSlotId) =
        PreparedFeatChoices(document.atLevel(document.level), level, slot)

    /** A picker may judge plain class powers against one activation of the character with the slot empty. */
    internal fun preparePowerChoices(document: CharacterDocument, level: Int, slot: ChoiceSlotId) =
        PreparedPowerChoices(document.atLevel(document.level), level, slot)
}

internal data class PreparedFeatChoice(val eligibility: EntryEligibility, val diagnostics: List<Diagnostic>)

/**
 * Conservative list fast path. A passive feat cannot change character facts, so the character
 * with this slot removed is activated once. Exact content snapshots and historical exclusions
 * remain part of the cache key; active feats and ambiguous documents use normal candidate activation.
 */
internal class PreparedFeatChoices(
    private val document: CharacterDocument,
    private val level: Int,
    private val slot: ChoiceSlotId,
) {
    /** The character as the slot sees it before it is filled; its content is prepared once and extended per candidate. */
    internal val baseline = document.copy(levels = document.levels.map { decisions ->
        decisions.copy(entries = decisions.entries.filterNot { it.slot == slot })
    })

    /**
     * Identifies a content snapshot without deep-hashing every definition on each lookup. The hash covers only
     * entry IDs and the selection count, which equal snapshots always share; equality is still full [RulesContent]
     * equality, so a coarser hash can only cost a comparison, never return another snapshot's activation.
     */
    private class ContentKey(val content: RulesContent) {
        private val hash = content.entries.keys.hashCode() * 31 + content.selections.size

        override fun hashCode() = hash

        override fun equals(other: Any?) = other is ContentKey && other.content == content
    }

    private val prepared = linkedMapOf<ContentKey, Evaluation>()
    internal var factPreparations = 0
        private set

    private companion object {
        /** Most retained activations; each holds a whole evaluated character, so the cache stays bounded. */
        const val MAX_PREPARED = 48
    }

    fun check(definition: ResolvedEntry, content: RulesContent, instanceId: String): PreparedFeatChoice? {
        val entry = definition.entry
        val mechanics = entry.mechanics
        val root = slot.ordinal == 0 && slot.choiceId == "feat" &&
            AdvancementRules.rootCategory(level, slot) == EntryCategory.FEAT
        if (!root || level !in 1..document.level || document.levels.none { it.level == level } || entry.category != EntryCategory.FEAT ||
            EffectProfile.of(entry).kind != EffectKind.PASSIVE) {
            return null
        }
        if (document.levels.any { decisions -> decisions.replacements.any { it.replaces == slot } ||
                decisions.proficiencies.any { it.slot == slot } || decisions.values.any { it.slot == slot } }) {
            return null
        }
        val saved = baseline.levels.flatMap { decisions -> decisions.entries.map { it.selection } +
            decisions.replacements.map { it.replacement.selection } } + baseline.equipment.filter { it.equipped }.map { it.selection }
        val factsContent = content.copy(selections = content.selections.filterKeys { it in saved })
        val key = ContentKey(factsContent)
        val facts = prepared[key] ?: Evaluation(baseline, factsContent, targetInstance = "").also {
            it.run()
            factPreparations++
            prepared[key] = it
            // Snapshots differ by the prerequisite entries a feat references: about 30 distinct sets cover the
            // whole production feat list, so a smaller cap evicts and re-runs activations while the list is checked.
            if (prepared.size > MAX_PREPARED) {
                prepared.remove(prepared.keys.first())
            }
        }
        if (!facts.canCheckPassiveFeat(entry, instanceId, slot)) {
            return null
        }
        val eligibility = facts.passiveFeatEligibility(entry, slot, level)
        val selection = SavedSelection(entry.id, entry.presentation.title, definition.supplier.packageId, definition.fingerprint)
        val resolved = content.selections[selection] ?: return null
        if (resolved !is ContractResult.Available || resolved.value.entry != entry) {
            return null
        }
        val diagnostics = resolved.diagnostics.map { it.copy(slot = slot, entryId = entry.id) }.toMutableList()
        if (entry.coverage.status != CoverageStatus.SUPPORTED) {
            diagnostics += coverageDiagnostic(entry, slot)
        }
        diagnostics += mechanics.unsupported.map { diagnostic("unsupportedMechanic", DiagnosticKind.INCOMPLETE_AUTOMATION,
            it, slot, entry.id) }
        diagnostics += eligibility.diagnostics
        return PreparedFeatChoice(eligibility, diagnostics.distinct())
    }
}

/**
 * Conservative list fast path for a pool slot's plain powers. The pool itself is already filtered by class and
 * level; a power whose only mechanics are its profile, usage limit and always/level/class-reference access
 * cannot change any character fact. The character with this slot emptied is therefore activated once, and each
 * candidate is judged by the ordinary eligibility code against that activation, which supplies the repeat limit
 * and the pool, level and class checks. Powers with prerequisites of their own (such as a skill proficiency),
 * any other mechanics, or any slot, instance or dependency conflict return null for normal candidate activation.
 * `content` must be prepared from [baseline], and the same instance must be passed for a whole list.
 */
internal class PreparedPowerChoices(
    private val document: CharacterDocument,
    private val level: Int,
    private val slot: ChoiceSlotId,
) {
    /** The character as the pool sees it before this slot is filled; prepare list content from this document. */
    val baseline = document.copy(levels = document.levels.map { decisions ->
        decisions.copy(entries = decisions.entries.filterNot { it.slot == slot })
    })
    private var prepared: Pair<RulesContent, Evaluation>? = null
    internal var baselinePreparations = 0
        private set

    /** [resolution] is the saved selection resolved exactly as candidate activation would resolve it. */
    fun check(definition: ResolvedEntry, resolution: ContractResult<ResolvedEntry>, content: RulesContent,
        instanceId: String): PreparedFeatChoice? {
        val entry = definition.entry
        val resolved = (resolution as? ContractResult.Available)?.value
        if (!plainPower(entry, content) || resolved == null || resolved.entry != entry) {
            return null
        }
        val facts = prepared?.takeIf { it.first == content }?.second ?: Evaluation(baseline, content, targetInstance = "").also {
            it.run()
            baselinePreparations++
            prepared = content to it
        }
        if (!facts.canCheckPassivePower(entry, instanceId, slot)) {
            return null
        }
        val eligibility = facts.passivePowerEligibility(entry, slot, level)
        val diagnostics = (resolution as ContractResult.Available).diagnostics.map { it.copy(slot = slot, entryId = entry.id) }.toMutableList()
        if (entry.coverage.status != CoverageStatus.SUPPORTED) {
            diagnostics += coverageDiagnostic(entry, slot)
        }
        diagnostics += entry.mechanics.unsupported.map { diagnostic("unsupportedMechanic", DiagnosticKind.INCOMPLETE_AUTOMATION,
            it, slot, entry.id) }
        diagnostics += eligibility.diagnostics
        return PreparedFeatChoice(eligibility, diagnostics.distinct())
    }

    /** Powers whose mechanics are exactly a profile plus always/level/class-reference access. */
    private fun plainPower(entry: ContentEntry, content: RulesContent): Boolean {
        val mechanics = entry.mechanics
        if (level !in 1..document.level || document.levels.none { it.level == level } || content.diagnostics.isNotEmpty() ||
            entry.category != EntryCategory.POWER || EffectProfile.of(entry).kind != EffectKind.PLAIN_POWER) {
            return false
        }
        if (document.levels.any { decisions -> decisions.replacements.any { it.replaces == slot } ||
                decisions.proficiencies.any { it.slot == slot } || decisions.values.any { it.slot == slot } }) {
            return false
        }
        val classReference = { leaf: Prerequisite.Entry ->
            (content.entries[leaf.entryId] as? ContractResult.Available)?.value?.entry?.category == EntryCategory.CLASS
        }
        return mechanics.access?.leaves().orEmpty().all {
            it is Prerequisite.Always || it is Prerequisite.Level || it is Prerequisite.Entry && classReference(it)
        } && mechanics.prerequisites.flatMap { it.leaves() }.all { it is Prerequisite.Always || it is Prerequisite.Level }
    }
}

private class Evaluation(
    private val document: CharacterDocument,
    private val content: RulesContent,
    private val factsOnly: Boolean = false,
    private val targetInstance: String? = null,
) {
    private val selectionTimeFacts by lazy {
        SelectionTimeFacts(document, content, entries, grantReplacementSlots, decisionLevels) { snapshot ->
            Evaluation(snapshot, content, factsOnly = true).also { it.run() }
        }
    }
    /** Activation, acquisition levels and retirements; the evaluation reports and judges what it activated. */
    private val timeline = OccurrenceTimeline.of(document, content)
    private val diagnostics = content.diagnostics.toMutableList()
    private val blockers = content.diagnostics.filter { it.kind == DiagnosticKind.UNRESOLVED_CONTENT }.toMutableList()
    /** Blockers that only mark an unfilled entry slot; they hide unknown effects from totals but not from known facts. */
    private val unfilledChoiceBlockers = mutableSetOf<Diagnostic>()
    /** Choice sets (source occurrence, choice ID) whose active overrides disagree, so no candidate can be proven. */
    private val overrideConflicts = timeline.overrideConflicts
    /** Typed slot issues recorded beside their diagnostics, published as [EngineResult.slotIssues]. */
    private val slotIssues = linkedMapOf<ChoiceSlotId, MutableList<SlotIssue>>()
    private val entries = mutableListOf<EngineEntry>()
    private val choices = linkedMapOf<ChoiceSlotId, ChoiceDefinition>()
    private val grantReplacementSlots = timeline.substitutionChoices
    private val modifiers = mutableListOf<ModifierContribution>()
    private val proficiencies = linkedMapOf<Skill, MutableList<ChoiceSlotId>>()
    private val noviceSkills = linkedMapOf<Skill, MutableList<ChoiceSlotId>>()
    private var skillGrants = emptyList<SkillGrant>()
    private var skillSteps = emptyList<SkillIncreaseStep>()
    private val equipmentProficiencies = linkedMapOf<String, MutableList<ChoiceSlotId>>()
    private val choiceAcquisitionLevels = timeline.choiceLevels
    private val sets = mutableListOf<SelectionSetResult>()
    private val usedProficiencies = mutableSetOf<ProficiencyChoice>()
    private val valueDecisions = document.levels.sortedBy { it.level }.flatMap { it.values }
    private val facts = mutableListOf<StructuredFact>()
    private val selectedValues = mutableListOf<ValueChoice>()
    private val valueOptions = linkedMapOf<ChoiceSlotId, List<ValueOption>>()
    private val entryDecisions = judgeReplacements()
    private val decisionLevels = timeline.decisionLevels.toMutableMap()

    /**
     * Judge each replacement the timeline replayed; a retirement stands even when its timing is invalid, so the
     * saved history stays visible. Returns the effective entry decisions.
     */
    private fun judgeReplacements(): List<EntryChoice> {
        for ((row, change, retirement) in timeline.replacements) {
            if (retirement == null) {
                invalid("replacementTarget", "Replacement needs an existing power occurrence and the same persistent slot.",
                    change.replaces, change.replacement.selection.entryId)
                continue
            }
            if (retirement.replacementDefinition.entry.mechanics.powerProfile?.level?.let { it > row.level } == true) {
                invalid("replacementAcquisition", "A replacement power cannot exceed its recorded replacement level.",
                    change.replaces, change.replacement.selection.entryId)
            }
            if (change.kind == ReplacementKind.RETRAINING) {
                diagnostics += diagnostic("replacementTiming", DiagnosticKind.INCOMPLETE_AUTOMATION,
                    "Retraining allowances are not specified by the local advancement rules.",
                    change.replaces, change.replacement.selection.entryId)
            } else {
                val acquired = retirement.firstChosenAt
                val profile = retirement.retiredDefinition.entry.mechanics.powerProfile
                val classInstances = document.levels.flatMap { it.entries }.filter {
                    it.slot == AdvancementRules.classSlot
                }.map { it.instanceId }
                if (!AdvancementRules.replacesDailyAttack(row.level) || acquired == null || acquired >= row.level ||
                    change.replaces.sourceInstanceId !in classInstances || profile?.powerKind != "ATTACK" || profile.usage != "DAILY" ||
                    row.replacements.count { it.kind == ReplacementKind.PROGRESSION } > 1) {
                    invalid("replacementTiming", "Replace one earlier class daily attack at levels 9, 15 and 19.",
                        change.replaces, change.replacement.selection.entryId)
                    issue(change.replaces, SlotIssue.Timing)
                }
            }
        }
        return timeline.decisions
    }
    private val proficiencyDecisions = document.levels.sortedBy { it.level }.flatMap { it.proficiencies }
    private val abilityValues = linkedMapOf<Ability, StatisticCalculation>()
    private val abilityFacts = linkedMapOf<Ability, StatisticCalculation>()
    private val overviewAbilityTotals = linkedMapOf<Ability, Int>()
    private val overviewAbilityValues = linkedMapOf<Ability, ContractResult<CalculatedValue>>()
    private val proficiencySelectionRules by lazy { ProficiencySelectionRules(document, entries, proficiencies) }

    /** Never reuse activation when the candidate would create an instance or definition conflict. */
    fun canCheckPassiveFeat(entry: ContentEntry, instanceId: String, slot: ChoiceSlotId): Boolean =
        slot !in choices && slot !in grantReplacementSlots && entries.none {
            it.slot == slot || it.instanceId == instanceId || it.definition.entry.id == entry.id && it.definition.entry != entry
        }

    /** Uses exactly the ordinary eligibility implementation, including historical self-benefit exclusion. */
    fun passiveFeatEligibility(entry: ContentEntry, slot: ChoiceSlotId, level: Int): EntryEligibility {
        decisionLevels[slot] = level
        return eligibility(entry, slot, entries.map { it.definition.entry.id }.toSet())
    }

    /**
     * A plain power can be judged here only for an empty, offered, ordinary pool slot, with no occurrence or
     * definition conflict and no other counted occurrence whose requirements would be excluded as depending on it.
     */
    fun canCheckPassivePower(entry: ContentEntry, instanceId: String, slot: ChoiceSlotId): Boolean {
        val source = choices[slot] as? ChoiceDefinition.Entries ?: return false
        if (slot in grantReplacementSlots || entry.id !in source.entryIds || source.collection != null ||
            source.requiresCollection != null || source.constraints.any { it.type == "notKnown" }) {
            return false
        }
        if (entries.any { it.slot == slot || it.instanceId == instanceId || it.definition.entry.id == entry.id && it.definition.entry != entry }) {
            return false
        }
        return entries.filter { !it.granted || it.slot in grantReplacementSlots }.none { other ->
            val mechanics = other.definition.entry.mechanics
            (mechanics.prerequisites + listOfNotNull(mechanics.access)).flatMap { it.leaves() }
                .any { selectionTimeFacts.selfDependency(entry, it) }
        }
    }

    /** Uses exactly the ordinary eligibility implementation, as if the candidate were selected at [level]. */
    fun passivePowerEligibility(entry: ContentEntry, slot: ChoiceSlotId, level: Int): EntryEligibility {
        decisionLevels[slot] = level
        return eligibility(entry, slot, entries.map { it.definition.entry.id }.toSet())
    }

    fun run(): EngineResult {
        for (slot in timeline.repeatedSlots) {
            invalid("duplicateSlot", "Multiple decisions occupy the same choice slot.", slot)
            blockers += diagnostics.last()
        }
        if (document.level > AdvancementRules.LAST_ENFORCED_LEVEL) {
            diagnostics += diagnostic("progressionUnsupported", DiagnosticKind.INCOMPLETE_AUTOMATION,
                "Epic feats, powers and destinies remain unavailable.")
        }
        reportActivation()
        choices += timeline.choices
        validateSelectionSets()
        for ((id, occurrences) in entries.groupBy { it.definition.entry.id }) {
            if (occurrences.map { it.definition.entry }.distinct().size > 1) {
                val error = diagnostic("conflictingDefinitions", DiagnosticKind.UNRESOLVED_CONTENT,
                    "Conflicting definitions for $id.", entryId = id)
                diagnostics += error
                blockers += error
            }
        }
        baselineProficiencies()
        val skillChoices = choices.mapNotNull { (slot, definition) ->
            (definition as? ChoiceDefinition.Proficiencies)?.let { slot to it }
        }
        // Starting skills resolve first, so a duplicate is reported against the later source.
        for ((slot, definition) in skillChoices.filter { it.second.rank == SkillRank.TRAINED }
            .sortedBy { !isStartingSkillSlot(it.first) }) {
            applyProficiency(slot, definition.skills)
        }
        // Novice options depend on the finished set of starting Trained skills.
        for ((slot, definition) in skillChoices.filter { it.second.rank == SkillRank.NOVICE }) {
            applyNovice(slot, definition)
        }
        applySkillIncreases()
        for (decision in entryDecisions.filter { it !in timeline.used }) {
            invalid("orphanEntry", "Choice has no active granting source or supported root slot.", decision.slot, decision.selection.entryId)
        }
        for (decision in proficiencyDecisions.filter { it !in usedProficiencies && !isInertSkillDecision(it.slot) }) {
            invalid("orphanProficiency", "Proficiency choice has no active granting source.", decision.slot)
        }
        for (adjustment in document.manualAdjustments) {
            modifiers += ModifierContribution(adjustment.modifier, "Manual Adjustment", "manual:${adjustment.id}")
        }
        calculateEquipmentProficiencies()
        calculateValueChoices()
        calculateAbilities()
        if (factsOnly) {
            return EngineResult(emptyMap(), entries.toList(), emptyList(), proficiencies.mapValues { it.value.toList() },
                entries.associate { it.instanceId to it.definition.entry.coverage }, diagnostics.distinct(),
                slotIssues = slotIssues.mapValues { it.value.toList() }, skillIncreases = skillSteps)
        }
        val entryIds = entries.map { it.definition.entry.id }.toSet()
        val selectedEligibility = entries.filter { (!it.granted || it.slot in grantReplacementSlots) &&
            (targetInstance == null || it.instanceId == targetInstance) }.associate { entry ->
            entry.instanceId to eligibility(entry.definition.entry, entry.slot, entryIds)
        }
        diagnostics += selectedEligibility.values.flatMap { it.diagnostics }
        if (targetInstance != null) {
            return EngineResult(emptyMap(), entries.toList(), emptyList(), proficiencies.mapValues { it.value.toList() },
                entries.associate { it.instanceId to it.definition.entry.coverage }, diagnostics.distinct(),
                entryEligibility = selectedEligibility, selectionSets = sets.toList(),
                overviewAbilityTotals = overviewAbilityTotals.toMap(),
                equipmentProficiencies = equipmentProficiencies.mapValues { it.value.toList() }, facts = facts.toList(),
                slotIssues = slotIssues.mapValues { it.value.toList() }, skillIncreases = skillSteps)
        }
        val decided = document.levels.flatMapTo(mutableSetOf()) { level ->
            level.entries.map { it.slot } + level.proficiencies.map { it.slot } + level.values.map { it.slot }
        }
        val offered = choices.map { (slot, definition) ->
            when (definition) {
                is ChoiceDefinition.Entries -> EngineChoice(slot, optional = slot in grantReplacementSlots,
                    required = slot !in grantReplacementSlots, filled = slot in decided,
                    acquisitionLevel = if (slot in grantReplacementSlots) decisionLevels[slot] else choiceAcquisitionLevels[slot] ?: definition.atLevel, entries = definition.entryIds.map { id ->
                    val resolved = content.entries[id]
                    if (resolved is ContractResult.Available) {
                        eligibility(resolved.value.entry, slot, entryIds)
                    } else {
                        EntryEligibility(id, Eligibility.UNRESOLVED,
                            (resolved as? ContractResult.Unavailable)?.diagnostics.orEmpty().ifEmpty {
                                listOf(diagnostic("missingDefinition", DiagnosticKind.UNRESOLVED_CONTENT, "Definition $id is unavailable.", slot, id))
                            }.map { it.copy(slot = slot, entryId = id) })
                    }
                })
                is ChoiceDefinition.Proficiencies -> EngineChoice(slot,
                    skills = if (definition.rank == SkillRank.NOVICE) noviceOptions(slot, definition)
                        else proficiencySelectionRules.skills(slot, definition),
                    skillRank = definition.rank,
                    acquisitionLevel = choiceAcquisitionLevels[slot], required = true,
                    filled = slot in decided && proficiencyDecisions.none { it.slot == slot && it.skill.current == null })
                // The allocation fills the main-ability slot; its validity is reported with the allocation.
                is ChoiceDefinition.MainAbility -> EngineChoice(slot, abilities = definition.abilities)
                is ChoiceDefinition.Values -> EngineChoice(slot, values = valueOptions[slot].orEmpty(), valueKind = definition.kind,
                    acquisitionLevel = choiceAcquisitionLevels[slot], required = true, filled = slot in decided)
            }
        }
        val roots = rootOffers(decided)
        val statistics = linkedMapOf<ModifierTarget, StatisticCalculation>()
        for ((ability, value) in abilityValues) {
            statistics[ModifierTarget(Statistic.ABILITY_POINTS, ability = ability)] = value
        }
        for (skill in Skill.catalog) {
            // Unknown definitions may carry skill bonuses, so their totals stay unavailable.
            val base = if (blockers.isEmpty()) skillBase() else ContractResult.Unavailable(blockers.toList())
            val target = skillTarget(skill)
            val training = skillTraining(skill, finalRank(skill), rankSource(skill))
            val halfLevel = ModifierContribution(
                TypedModifier(target, ModifierOperation.ADD, document.level / 2),
                "Half level", "modern.skill-half-level:$skill")
            // Bonuses authored against a renamed skill follow it; those against a removed skill have no target.
            val bonuses = modifiers.filter { it.modifier.target.skill?.current == skill }
                .map { it.copy(modifier = it.modifier.copy(target = target)) }
            statistics[target] = ModifierCalculator.calculate(base, listOf(halfLevel) + training + bonuses)
        }
        val defenseEquipment = DefenseEquipment(entries, equipmentProficiencies.keys, document.equipment)
        val overviewStatistics = linkedMapOf<Statistic, ContractResult<CalculatedValue>>()
        val mayPreview = blockers.all { it in unfilledChoiceBlockers }
        for (statistic in Statistic.entries.filter { it != Statistic.ABILITY_POINTS && it != Statistic.SKILL_CHECK }) {
            val target = ModifierTarget(statistic)
            val isDefense = statistic in defenseStatistics
            val contributions = modifiers.filter { it.modifier.target == target } + if (isDefense) {
                defenseEquipment.modifiers(statistic, document.level)
            } else {
                emptyList()
            }
            val base = if (blockers.isEmpty()) {
                statisticBase(statistic, defenseEquipment) { abilityValues.getValue(it).value }
            } else {
                ContractResult.Unavailable(blockers.toList())
            }
            val calculation = ModifierCalculator.calculate(base, contributions)
            statistics[target] = calculation
            if ((isDefense || statistic in partialStatistics) && mayPreview && calculation.value is ContractResult.Unavailable) {
                val preview = statisticBase(statistic, defenseEquipment) { overviewAbilityValues.getValue(it) }
                overviewStatistics[statistic] = ModifierCalculator.calculate(preview, contributions).value
            }
        }
        diagnostics += statistics.values.flatMap { calculation ->
            (calculation.value as? ContractResult.Unavailable)?.diagnostics.orEmpty().filter { it.code != "engine.missingBase" }
        }
        reportMissingRoots(roots)
        return EngineResult(statistics, entries.toList(), offered + roots, proficiencies.mapValues { it.value.toList() },
            entries.associate { it.instanceId to it.definition.entry.coverage }, diagnostics.distinct(),
            entries.flatMap { occurrence -> occurrence.definition.entry.mechanics.conditionalModifiers.map {
                ConditionalContribution(occurrence.instanceId, occurrence.slot, it)
            } }, selectedEligibility, sets.toList(), overviewAbilityTotals.toMap(), equipmentProficiencies.mapValues { it.value.toList() }, facts.toList(),
            overviewStatistics, slotIssues.mapValues { it.value.toList() },
            timeline.retirements.map { it.retiredDefinition.entry },
            noviceSkills.mapValues { it.value.toList() }, skillGrants, skillSteps)
    }

    /** The highest rank [skill] holds from a grant or an increase. */
    private fun finalRank(skill: Skill): SkillRank = maxOf(
        when (skill) {
            in proficiencies -> SkillRank.TRAINED
            in noviceSkills -> SkillRank.NOVICE
            else -> SkillRank.UNTRAINED
        },
        skillSteps.lastOrNull()?.rankAfter(skill) ?: SkillRank.UNTRAINED)

    /** The slot a skill total credits: the increase that reached an advanced rank, else the training that first gave it. */
    private fun rankSource(skill: Skill): ChoiceSlotId? =
        skillSteps.lastOrNull { step -> step.purchases.any { it.skill == skill && it.to > SkillRank.TRAINED && it.cost > 0 } }
            ?.let { SkillAdvancement.slot(it.level) }
            ?: proficiencies[skill]?.firstOrNull() ?: noviceSkills[skill]?.firstOrNull()

    /**
     * Spend each reached milestone's Skill Points after the grants are known. An increase that reaches Trained counts
     * as training from its level, so later choices and prerequisites see it. Increases above the character's level
     * stay saved without effect.
     */
    private fun applySkillIncreases() {
        skillGrants = (proficiencies.entries.map { it to SkillRank.TRAINED } +
            noviceSkills.entries.map { it to SkillRank.NOVICE }).flatMap { (held, rank) ->
            held.value.map { SkillGrant(held.key, rank, proficiencySelectionRules.sourceLevel(it)) }
        }
        skillSteps = SkillAdvancement.replay(skillGrants, document.skillIncreaseDecisions(), through = document.level)
        for (step in skillSteps) {
            val slot = SkillAdvancement.slot(step.level)
            for (purchase in step.purchases.filter { it.cost > 0 }) {
                if (purchase.from < SkillRank.TRAINED && purchase.to >= SkillRank.TRAINED) {
                    proficiencies.getOrPut(purchase.skill) { mutableListOf() }.add(slot)
                } else if (purchase.to == SkillRank.NOVICE) {
                    noviceSkills.getOrPut(purchase.skill) { mutableListOf() }.add(slot)
                }
            }
            for (issue in step.issues) {
                reportSkillIssue(step.level, issue, slot)
            }
        }
        for (level in document.activeLevels) {
            if (level.skillIncreases.isNotEmpty() && level.level !in SkillAdvancement.levels) {
                invalid("skillIncreaseLevel", "Level ${level.level} grants no Skill Points.",
                    ChoiceSlotId("advancement.${level.level}", SkillAdvancement.CHOICE_ID, 0))
            }
        }
    }

    private fun reportSkillIssue(level: Int, issue: SkillIncreaseIssue, slot: ChoiceSlotId) {
        when (issue) {
            is SkillIncreaseIssue.OverBudget -> invalid("skillPoints",
                "Level $level spends ${issue.spent} of ${issue.pool} Skill Points.", slot)
            is SkillIncreaseIssue.AlreadyHeld -> invalid("skillRankHeld",
                "${issue.skill.title} is already ${issue.held.title} at level $level.", slot)
            is SkillIncreaseIssue.AboveCap -> invalid("skillRankCap",
                "${issue.skill.title} cannot reach ${issue.rank.title} at level $level; the cap is ${issue.cap.title}.", slot)
            is SkillIncreaseIssue.RemovedSkill -> invalid("skillRemoved",
                "${issue.skill.title} is not a 2.0 skill.", slot)
        }
    }

    /**
     * Offer every root slot the advancement schedule opens by the character's level. Root listings are deferred: their
     * candidates come from the catalog through [BuilderOptionListing] and are never evaluated here. [decided] holds
     * the slots with a saved decision; an ability milestone is filled only by three boosts, a
     * replacement milestone by any progression replacement recorded at its level, and a Skill Increase once it is
     * legal and its leftover points can buy nothing.
     */
    private fun rootOffers(decided: Set<ChoiceSlotId>): List<EngineChoice> =
        (1..document.level).flatMap(AdvancementRules::rootSlots).map { root ->
            val row = document.levels.firstOrNull { it.level == root.level }
            val filled = when (root.category) {
                is SlotCategory.Entry -> root.slot in decided
                SlotCategory.AbilityIncrease -> row?.abilityAdvancements?.singleOrNull()?.let {
                    AdvancementRules.validAdvancement(root.level, it)
                } == true
                is SlotCategory.Replacement -> row?.replacements.orEmpty().any { it.kind == ReplacementKind.PROGRESSION }
                // Points left over keep the milestone open only while they can still buy something.
                SlotCategory.SkillIncrease -> skillSteps.none { it.level == root.level && it.needsAttention }
            }
            EngineChoice(root.slot, acquisitionLevel = root.level, category = root.category, required = true, filled = filled,
                listing = SlotListing.DEFERRED)
        }

    /**
     * Report unfilled required root slots: entry roots (paths after feats), then replacement milestones. A missing
     * ability increase is already reported by the allocation as `engine.missingAdvancement`.
     */
    private fun reportMissingRoots(roots: List<EngineChoice>) {
        val missing = roots.filter { it.missing }
        val entryRoots = missing.mapNotNull { offer -> (offer.category as? SlotCategory.Entry)?.let { offer to it.category } }
        for ((offer, category) in entryRoots.sortedBy { (_, category) -> if (category == EntryCategory.PARAGON_PATH) 1 else 0 }) {
            invalid("missingRootChoice", if (category == EntryCategory.THEME) "Choose a Theme."
                else "Select an entry for this starting or advancement slot.", offer.slot)
        }
        for (offer in missing) {
            val replacement = offer.category as? SlotCategory.Replacement ?: continue
            invalid("missingRootChoice", "Replace an earlier class ${replacement.usage.name.lowercase()} attack power.", offer.slot)
        }
        // An illegal milestone already reports why; only unspent points need their own reminder.
        for (offer in missing.filter { it.category == SlotCategory.SkillIncrease }) {
            val step = skillSteps.singleOrNull { it.level == offer.acquisitionLevel && it.issues.isEmpty() } ?: continue
            invalid("unspentSkillPoints", "Spend the level ${step.level} Skill Points: ${step.left} left.", offer.slot)
        }
    }

    /**
     * Report what the occurrence timeline activated, in its walk order, and collect each active occurrence's own
     * contributions. The timeline already decided activation; this only emits diagnostics, blockers and effects.
     */
    private fun reportActivation() {
        for (event in timeline.events) {
            when (event) {
                is TimelineEvent.Resolution -> accept(event.result, event.slot, event.entryId)
                is TimelineEvent.RootCategory -> invalid("rootCategory", "Expected a ${event.expected} selection.", event.slot, event.entryId)
                is TimelineEvent.EquipmentCategory -> invalid("equipmentCategory", "Equipped definition must be an item.", event.slot, event.entryId)
                is TimelineEvent.EquipmentConfiguration -> diagnostics += diagnostic("equipmentConfiguration", DiagnosticKind.INCOMPLETE_AUTOMATION,
                    "Conditional equipment configurations are not interpreted by the proof engine.", event.slot, event.entryId)
                is TimelineEvent.GrantCycle -> {
                    val error = diagnostic("grantCycle", DiagnosticKind.INCOMPLETE_AUTOMATION, "Recursive grant of ${event.entryId} was stopped.",
                        event.slot, event.entryId)
                    diagnostics += error
                    blockers += error
                }
                is TimelineEvent.DuplicateInstance -> {
                    invalid("duplicateInstance", "Entry occurrences must have unique instance IDs.", event.slot, event.entryId)
                    blockers += diagnostics.last()
                }
                is TimelineEvent.Activated -> activate(event.occurrence, event.progression, event.supportedVersion)
                is TimelineEvent.InvalidGrant -> {
                    diagnostics += diagnostic("grantDefinition", DiagnosticKind.INCOMPLETE_AUTOMATION,
                        "Grant IDs must be nonblank and unique within an occurrence.", event.slot, event.entryId)
                    blockers += diagnostics.last()
                }
                is TimelineEvent.ProficiencyGranted -> event.skill.current?.let { skill ->
                    proficiencies.getOrPut(skill) { mutableListOf() }.add(event.slot)
                }
                is TimelineEvent.RepeatedSubstitution -> invalid("duplicateSlot", "A grant substitution needs exactly one saved decision.", event.slot)
                is TimelineEvent.LateSubstitution -> invalid("grantTiming",
                    "A grant substitution must be recorded at its source acquisition level; the default grant remains active.", event.slot, event.entryId)
                is TimelineEvent.WithdrawnSubstitution -> invalid("grantReplacement",
                    "Saved substitution is no longer permitted by this grant; the default grant remains active.", event.slot, event.entryId)
                is TimelineEvent.SubstitutionIdentity -> invalid("grantInstance",
                    "A grant substitution must retain its stable granted occurrence identity.", event.slot, event.entryId)
                is TimelineEvent.OverrideConflict -> diagnostics += diagnostic("selectionOverrideConflict", DiagnosticKind.INCOMPLETE_AUTOMATION,
                    "Active features disagree about count or collection for ${event.choiceId}.", event.slot)
                is TimelineEvent.QueryCoverage -> diagnostics += diagnostic("queryCoverage", DiagnosticKind.INCOMPLETE_AUTOMATION,
                    "${event.category} query requires an adapted fact catalog; no candidate eligibility is inferred.", event.slot)
                is TimelineEvent.InvalidChoice -> diagnostics += diagnostic("choiceDefinition", DiagnosticKind.INCOMPLETE_AUTOMATION,
                    "Choice IDs must be unique and counts must be within 0?100.", event.owner.slot, event.owner.definition.entry.id)
                is TimelineEvent.MissingPick -> {
                    invalid("missingChoice", "Select exactly one entry for this slot.", event.slot, event.owner.definition.entry.id)
                    blockers += diagnostics.last()
                    unfilledChoiceBlockers += diagnostics.last()
                }
                is TimelineEvent.OptionNotOffered -> invalid("choiceOption", "Selected entry is not an option for this slot.", event.slot, event.entryId)
            }
        }
    }

    /** Record an occurrence the timeline activated with its coverage, authored limits and modifiers. */
    private fun activate(occurrence: EngineEntry, progression: List<ClassProgression>, supportedVersion: Boolean) {
        val entry = occurrence.definition.entry
        val slot = occurrence.slot
        entries += occurrence
        if (entry.coverage.status != CoverageStatus.SUPPORTED) {
            diagnostics += coverageDiagnostic(entry, slot)
        }
        if (!supportedVersion) {
            val error = diagnostic("mechanicsVersion", DiagnosticKind.INCOMPATIBLE_FORMAT,
                "Unsupported mechanics version ${entry.mechanics.version}.", slot, entry.id)
            diagnostics += error
            blockers += error
            return
        }
        for (reason in entry.mechanics.unsupported) {
            diagnostics += diagnostic("unsupportedMechanic", DiagnosticKind.INCOMPLETE_AUTOMATION, reason, slot, entry.id)
        }
        if (entry.mechanics.classProfile != null && entry.category != EntryCategory.CLASS) {
            val error = diagnostic("classProfile", DiagnosticKind.INCOMPLETE_AUTOMATION, "Only a class may establish class statistics.", slot, entry.id)
            diagnostics += error
            blockers += error
        }
        for (modifier in entry.mechanics.modifiers + progression.flatMap { it.modifiers }) {
            modifiers += ModifierContribution(modifier, entry.presentation.title, entry.id, slot)
        }
    }

    /** Resolve finite fact decisions in acquisition order, preserving rejected decisions for diagnostics. */
    private fun calculateValueChoices() {
        fun grant(kind: FactKind, value: String, target: String?, slot: ChoiceSlotId) {
            facts += StructuredFact(kind, value, target, slot)
            for (link in entries.flatMap { it.definition.entry.mechanics.factLinks }.filter { it.kind == kind && it.sourceTargetId == target }) {
                facts += StructuredFact(kind, value, link.targetId, slot)
            }
            if (kind == FactKind.EQUIPMENT_PROFICIENCY) {
                equipmentProficiencies.getOrPut(value) { mutableListOf() }.add(slot)
            }
        }
        val used = mutableSetOf<ValueChoice>()
        val ordered = entries.sortedWith(compareBy<EngineEntry> { timeline.acquisitionLevel(it) }
            .thenBy { if (it.definition.entry.category == EntryCategory.FEAT) 1 else 0 })
        val acquiredEntries = ordered.groupBy { timeline.acquisitionLevel(it) }
        val valueChoices = choices.entries.mapNotNull { (slot, choice) ->
            (choice as? ChoiceDefinition.Values)?.takeIf { slot.ordinal == 0 }?.let { slot to it }
        }.groupBy { (slot, _) -> choiceAcquisitionLevels.getValue(slot) }
        for (level in (acquiredEntries.keys + valueChoices.keys).sorted()) {
            // Independent explicit grants at the same acquisition level are already present before decisions.
            for (owner in acquiredEntries[level].orEmpty()) {
                for (fact in owner.definition.entry.mechanics.facts) {
                    for (value in fact.values) { grant(fact.kind, value, fact.targetId, owner.slot) }
                }
            }
            val byOwner = valueChoices[level].orEmpty().groupBy({ it.first.sourceInstanceId }, { it.second })
            for (owner in ordered) {
                val definitions = byOwner[owner.instanceId].orEmpty()
                for (choice in definitions) {
                    val prior = facts.filter { fact -> fact.kind == choice.kind && when (choice.distinctScope) {
                        FactScope.NONE -> false
                        FactScope.CHARACTER -> fact.targetId == null
                        FactScope.POWER -> fact.targetId == choice.targetId
                        FactScope.ENTRY -> entries.any { it.definition.entry.id == owner.definition.entry.id &&
                            it.instanceId == fact.source.sourceInstanceId } && fact.source.choiceId == choice.id
                    } }.map { it.value }.toMutableSet()
                    if (choice.distinctScope == FactScope.ENTRY) {
                        prior += selectedValues.filter { it.slot.choiceId == choice.id && entries.any { ownerEntry ->
                            ownerEntry.instanceId == it.slot.sourceInstanceId && ownerEntry.definition.entry.id == owner.definition.entry.id
                        } }.map { it.value }
                    }
                    val options = if (choice.kind == FactKind.SKILL_BONUS) {
                        choice.options.mapNotNull(::currentSkillOption)
                    } else {
                        choice.options
                    }
                    for (ordinal in 0 until choice.count) {
                        val slot = ChoiceSlotId(owner.instanceId, choice.id, ordinal)
                        var available = options.filter { it.id !in prior }
                        if (choice.distinctScope == FactScope.NONE) {
                            available = options
                        }
                        if (available.isEmpty() && choice.allowRepeatWhenExhausted) {
                            available = options
                        }
                        valueOptions[slot] = available
                        val decisions = valueDecisions.filter { it.slot == slot }
                        used += decisions
                        val decision = decisions.singleOrNull()
                        if (decision == null) {
                            invalid("missingValue", "Select exactly one ${choice.kind} option.", slot, owner.definition.entry.id)
                            continue
                        }
                        val storedAt = document.levels.single { decision in it.values }.level
                        if (storedAt != level) {
                            invalid("valueTiming", "Decision must belong to its source acquisition level; later choices cannot rewrite earlier facts.", slot, owner.definition.entry.id)
                            issue(slot, SlotIssue.Timing)
                            continue
                        }
                        val option = available.singleOrNull { it.id == decision.value }
                        if (option == null) {
                            invalid("valueOption", "Saved ${choice.kind} decision is unavailable, already known, or repeated.", slot, owner.definition.entry.id)
                            issue(slot, SlotIssue.InvalidOption(decision.value))
                            continue
                        }
                        prior += option.id
                        selectedValues += decision
                        for (value in option.grants.ifEmpty { listOf(option.id) }) {
                            grant(choice.kind, value, choice.targetId, slot)
                        }
                        if (choice.kind == FactKind.SKILL_BONUS) {
                            val skill = Skill.entries.firstOrNull { it.name == option.id }?.current
                            if (skill != null) {
                                val bonus = if (document.level >= 21 && choice.epicBonus != 0) choice.epicBonus else choice.bonus
                                modifiers += ModifierContribution(TypedModifier(ModifierTarget(Statistic.SKILL_CHECK, skill = skill),
                                    ModifierOperation.ADD, bonus, BonusType.FEAT), owner.definition.entry.presentation.title,
                                    owner.definition.entry.id, slot)
                            }
                        }
                    }
                }
            }
        }
        for (decision in valueDecisions.filter { it !in used }) {
            invalid("orphanValue", "Saved decision has no active granting source or slot.", decision.slot)
            issue(decision.slot, SlotIssue.Orphan)
        }
    }

    /**
     * A skill bonus option under the 2.0 list: removed skills are not offered and renamed skills show their new
     * name. The ID stays as authored, so saved decisions keep matching.
     */
    private fun currentSkillOption(option: ValueOption): ValueOption? {
        val skill = Skill.entries.firstOrNull { it.name == option.id } ?: return option
        val current = skill.current ?: return null
        return if (current == skill) option else option.copy(title = current.title)
    }

    /** Replay equipment grants in acquisition order, including independent grants before each advancement. */
    private fun calculateEquipmentProficiencies() {
        fun grant(value: String, source: ChoiceSlotId) {
            equipmentProficiencies.getOrPut(value) { mutableListOf() }.add(source)
        }
        for ((_, acquired) in entries.groupBy { timeline.acquisitionLevel(it) }.entries.sortedBy { it.key }) {
            for (occurrence in acquired) {
                val mechanics = occurrence.definition.entry.mechanics
                val values = mechanics.classProfile?.proficiencies?.values?.flatten().orEmpty() + mechanics.equipmentProficiencies
                for (value in values.distinct()) {
                    grant(value, occurrence.slot)
                }
            }
            for (occurrence in acquired) {
                val advancement = occurrence.definition.entry.mechanics.armorAdvancement ?: continue
                val highest = advancement.order.indexOfLast { it in equipmentProficiencies }
                if (highest >= 0 && highest + advancement.steps <= advancement.order.lastIndex) {
                    grant(advancement.order[highest + advancement.steps], occurrence.slot)
                }
            }
        }
    }

    private fun statisticBase(
        statistic: Statistic,
        equipment: DefenseEquipment,
        abilityValue: (Ability) -> ContractResult<CalculatedValue>,
    ): ContractResult<CalculatedValue> {
        val base = when (statistic) {
            Statistic.AC -> equipment.armorClassBase(abilityValue)
            Statistic.REFLEX -> equipment.reflexUnavailable ?: classBase(statistic, abilityValue)
            else -> classBase(statistic, abilityValue)
        }
        return base ?: ContractResult.Unavailable(listOf(diagnostic("missingBase", DiagnosticKind.INCOMPLETE_AUTOMATION,
            "$statistic has no authored base; an ADD is not a base value.")))
    }

    /** A single active class establishes a base with every term visible in the breakdown. */
    private fun classBase(
        statistic: Statistic,
        abilityValue: (Ability) -> ContractResult<CalculatedValue>,
    ): ContractResult<CalculatedValue>? {
        val classes = entries.filter { it.definition.entry.mechanics.classProfile != null }
        if (classes.isEmpty()) {
            return null
        }
        if (classes.size != 1) {
            return ContractResult.Unavailable(listOf(diagnostic("conflictingClasses", DiagnosticKind.INCOMPLETE_AUTOMATION,
                "Multiple class profiles cannot establish one class statistic.")))
        }
        val owner = classes.single()
        val formula = owner.definition.entry.mechanics.classProfile!!.statistics[statistic] ?: return null
        val terms = if (statistic in defenseStatistics && statistic != Statistic.AC && formula.base >= 10) {
            mutableListOf(Contributor("Defense base", 10),
                Contributor("${owner.definition.entry.presentation.title} defense bonus", formula.base - 10, owner.slot))
        } else {
            mutableListOf(Contributor("${owner.definition.entry.presentation.title} base", formula.base, owner.slot))
        }
        val defenseAbilities = nonArmorDefenseAbilities[statistic]
        if (defenseAbilities != null) {
            when (val ability = defenseAbility(defenseAbilities, abilityValue)) {
                is ContractResult.Unavailable -> return ability
                is ContractResult.Available -> terms += ability.value.copy(source = document.abilities.source)
            }
            return classFormulaTotal(terms)
        }
        val level = formula.perLevel.toLong() * document.level
        if (level !in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) {
            return ContractResult.Unavailable(listOf(diagnostic("formulaOverflow", DiagnosticKind.INCOMPLETE_AUTOMATION, "Class formula overflow.")))
        }
        terms += Contributor("Class level", level.toInt(), owner.slot)
        for ((ability, multiplier) in formula.abilities) {
            val value = abilityValue(ability)
            if (value is ContractResult.Unavailable) {
                return value
            }
            val term = (value as ContractResult.Available).value.total.toLong() * multiplier
            if (term !in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) {
                return ContractResult.Unavailable(listOf(diagnostic("formulaOverflow", DiagnosticKind.INCOMPLETE_AUTOMATION, "Class formula overflow.")))
            }
            terms += Contributor("$ability x $multiplier", term.toInt(), document.abilities.source)
        }
        return classFormulaTotal(terms)
    }

    private fun classFormulaTotal(terms: List<Contributor>): ContractResult<CalculatedValue> {
        val total = terms.sumOf { it.value.toLong() }
        return if (total in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) {
            ContractResult.Available(CalculatedValue(total.toInt(), terms))
        } else {
            ContractResult.Unavailable(listOf(diagnostic("formulaOverflow", DiagnosticKind.INCOMPLETE_AUTOMATION, "Class formula overflow.")))
        }
    }

    private fun accept(result: ContractResult<ResolvedEntry>?, slot: ChoiceSlotId, id: String): ResolvedEntry? {
        return when (result) {
            is ContractResult.Available -> {
                diagnostics += result.diagnostics.map { it.copy(slot = slot, entryId = id) }
                if (result.value.entry.id != id) {
                    val error = diagnostic("definitionMismatch", DiagnosticKind.UNRESOLVED_CONTENT, "Resolved definition does not match $id.", slot, id)
                    diagnostics += error
                    blockers += error
                    null
                } else {
                    result.value
                }
            }
            else -> {
                val errors = (result as? ContractResult.Unavailable)?.diagnostics.orEmpty().ifEmpty {
                    listOf(diagnostic("missingDefinition", DiagnosticKind.UNRESOLVED_CONTENT, "Definition $id is unavailable.", slot, id))
                }.map { it.copy(slot = slot, entryId = id) }
                diagnostics += errors
                blockers += errors
                null
            }
        }
    }

    private fun validateSelectionSets() {
        val collections = linkedMapOf<String, MutableList<EntryChoice>>()
        for ((owner, choice) in timeline.sets) {
            val selected = entryDecisions.filter { it.slot.sourceInstanceId == owner.instanceId && it.slot.choiceId == choice.id && it.slot.ordinal < choice.count }
            choice.collection?.let { collections.getOrPut(it) { mutableListOf() }.addAll(selected) }
        }
        for ((owner, choice) in timeline.sets) {
            val slot = ChoiceSlotId(owner.instanceId, choice.id, 0)
            val selected = entryDecisions.filter { it.slot.sourceInstanceId == owner.instanceId && it.slot.choiceId == choice.id }
            val errors = mutableListOf<Diagnostic>()
            fun error(code: String, message: String, kind: DiagnosticKind = DiagnosticKind.INVALID_SELECTION) {
                errors += diagnostic(code, kind, message, slot)
            }
            if (selected.size > choice.count) {
                error("selectionCount", "This choice requires ${choice.count} entries; ${selected.size} are saved.")
            }
            val constraints = choice.constraints + if (choice.distinct) listOf(SelectionConstraint("distinct")) else emptyList()
            for (constraint in constraints.distinct()) {
                if (constraint.type == "distinct" && selected.map { it.selection.entryId }.distinct().size != selected.size) {
                    error("distinctChoice", "Choose different entries within this choice set.")
                }
                if (constraint.type == "notKnown") {
                    val known = entries.filter { other -> other.slot.sourceInstanceId != owner.instanceId || other.slot.choiceId != choice.id }
                        .filter { (choices[it.slot] as? ChoiceDefinition.Entries)?.requiresCollection == null }
                        .map { it.definition.entry.id }.toSet()
                    if (selected.any { it.selection.entryId in known }) {
                        error("alreadyKnown", "Stored power must differ from powers already known.")
                    }
                }
                if (constraint.type == "keywordCount") {
                    val profiles = selected.map { (content.selections[it.selection] as? ContractResult.Available)?.value?.entry?.mechanics?.powerProfile }
                    if (profiles.any { it == null }) {
                        error("constraintUnavailable", "Keyword bounds depend on unavailable power facts.", DiagnosticKind.INCOMPLETE_AUTOMATION)
                    } else {
                        val matching = profiles.count { constraint.keyword in it!!.keywords }
                        val remaining = (choice.count - selected.size).coerceAtLeast(0)
                        if (matching + remaining < constraint.minimum || constraint.maximum?.let { matching > it } == true) {
                            error("keywordCount", "Choose ${constraint.minimum}?${constraint.maximum ?: choice.count} ${constraint.keyword} powers in this set; currently $matching.")
                        }
                    }
                }
            }
            for (level in document.levels) {
                if (choice.replacementLevels.isNotEmpty() && level.replacements.any {
                    it.replaces.sourceInstanceId == owner.instanceId && it.replaces.choiceId == choice.id
                } && level.level !in choice.replacementLevels) {
                    error("replacementLevel", "This stored choice may only be replaced at levels ${choice.replacementLevels}.")
                }
            }
            choice.requiresCollection?.let { required ->
                val owned = collections[required].orEmpty().map { it.selection.entryId }.toSet()
                for (decision in selected.filter { it.selection.entryId !in owned }) {
                    errors += diagnostic("collectionOwnership", DiagnosticKind.INVALID_SELECTION,
                        "Prepared/stored choice must belong to $required.", decision.slot, decision.selection.entryId)
                }
            }
            choice.collection?.let { id ->
                val definitions = entries.flatMap { it.definition.entry.mechanics.collections }.filter { it.id == id }
                if (definitions.isEmpty() || definitions.map { it.capacity }.distinct().size != 1) {
                    error("collectionDefinition", "Collection $id is missing or has conflicting capacities.", DiagnosticKind.INCOMPLETE_AUTOMATION)
                } else if (collections[id].orEmpty().size > definitions.first().capacity) {
                    error("collectionCapacity", "Collection $id exceeds capacity ${definitions.first().capacity}.")
                }
            }
            if (selected.size < choice.count) {
                errors += diagnostic("selectionRemaining", DiagnosticKind.INVALID_SELECTION,
                    "${choice.count - selected.size} selections remain for this choice set.", slot)
                issue(slot, SlotIssue.Remaining(choice.count - selected.size))
            }
            diagnostics += errors
            sets += SelectionSetResult(owner.instanceId, choice.id, choice.count, selected.size,
                (choice.count - selected.size).coerceAtLeast(0), errors)
        }
    }

    private fun baselineProficiencies() {
        for (ordinal in 0 until ModernCreation.FREE_SKILL_COUNT) {
            choices[ModernCreation.freeSkillSlot(ordinal)] =
                ChoiceDefinition.Proficiencies("free-skill", ModernCreation.FREE_SKILL_COUNT, Skill.catalog)
        }
        if (ModernCreation.BACKGROUNDS_ENABLED) {
            backgroundProficiencies()
        }
    }

    /** Environment and Upbringing each offer one skill; kept for when the playtest re-enables them. */
    private fun backgroundProficiencies() {
        fun background(kind: String, options: Map<String, List<Skill>>) {
            val prefix = "background.$kind."
            val explicit = if (kind == "environment") document.identity.environment else document.identity.upbringing
            val sources = if (explicit.isNotBlank()) listOf(prefix + explicit) else
                proficiencyDecisions.map { it.slot.sourceInstanceId }.filter { it.startsWith(prefix) }.distinct()
            if (sources.size != 1) {
                invalid("background", "Select exactly one $kind and its skill.", ChoiceSlotId("background.$kind", "skill", 0))
                return
            }
            val source = sources.single()
            val skills = options[source.removePrefix(prefix)]
            if (skills == null) {
                invalid("background", "Unknown $kind choice.", ChoiceSlotId(source, "skill", 0))
            } else {
                choices[ChoiceSlotId(source, "skill", 0)] = ChoiceDefinition.Proficiencies("skill", 1, skills)
            }
        }
        background("environment", ModernCreation.environments)
        background("upbringing", ModernCreation.upbringings)
    }

    private fun applyProficiency(slot: ChoiceSlotId, options: List<Skill>) {
        val decisions = proficiencyDecisions.filter { it.slot == slot }
        usedProficiencies += decisions
        if (decisions.size != 1) {
            invalid("missingChoice", "Select exactly one skill for this slot.", slot)
            return
        }
        val skill = decisions.single().skill.current
        if (skill == null || options.none { it.current == skill }) {
            invalid("choiceOption", "Skill is not an option for its source.", slot)
            return
        }
        val sources = proficiencies.getOrPut(skill) { mutableListOf() }
        if (isStartingSkillSlot(slot) && sources.any(::isStartingSkillSlot)) {
            invalid("startingSkillDistinct", "Your ${ModernCreation.STARTING_TRAINED_SKILLS} starting Trained skills must be different.", slot)
        } else if (sources.isNotEmpty()) {
            diagnostics += diagnostic("duplicateProficiency", DiagnosticKind.INCOMPLETE_AUTOMATION,
                "Duplicate training adds its rank bonus only once. Any replacement choice needs a rule clarification.", slot)
        }
        sources += slot
    }

    /** Whether the slot holds the class skill or one of the free skills. */
    private fun isStartingSkillSlot(slot: ChoiceSlotId): Boolean =
        slot.ordinal < ModernCreation.FREE_SKILL_COUNT && slot == ModernCreation.freeSkillSlot(slot.ordinal) ||
            slot.choiceId == ModernCreation.CLASS_SKILL_CHOICE && entries.any {
                it.instanceId == slot.sourceInstanceId && it.definition.entry.category == EntryCategory.CLASS
            }

    /** A theme's listed skills that are not starting Trained skills, or every other skill when none is left. */
    private fun noviceOptions(slot: ChoiceSlotId, definition: ChoiceDefinition.Proficiencies): List<Skill> {
        val starting = proficiencies.filterValues { sources -> sources.any(::isStartingSkillSlot) }.keys
        val authored = definition.skills.mapNotNull { it.current }.distinct().filter { it !in starting }
        val options = authored.ifEmpty { Skill.catalog.filter { it !in starting } }
        if (starting.size == ModernCreation.STARTING_TRAINED_SKILLS) {
            return options
        }
        // Keep the valid Novice pick from a save made before the fourth free pick was added.
        val fourthFreeSlot = ModernCreation.freeSkillSlot(ModernCreation.FREE_SKILL_COUNT - 1)
        if (starting.size == ModernCreation.STARTING_TRAINED_SKILLS - 1 &&
            proficiencyDecisions.none { it.slot == fourthFreeSlot }) {
            val saved = proficiencyDecisions.singleOrNull { it.slot == slot }?.skill?.current
            return options.filter { it == saved }
        }
        return emptyList()
    }

    /** Hold the theme's Novice pick, which stays saved but inert while it does not fit the starting skills. */
    private fun applyNovice(slot: ChoiceSlotId, definition: ChoiceDefinition.Proficiencies) {
        val decisions = proficiencyDecisions.filter { it.slot == slot }
        usedProficiencies += decisions
        val options = noviceOptions(slot, definition)
        if (options.isEmpty()) {
            invalid("missingChoice", "Choose your ${ModernCreation.STARTING_TRAINED_SKILLS} Trained skills before the Novice skill.", slot)
            return
        }
        if (decisions.size != 1) {
            invalid("missingChoice", "Select exactly one skill for this slot.", slot)
            return
        }
        val skill = decisions.single().skill.current
        if (skill == null || skill !in options) {
            invalid("choiceOption", "Skill is not an option for the Novice pick.", slot)
            return
        }
        noviceSkills.getOrPut(skill) { mutableListOf() }.add(slot)
    }

    /**
     * Saved skill decisions that wait without a diagnostic because nothing on the sheet could clear them:
     * disabled background grants, and class or theme picks left behind by a changed origin.
     */
    private fun isInertSkillDecision(slot: ChoiceSlotId): Boolean =
        !ModernCreation.BACKGROUNDS_ENABLED && slot.sourceInstanceId.startsWith("background.") ||
            slot.choiceId == ModernCreation.CLASS_SKILL_CHOICE || slot.choiceId == ModernCreation.THEME_SKILL_CHOICE

    private fun calculateAbilities() {
        val allocation = document.abilities
        val points = Ability.entries.associateWith { allocation.points[it] ?: 0 }
        val validPoints = allocation.hasValidPoints()
        val source = choices[allocation.source] as? ChoiceDefinition.MainAbility
        val legalSource = source != null && allocation.mainAbility in source.abilities
        val classInstances = entries.filter { it.definition.entry.category == EntryCategory.CLASS }.map { it.instanceId }.toSet()
        val classAbilities = choices.filterKeys { it.sourceInstanceId in classInstances }.values
            .filterIsInstance<ChoiceDefinition.MainAbility>().flatMap { it.abilities }.distinct()
        val defaultMain = if (allocation.source.sourceInstanceId in classInstances && legalSource) {
            allocation.mainAbility
        } else {
            classAbilities.singleOrNull()
        }
        val hasAllocation = points.values.any { it != 0 }
        val legal = validPoints && legalSource
        val errors = mutableListOf<Diagnostic>()
        if (!legalSource) {
            errors += diagnostic("mainAbility", DiagnosticKind.INVALID_SELECTION,
                "Main ability must be chosen from an active source's main-ability slot.", allocation.source)
        }
        if (!validPoints) {
            errors += diagnostic("abilityAllocation", DiagnosticKind.INVALID_SELECTION,
                "Assign main 4 and non-main 5, at most 2 each; optionally lower one non-main to -1 and raise another by 1.", allocation.source)
        }
        diagnostics += errors
        for ((slot, definition) in choices) {
            if (definition is ChoiceDefinition.MainAbility && slot != allocation.source) {
                diagnostics += diagnostic("missingChoice", DiagnosticKind.INVALID_SELECTION,
                    "Main-ability slot is not filled by this allocation.", slot)
            }
        }
        val advancementPoints = Ability.entries.associateWith { 0 }.toMutableMap()
        for (level in document.activeLevels) {
            for (advancement in level.abilityAdvancements) {
                if (AdvancementRules.isLegacyAdvancement(level.level, advancement)) {
                    continue
                }
                if (!AdvancementRules.usableAdvancement(level.level, advancement) ||
                    level.abilityAdvancements.size != 1) {
                    errors += diagnostic("abilityAdvancement", DiagnosticKind.INVALID_SELECTION,
                        "Choose three different abilities to boost at levels 8, 14, or 28.", advancement.slot)
                }
            }
        }
        for (level in (1..document.level).filter(AdvancementRules::choosesAbilityIncrease)) {
            val records = document.levels.singleOrNull { it.level == level }?.abilityAdvancements.orEmpty()
            val unfinished = records.singleOrNull()?.let {
                AdvancementRules.usableAdvancement(level, it) && !AdvancementRules.validAdvancement(level, it)
            } == true
            if (records.isEmpty() || unfinished) {
                errors += diagnostic("missingAdvancement", DiagnosticKind.INVALID_SELECTION,
                    "Choose three different abilities to boost.", AdvancementRules.abilitySlot(level))
            }
        }
        // Boosts depend on the score they land on, so replay them from the same points the preview starts with.
        val startPoints = Ability.entries.associateWith {
            if (hasAllocation) points.getValue(it) else if (it == defaultMain) 4 else 0
        }
        val boostedScores = AbilityBoosts.scores(startPoints, document.activeLevels, document.level)
        for (ability in Ability.entries) {
            advancementPoints[ability] = boostedScores.getValue(ability).points - startPoints.getValue(ability)
        }
        diagnostics += errors.filter { it !in diagnostics }
        for (ability in Ability.entries) {
            val target = ModifierTarget(Statistic.ABILITY_POINTS, ability = ability)
            val knownPoints = boostedScores.getValue(ability).points
            val contributions = modifiers.filter { it.modifier.target == target }
            val knownBase = ContractResult.Available(CalculatedValue(knownPoints,
                listOf(Contributor("${ability.name} points", knownPoints, allocation.source))))
            val knownValue = ModifierCalculator.calculate(knownBase, contributions).value
            overviewAbilityValues[ability] = knownValue
            overviewAbilityTotals[ability] = (knownValue as? ContractResult.Available)?.value?.total ?: knownPoints
            val base = if (!legal || errors.isNotEmpty() || blockers.isNotEmpty()) {
                ContractResult.Unavailable((errors + blockers).distinct())
            } else {
                ContractResult.Available(CalculatedValue(points.getValue(ability) + advancementPoints.getValue(ability),
                    listOf(Contributor("${ability.name} points", points.getValue(ability), allocation.source),
                        Contributor("Ability advancement", advancementPoints.getValue(ability))).filter { it.value != 0 }))
            }
            abilityValues[ability] = ModifierCalculator.calculate(base, contributions)
            // An unfilled feature choice cannot erase an independently validated allocation.
            // Unavailable definitions/cycles still block facts because their effects are unknown.
            val factBlockers = blockers.filter { it !in unfilledChoiceBlockers }
            val facts = if (!legal || errors.isNotEmpty() || factBlockers.isNotEmpty()) {
                ContractResult.Unavailable((errors + factBlockers).distinct())
            } else {
                ContractResult.Available(CalculatedValue(points.getValue(ability) + advancementPoints.getValue(ability),
                    listOf(Contributor("${ability.name} points", points.getValue(ability), allocation.source),
                        Contributor("Ability advancement", advancementPoints.getValue(ability))).filter { it.value != 0 }))
            }
            abilityFacts[ability] = ModifierCalculator.calculate(facts, contributions)
        }
    }

    /** Coverage is reported separately; incomplete effects cannot change the truth of access. */
    private fun eligibility(entry: ContentEntry, slot: ChoiceSlotId, selected: Set<String>): EntryEligibility {
        if (entry.mechanics.version !in 1..2) {
            return EntryEligibility(entry.id, Eligibility.UNRESOLVED, listOf(diagnostic("mechanicsVersion",
                DiagnosticKind.INCOMPATIBLE_FORMAT, "Unsupported mechanics version ${entry.mechanics.version}.", slot, entry.id)))
        }
        fun evaluate(condition: Prerequisite): EntryEligibility {
            val children = when (condition) {
                is Prerequisite.AllOf -> condition.conditions
                is Prerequisite.AnyOf -> condition.conditions
                else -> return leafEligibility(entry, slot, selected, condition)
            }
            if (children.isEmpty()) {
                return EntryEligibility(entry.id, Eligibility.INCOMPLETE, listOf(diagnostic("conditionDefinition",
                    DiagnosticKind.INCOMPLETE_AUTOMATION, "Condition groups cannot be empty.", slot, entry.id)))
            }
            val results = children.map { evaluate(it) }
            val any = condition is Prerequisite.AnyOf
            val status = when {
                any && results.any { it.status == Eligibility.ELIGIBLE } -> Eligibility.ELIGIBLE
                !any && results.any { it.status == Eligibility.INELIGIBLE } -> Eligibility.INELIGIBLE
                results.any { it.status == Eligibility.UNRESOLVED } -> Eligibility.UNRESOLVED
                results.any { it.status == Eligibility.INCOMPLETE } -> Eligibility.INCOMPLETE
                any -> Eligibility.INELIGIBLE
                else -> Eligibility.ELIGIBLE
            }
            // A satisfied alternative hides its failed siblings; the typed conditions follow the diagnostics exactly.
            val reported = if (status == Eligibility.ELIGIBLE) emptyList() else results
                .filter { !any || it.status != Eligibility.INELIGIBLE || status == Eligibility.INELIGIBLE }
            return EntryEligibility(entry.id, status, reported.flatMap { it.diagnostics }, reported.flatMap { it.unmet })
        }
        val sourceChoice = choices[slot] as? ChoiceDefinition.Entries
        if (sourceChoice != null && entry.id !in sourceChoice.entryIds) {
            return EntryEligibility(entry.id, Eligibility.INELIGIBLE, listOf(diagnostic("choiceOption",
                DiagnosticKind.INVALID_SELECTION, "Entry does not belong to this acquisition pool.", slot, entry.id)))
        }
        if ((slot.sourceInstanceId to slot.choiceId) in overrideConflicts) {
            return EntryEligibility(entry.id, Eligibility.INCOMPLETE, listOf(diagnostic("selectionOverrideConflict",
                DiagnosticKind.INCOMPLETE_AUTOMATION, "Conflicting active overrides prevent establishing selection eligibility.", slot, entry.id)))
        }
        sourceChoice?.requiresCollection?.let { required ->
            val owned = timeline.sets.filter { it.choice.collection == required }.flatMap { (owner, choice) ->
                entryDecisions.filter { it.slot.sourceInstanceId == owner.instanceId && it.slot.choiceId == choice.id && it.slot.ordinal < choice.count }
            }.map { it.selection.entryId }
            if (entry.id !in owned) {
                return EntryEligibility(entry.id, Eligibility.INELIGIBLE, listOf(diagnostic("collectionOwnership",
                    DiagnosticKind.INVALID_SELECTION, "Selection must already belong to $required.", slot, entry.id)))
            }
        }
        if (sourceChoice?.constraints?.any { it.type == "notKnown" } == true && entries.any {
            it.slot != slot && it.definition.entry.id == entry.id &&
                (choices[it.slot] as? ChoiceDefinition.Entries)?.requiresCollection == null
        }) {
            return EntryEligibility(entry.id, Eligibility.INELIGIBLE, listOf(diagnostic("alreadyKnown",
                DiagnosticKind.INVALID_SELECTION, "Stored power must differ from already known powers.", slot, entry.id)))
        }
        val maximum = entry.mechanics.maximumSelections
        if ((choices[slot] as? ChoiceDefinition.Entries)?.requiresCollection == null && maximum != null && (maximum < 1 || entries.count {
            (!it.granted || it.slot in grantReplacementSlots) && it.slot != slot && it.definition.entry.id == entry.id &&
                (choices[it.slot] as? ChoiceDefinition.Entries)?.requiresCollection == null
        } >= maximum)) {
            return EntryEligibility(entry.id, Eligibility.INELIGIBLE, listOf(diagnostic("selectionMaximum",
                DiagnosticKind.INVALID_SELECTION, "Entry selection maximum exceeded.", slot, entry.id)))
        }
        val proficiencyErrors = proficiencySelectionRules.validate(entry, slot)
        if (proficiencyErrors.isNotEmpty()) {
            return EntryEligibility(entry.id, Eligibility.INELIGIBLE, proficiencyErrors)
        }
        for (choice in entry.mechanics.choices.filterIsInstance<ChoiceDefinition.Values>()) {
            if (choice.distinctScope == FactScope.NONE || choice.allowRepeatWhenExhausted) {
                continue
            }
            val snapshot = selectionTimeFacts.forCandidate(entry, slot)
            val excluded = snapshot.facts.filter { fact -> fact.kind == choice.kind && when (choice.distinctScope) {
                FactScope.CHARACTER -> fact.targetId == null
                FactScope.POWER -> fact.targetId == choice.targetId
                FactScope.ENTRY -> snapshot.entries.any { it.instanceId == fact.source.sourceInstanceId && it.definition.entry.id == entry.id } && fact.source.choiceId == choice.id
                FactScope.NONE -> false
            } }.map { it.value }.toMutableSet()
            if (choice.distinctScope == FactScope.ENTRY) {
                excluded += snapshot.selectedValues.filter { decision -> decision.slot.choiceId == choice.id && snapshot.entries.any {
                    it.instanceId == decision.slot.sourceInstanceId && it.definition.entry.id == entry.id
                } }.map { it.value }
            }
            if (choice.options.count { it.id !in excluded } < choice.count) {
                return EntryEligibility(entry.id, Eligibility.INELIGIBLE, listOf(diagnostic("valueExhausted",
                    DiagnosticKind.INVALID_SELECTION, "Not enough distinct ${choice.kind} options remain at acquisition.", slot, entry.id)))
            }
        }
        entry.mechanics.armorAdvancement?.let { advancement ->
            val facts = selectionTimeFacts.forCandidate(entry, slot)
            val highest = advancement.order.indexOfLast { it in facts.equipmentProficiencies }
            if (highest < 0 || highest + advancement.steps > advancement.order.lastIndex) {
                return EntryEligibility(entry.id, Eligibility.INELIGIBLE, listOf(diagnostic("armorAdvancement",
                    DiagnosticKind.INVALID_SELECTION, "Armor advancement needs an independent starting proficiency below the authored cap.", slot, entry.id)))
            }
        }
        val result = evaluate(Prerequisite.AllOf(listOfNotNull(entry.mechanics.access) + entry.mechanics.prerequisites + Prerequisite.Always))
        if (entry.mechanics.version == 1 && entry.coverage.status != CoverageStatus.SUPPORTED) {
            val notice = coverageDiagnostic(entry, slot)
            return result.copy(status = if (result.status == Eligibility.ELIGIBLE) Eligibility.INCOMPLETE else result.status,
                diagnostics = result.diagnostics + notice)
        }
        return result
    }

    private fun leafEligibility(entry: ContentEntry, slot: ChoiceSlotId, selected: Set<String>, prerequisite: Prerequisite): EntryEligibility {
        val errors = mutableListOf<Diagnostic>()
        val unmet = mutableListOf<UnmetCondition>()
        val factBlockers = if (factsOnly) blockers.filter { it !in unfilledChoiceBlockers } else blockers
        var unresolved = false
        var incomplete = false
        var invalid = false
        val selectionLevel = decisionLevels[slot]
        val historical = selectionLevel != null && selectionLevel < document.level && prerequisite !is Prerequisite.Level && prerequisite !is Prerequisite.Always
        if (!factsOnly && entry.mechanics.version >= 2 && prerequisite !is Prerequisite.Level &&
            prerequisite !is Prerequisite.Always && prerequisite !is Prerequisite.Unresolved && prerequisite !is Prerequisite.Unadapted) {
            val facts = selectionTimeFacts.forCandidate(entry, slot)
            return facts.leafEligibility(entry, slot, facts.entries.map { it.definition.entry.id }.toSet(), prerequisite)
        }
        if (!factsOnly && (selfDependency(entry, prerequisite) || historical)) {
            incomplete = true
            errors += diagnostic("prerequisiteDependency", DiagnosticKind.INCOMPLETE_AUTOMATION,
                "Eligibility needs independent or historical prerequisite evaluation; this proof cannot establish it from current benefits.", slot, entry.id)
            return EntryEligibility(entry.id, Eligibility.INCOMPLETE, errors, listOf(UnmetCondition.Unchecked(UncheckedReason.DEPENDENCY)))
        }
        val satisfied: Boolean? = when (prerequisite) {
            is Prerequisite.Always -> true
            is Prerequisite.AllOf, is Prerequisite.AnyOf -> error("Groups are evaluated recursively")
            is Prerequisite.ClassPowerSource, is Prerequisite.EquipmentProficiency -> {
                val classes = entries.filter { it.definition.entry.category == EntryCategory.CLASS }
                val qualifyingMulticlasses = if (prerequisite is Prerequisite.ClassPowerSource && entry.category in setOf(EntryCategory.FEAT, EntryCategory.PARAGON_PATH)) {
                    entries.mapNotNull { it.definition.entry.mechanics.multiclassFor }.distinct().map {
                        (content.entries[it] as? ContractResult.Available)?.value?.entry?.mechanics?.classProfile
                    }
                } else emptyList()
                val known = classes.mapNotNull { it.definition.entry.mechanics.classProfile } + qualifyingMulticlasses.filterNotNull()
                val matches = when (prerequisite) {
                    is Prerequisite.ClassPowerSource -> known.any { prerequisite.powerSource in it.powerSources }
                    is Prerequisite.EquipmentProficiency -> prerequisite.equipment in equipmentProficiencies
                    else -> false
                }
                when {
                    matches -> true
                    factBlockers.isNotEmpty() -> { unresolved = true; null }
                    known.size != classes.size + qualifyingMulticlasses.size -> {
                        incomplete = true
                        errors += diagnostic("classFactsUnavailable", DiagnosticKind.INCOMPLETE_AUTOMATION,
                            "A legacy class has no shared source/proficiency facts.", slot, entry.id)
                        unmet += UnmetCondition.Unchecked(UncheckedReason.CLASS_FACTS_UNAVAILABLE)
                        null
                    }
                    else -> false
                }
            }
            is Prerequisite.Size -> {
                val ancestries = entries.filter { it.definition.entry.category == EntryCategory.ANCESTRY }
                val sizes = ancestries.mapNotNull { it.definition.entry.mechanics.size }.distinct()
                when {
                    factBlockers.isNotEmpty() -> { unresolved = true; null }
                    ancestries.isEmpty() || ancestries.any { it.definition.entry.mechanics.size == null } || sizes.size != 1 -> {
                        incomplete = true
                        errors += diagnostic("sizeFactsUnavailable", DiagnosticKind.INCOMPLETE_AUTOMATION,
                            "Size requires one unambiguous structured ancestry size.", slot, entry.id)
                        unmet += UnmetCondition.Unchecked(UncheckedReason.SIZE_FACTS_UNAVAILABLE)
                        null
                    }
                    else -> sizes.single() == prerequisite.size
                }
            }
            is Prerequisite.Selected -> {
                val candidates = entries.filter { !it.granted && it.definition.entry.category == prerequisite.category }
                val matches = candidates.any {
                    val mechanics = it.definition.entry.mechanics
                    when (prerequisite.category) {
                        EntryCategory.FEAT -> mechanics.multiclassFor != null
                        EntryCategory.POWER -> mechanics.powerProfile?.usage == prerequisite.filters.usage
                        else -> false
                    }
                }
                when {
                    matches -> true
                    factBlockers.isNotEmpty() -> { unresolved = true; null }
                    prerequisite.category == EntryCategory.POWER && candidates.any { it.definition.entry.mechanics.powerProfile == null } -> {
                        incomplete = true
                        errors += diagnostic("selectedFactsUnavailable", DiagnosticKind.INCOMPLETE_AUTOMATION,
                            "A selected power has no structured level/usage profile.", slot, entry.id)
                        unmet += UnmetCondition.Unchecked(UncheckedReason.SELECTED_FACTS_UNAVAILABLE)
                        null
                    }
                    else -> false
                }
            }
            is Prerequisite.Unavailable -> {
                errors += diagnostic("unavailableCondition", DiagnosticKind.INVALID_SELECTION,
                    "${prerequisite.text}: ${prerequisite.reason}", slot, entry.id)
                unmet += UnmetCondition.Unavailable(prerequisite)
                false
            }
            is Prerequisite.Unresolved -> {
                incomplete = true
                errors += diagnostic("unresolvedCondition", DiagnosticKind.INCOMPLETE_AUTOMATION,
                    "${prerequisite.text}: ${prerequisite.reason}", slot, entry.id)
                unmet += UnmetCondition.Unresolved(prerequisite)
                null
            }
            is Prerequisite.Level -> (selectionLevel ?: document.level) >= prerequisite.minimum
            is Prerequisite.Entry -> {
                val multiclassMatch = entry.category in setOf(EntryCategory.FEAT, EntryCategory.PARAGON_PATH) &&
                    entries.any { it.definition.entry.category == EntryCategory.FEAT && it.definition.entry.mechanics.multiclassFor == prerequisite.entryId } &&
                    (content.entries[prerequisite.entryId] as? ContractResult.Available)?.value?.entry?.category == EntryCategory.CLASS
                if (prerequisite.entryId in selected || multiclassMatch || facts.any { it.kind == FactKind.ANCESTRY_QUALIFICATION && it.value == prerequisite.entryId }) {
                    true
                } else if (factBlockers.isNotEmpty() || content.entries[prerequisite.entryId] !is ContractResult.Available) {
                    unresolved = true
                    null
                } else {
                    false
                }
            }
            is Prerequisite.AbilityPoints -> {
                val values = if (entry.mechanics.version >= 2) abilityFacts else abilityValues
                when (val value = values.getValue(prerequisite.ability).value) {
                    is ContractResult.Available -> value.value.total >= prerequisite.minimum
                    is ContractResult.Unavailable -> {
                        when {
                            value.diagnostics.any { it.kind == DiagnosticKind.UNRESOLVED_CONTENT } -> unresolved = true
                            value.diagnostics.any { it.kind == DiagnosticKind.INVALID_SELECTION } -> invalid = true
                            else -> incomplete = true
                        }
                        errors += value.diagnostics.map { it.copy(slot = slot, entryId = entry.id) }
                        null
                    }
                }
            }
            is Prerequisite.Proficiency -> {
                val skill = prerequisite.skill.current
                if (skill == null) {
                    // The content still names a removed skill, so the requirement waits for review instead of failing.
                    val review = Prerequisite.Unadapted(
                        "${prerequisite.rank.title} in ${prerequisite.skill.title}, which is not a 2.0 skill")
                    incomplete = true
                    errors += diagnostic("retiredSkill", DiagnosticKind.INCOMPLETE_AUTOMATION,
                        "Prerequisite needs adaptation: ${review.sourceText}", slot, entry.id)
                    unmet += UnmetCondition.Unadapted(review)
                    null
                } else if (finalRank(skill) >= prerequisite.rank) {
                    true
                } else if (factBlockers.isNotEmpty()) {
                    unresolved = true
                    null
                } else {
                    false
                }
            }
            is Prerequisite.Unadapted -> {
                incomplete = true
                errors += diagnostic("unadaptedPrerequisite", DiagnosticKind.INCOMPLETE_AUTOMATION,
                    "Prerequisite needs adaptation: ${prerequisite.sourceText}", slot, entry.id)
                unmet += UnmetCondition.Unadapted(prerequisite)
                null
            }
        }
        if (satisfied == false) {
            invalid = true
            errors += diagnostic("prerequisite", DiagnosticKind.INVALID_SELECTION,
                "Unsatisfied prerequisite: $prerequisite", slot, entry.id)
            unmet += UnmetCondition.Failed(prerequisite)
        }
        if (unresolved) {
            errors += diagnostic("prerequisiteUnavailable", DiagnosticKind.UNRESOLVED_CONTENT,
                "Prerequisites depend on unavailable definitions or calculations.", slot, entry.id)
            unmet += UnmetCondition.Unchecked(UncheckedReason.DEFINITIONS_UNAVAILABLE)
        }
        return EntryEligibility(entry.id, when {
            invalid -> Eligibility.INELIGIBLE
            unresolved -> Eligibility.UNRESOLVED
            incomplete -> Eligibility.INCOMPLETE
            else -> Eligibility.ELIGIBLE
        }, errors, unmet)
    }

    /** Preserve the legacy dependency check while sharing the selection-time implementation. */
    private fun selfDependency(entry: ContentEntry, prerequisite: Prerequisite): Boolean =
        selectionTimeFacts.selfDependency(entry, prerequisite)

    private fun invalid(code: String, message: String, slot: ChoiceSlotId, entryId: String? = null) {
        diagnostics += diagnostic(code, DiagnosticKind.INVALID_SELECTION, message, slot, entryId)
    }

    /** Record a typed slot issue beside the diagnostic that presents it; editors decide from the issue. */
    private fun issue(slot: ChoiceSlotId, issue: SlotIssue) {
        slotIssues.getOrPut(slot) { mutableListOf() } += issue
    }
}

private fun diagnostic(code: String, kind: DiagnosticKind, message: String, slot: ChoiceSlotId? = null, entryId: String? = null) =
    Diagnostic("engine.$code", kind, message, slot, entryId)

private fun missing(message: String, slot: ChoiceSlotId? = null, entryId: String? = null) = ContractResult.Unavailable(
    listOf(diagnostic("missingDefinition", DiagnosticKind.UNRESOLVED_CONTENT, message, slot, entryId)))

/** The coverage notice for an entry whose automation is not fully supported, wherever it is activated or checked. */
private fun coverageDiagnostic(entry: ContentEntry, slot: ChoiceSlotId) = diagnostic("coverage", DiagnosticKind.INCOMPLETE_AUTOMATION,
    "${entry.presentation.title}: ${entry.coverage.status}. ${entry.coverage.limitations.joinToString()}", slot, entry.id)
