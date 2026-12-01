package dev.modern4e.builder

/** An ability's points and whether it holds a banked boost toward its next point. */
data class AbilityScore(val points: Int, val banked: Boolean = false) {
    /**
     * The score after one boost. Below +4 a boost adds a point. From +4 the first boost is banked and the second one
     * clears the bank and adds the point.
     */
    fun boosted(): AbilityScore = when {
        points < AbilityBoosts.BANKS_FROM -> AbilityScore(points + 1)
        banked -> AbilityScore(points + 1)
        else -> AbilityScore(points, banked = true)
    }
}

/**
 * Replays the 2.0 ability boost milestones. Banked boosts are never saved: they follow from the starting points and the
 * picks made up to a level, so editing an earlier milestone re-evaluates every later one.
 */
object AbilityBoosts {
    /** How many different abilities a chosen milestone boosts. */
    const val PICKS = 3

    /** The score from which a boost is banked before it adds a point. */
    const val BANKS_FROM = 4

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
    fun scores(start: Map<Ability, Int>, decisions: List<LevelDecisions>, through: Int): Map<Ability, AbilityScore> {
        var scores = Ability.entries.associateWith { AbilityScore(start[it] ?: 0) }
        for (level in 1..through) {
            val boosted = boostedAt(level, decisions)
            if (boosted.isNotEmpty()) {
                scores = scores.mapValues { (ability, score) -> if (ability in boosted) score.boosted() else score }
            }
        }
        return scores
    }
}
