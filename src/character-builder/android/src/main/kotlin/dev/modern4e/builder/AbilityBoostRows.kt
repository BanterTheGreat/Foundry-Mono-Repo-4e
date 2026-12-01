package dev.modern4e.builder

/**
 * One ability on the boost sheet or a boost card.
 *
 * @property points the one value shown: the ability as of this milestone, with its draft boost applied.
 * @property score the boosted score behind [points], which decides the bank marker.
 * @property enabled whether the row can be pressed.
 */
internal data class AbilityBoostRow(val ability: Ability, val points: Int, val score: AbilityScore, val role: AbilityRole?,
    val chosen: Boolean, val enabled: Boolean) {
    /** Only a score that banks its boosts has a marker. */
    val showsBank: Boolean get() = score.points >= AbilityBoosts.BANKS_FROM
}

/** Each ability's points before any boost, as the rules engine counts them. */
private fun startingPoints(document: CharacterDocument): Map<Ability, Int> {
    val points = document.abilities.points
    return if (points.values.any { it != 0 }) points else mapOf(document.abilities.mainAbility to 4)
}

/** The saved decisions with the boosts of [level] replaced by the draft [picks]. */
private fun boostDraft(document: CharacterDocument, level: Int, picks: Set<Ability>): List<LevelDecisions> =
    document.levels.filterNot { it.level == level } + LevelDecisions(level, abilityAdvancements = listOf(
        AbilityAdvancement(AdvancementRules.abilitySlot(level), picks.associateWith { 1 })))

/**
 * The six abilities at a milestone.
 *
 * @param picks the draft boosts of a chosen milestone; an automatic milestone ignores them.
 */
internal fun abilityBoostRows(state: BuilderState, level: Int, picks: Set<Ability>): List<AbilityBoostRow> {
    val document = state.document
    val start = startingPoints(document)
    val chooses = AdvancementRules.choosesAbilityIncrease(level)
    val decisions = if (chooses) boostDraft(document, level, picks) else document.levels
    val scores = AbilityBoosts.scores(start, decisions, level)
    val boosted = AbilityBoosts.boostedAt(level, decisions)
    // Anything else that raises an ability sits on top of the boosted score, so these values agree with Overview.
    val current = AbilityBoosts.scores(start, document.levels, document.level)
    val secondary = state.rules.entries.firstOrNull { it.definition.entry.category == EntryCategory.CLASS }
        ?.definition?.entry?.mechanics?.classProfile?.secondaryAbilities.orEmpty()
    return Ability.entries.map { ability ->
        val score = scores.getValue(ability)
        val own = current.getValue(ability).points
        val other = (state.rules.overviewAbilityTotals[ability] ?: own) - own
        val role = when {
            ability == document.abilities.mainAbility -> AbilityRole.MAIN
            ability in secondary -> AbilityRole.SECONDARY
            else -> null
        }
        val chosen = ability in boosted
        AbilityBoostRow(ability, score.points + other, score, role, chosen,
            enabled = chooses && (chosen || boosted.size < AbilityBoosts.PICKS))
    }
}

/** The header of a chosen milestone's boost sheet. */
internal fun abilityBoostTally(level: Int, picked: Int, planned: Boolean): PickTally =
    PickTally("Level $level ability boosts",
        "Choose ${AbilityBoosts.PICKS} different abilities" + if (planned) " · planned" else "",
        total = AbilityBoosts.PICKS, used = picked)

/**
 * Warns about the first later milestone whose saved boosts land differently with the draft [picks]. The automatic
 * milestone counts once the character reaches it or a later pick is saved.
 */
internal fun abilityBoostImpact(document: CharacterDocument, level: Int, picks: Set<Ability>): String? {
    if (picks == AbilityBoosts.boostedAt(level, document.levels)) {
        return null
    }
    val start = startingPoints(document)
    val draft = boostDraft(document, level, picks)
    val milestones = (level + 1..AdvancementRules.schedule.size).filter {
        AbilityBoosts.boostedAt(it, document.levels).isNotEmpty()
    }
    val lastChosen = milestones.lastOrNull(AdvancementRules::choosesAbilityIncrease) ?: 0
    for (later in milestones) {
        if (AdvancementRules.boostsEveryAbility(later) && later > document.level && lastChosen < later) {
            continue
        }
        val boosted = AbilityBoosts.boostedAt(later, document.levels)
        val saved = AbilityBoosts.scores(start, document.levels, later)
        val drafted = AbilityBoosts.scores(start, draft, later)
        val changed = Ability.entries.filter { it in boosted && saved[it] != drafted[it] }
        if (changed.isNotEmpty()) {
            val score = drafted.getValue(changed.first())
            val name = changed.first().name.lowercase().replaceFirstChar { it.titlecase() }
            val result = Progression.abilityPointsLabel(score.points) + if (score.banked) " with a banked boost" else ""
            val more = if (changed.size > 1) ", and ${changed.size - 1} more change" else ""
            return "Saving changes level $later: $name becomes $result$more."
        }
    }
    return null
}
