package dev.modern4e.builder

/**
 * Applies the ability boost milestones. The starting points and saved picks determine the totals at each level.
 */
object AbilityBoosts {
    /** How many different abilities a chosen milestone boosts. */
    const val PICKS = 3

    /**
     * The abilities [level] boosts: all six at an automatic milestone, the saved picks at a chosen one (including an
     * unfinished set), and none elsewhere or for an unusable record.
     */
    fun boostedAt(level: Int, decisions: List<LevelDecisions>): Set<Ability> {
        if (AdvancementRules.boostsEveryAbility(level)) {
            return Ability.entries.toSet()
        }
        val record = decisions.singleOrNull { it.level == level }?.abilityAdvancements?.singleOrNull()
        return record?.takeIf { AdvancementRules.usableAdvancement(level, it) }?.increases?.keys.orEmpty()
    }

    /**
     * Every ability after the milestones up to and including [through].
     *
     * @param start each ability's points before any boost; a missing ability starts at 0.
     * @param decisions the saved level decisions; those above [through] are ignored.
     */
    fun scores(start: Map<Ability, Int>, decisions: List<LevelDecisions>, through: Int): Map<Ability, Int> {
        var scores = Ability.entries.associateWith { start[it] ?: 0 }
        for (level in 1..through) {
            val boosted = boostedAt(level, decisions)
            if (boosted.isNotEmpty()) {
                scores = scores.mapValues { (ability, score) -> if (ability in boosted) score + 1 else score }
            }
        }
        return scores
    }
}
