package dev.modern4e.builder

import android.content.res.AssetManager
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** One trait with its explanation, which is null when none is written. */
internal data class TraitExplanation(val trait: String, val text: String?)

/** The bundled explanations of power traits, keyed by the label shown on a power card. */
internal object TraitGlossary {
    /**
     * @param json an object of trait labels to explanation text.
     * @return the explanations by label.
     */
    fun parse(json: String): Map<String, String> =
        Json.parseToJsonElement(json).jsonObject.mapValues { it.value.jsonPrimitive.content }

    /** Read the explanations bundled with the app. */
    fun load(assets: AssetManager): Map<String, String> =
        parse(assets.open("traits.json").bufferedReader().use { it.readText() })

    /**
     * Explain a trait. A combined trait such as "Cold or radiant" without an entry of its own is explained part by part.
     *
     * @param glossary the explanations by label.
     * @param trait the label shown on the power card.
     * @return one explanation per part, in order.
     */
    fun explain(glossary: Map<String, String>, trait: String): List<TraitExplanation> {
        glossary[trait]?.let { return listOf(TraitExplanation(trait, it)) }
        return trait.split(" or ").map { part ->
            val name = part.replaceFirstChar { it.uppercaseChar() }
            TraitExplanation(name, glossary[name])
        }
    }
}
