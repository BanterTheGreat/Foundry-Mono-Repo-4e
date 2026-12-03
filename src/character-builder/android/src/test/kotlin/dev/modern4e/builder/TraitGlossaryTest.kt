package dev.modern4e.builder

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class TraitGlossaryTest {
    private val glossary = TraitGlossary.parse(File("src/main/assets/traits.json").readText(Charsets.UTF_8))

    @Test
    fun commonTraitsAreExplained() {
        listOf("Arcane", "Beast form", "Channel divinity", "Divine", "Implement", "Lightning", "Martial", "Primal",
            "Reliable", "Stance", "Teleportation", "Weapon", "Zone").forEach { trait ->
            val explanation = TraitGlossary.explain(glossary, trait).single()
            assertEquals(trait, explanation.trait)
            assertFalse(trait, explanation.text.isNullOrBlank())
        }
    }

    @Test
    fun rattlingUsesTheRulebooksSkillName() {
        val text = requireNotNull(glossary["Rattling"])
        assertTrue(text.contains("trained in Command"))
        assertFalse(text.contains("Intimidate"))
    }

    @Test
    fun damageTypesCarryTheGeneralRuleAfterTheirFlavor() {
        val lightning = requireNotNull(glossary["Lightning"])
        assertTrue(lightning.startsWith("Electrical energy."))
        assertTrue(lightning.contains("A damage type."))
        assertFalse(requireNotNull(glossary["Acid"]).contains("See also"))
    }

    @Test
    fun aCombinedTraitIsExplainedPartByPart() {
        val parts = TraitGlossary.explain(glossary, "Cold or radiant")
        assertEquals(listOf("Cold", "Radiant"), parts.map { it.trait })
        assertEquals(listOf(glossary["Cold"], glossary["Radiant"]), parts.map { it.text })
    }

    @Test
    fun aTraitWithoutAnEntryHasNoText() {
        assertEquals(listOf(TraitExplanation("Non combat", null)), TraitGlossary.explain(glossary, "Non combat"))
        assertEquals(listOf("Implement", "Weapon"), TraitGlossary.explain(glossary, "Implement or weapon").map { it.trait })
    }
}
