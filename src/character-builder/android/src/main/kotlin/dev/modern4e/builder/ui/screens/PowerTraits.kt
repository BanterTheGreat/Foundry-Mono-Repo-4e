package dev.modern4e.builder.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.modern4e.builder.TraitGlossary
import dev.modern4e.builder.ui.components.FolioActions
import dev.modern4e.builder.ui.components.FolioDialog
import dev.modern4e.builder.ui.components.FolioTextButton
import dev.modern4e.builder.ui.theme.*

/** A power's traits as outlined tags on its colored header; pressing one asks for its explanation. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PowerTraitRow(traits: List<String>, open: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        traits.forEach { trait ->
            // The padding around the outline is part of the press target, which the tag alone would make too small.
            Box(Modifier.clickable(onClickLabel = "Explain $trait", role = Role.Button) { open(trait) }
                .padding(vertical = 5.dp)) {
                Text(trait, Modifier.border(1.dp, Color.White, RoundedCornerShape(2.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
                    color = Color.White, fontSize = 12.sp, lineHeight = 16.sp)
            }
        }
    }
}

/** Explains one pressed trait. */
@Composable
internal fun TraitDialog(trait: String, dismiss: () -> Unit) {
    val assets = LocalContext.current.assets
    val explanations = remember(trait) { TraitGlossary.explain(TraitGlossary.load(assets), trait) }
    // Narrow enough to leave a margin on both sides of a phone.
    FolioDialog(trait, dismiss, maxWidth = 320.dp) {
        explanations.forEach { explanation ->
            if (explanations.size > 1) {
                Text(explanation.trait, Modifier.semantics { heading() }, color = Ink, fontFamily = FontFamily.Serif,
                    fontSize = 18.sp)
            }
            Text(explanation.text ?: "No explanation is written for this trait yet.",
                color = if (explanation.text == null) Dim else Ink, fontSize = 14.sp, lineHeight = 20.sp)
        }
        FolioActions { FolioTextButton("Close", action = dismiss) }
    }
}
