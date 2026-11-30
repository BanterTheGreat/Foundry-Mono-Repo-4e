package dev.modern4e.builder.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.modern4e.builder.*
import dev.modern4e.builder.ui.components.SavingSpinner
import dev.modern4e.builder.ui.theme.*

/**
 * The sheet for a chosen milestone: the boosts left, one press row per ability showing its current value, and below the
 * list how boosts work and what saving would change later.
 *
 * @param planned whether the character has not reached this milestone yet.
 * @param impact how the draft changes a later milestone, or null.
 * @param toggle receives the ability whose row was pressed.
 */
@Composable
internal fun AbilityBoostEditor(level: Int, planned: Boolean, rows: List<AbilityBoostRow>, impact: String?,
    modifier: Modifier, toggle: (Ability) -> Unit) {
    Column(modifier) {
        PickTallyHeader(abilityBoostTally(level, rows.count { it.chosen }, planned))
        Column(Modifier.weight(1f).fillMaxWidth().folioScroll(rememberScrollState()).padding(vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            rows.forEach { row -> AbilityBoostLine(row) { toggle(row.ability) } }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = SheetTextInset)) {
            HorizontalDivider(color = Line)
            Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SheetNote("Below +4 a boost adds 1. From +4, two boosts add 1: the first is banked and fills half " +
                    "the marker.")
                impact?.let {
                    Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = Ink, fontSize = 12.sp,
                        lineHeight = 15.sp)
                }
            }
        }
    }
}

/** One pressable ability: its name over its role tag, with the tick, current value and bank marker at the right. */
@Composable
private fun AbilityBoostLine(row: AbilityBoostRow, press: () -> Unit) {
    Surface(
        Modifier.fillMaxWidth().alpha(if (row.enabled) 1f else 0.5f)
            .toggleable(value = row.chosen, enabled = row.enabled, role = Role.Checkbox, onValueChange = { press() }),
        color = if (row.chosen) Wash else Paper,
        border = BorderStroke(if (row.chosen) 2.dp else 1.dp, if (row.chosen) Accent else Line),
        shape = RoundedCornerShape(2.dp),
    ) {
        Row(Modifier.heightIn(min = 58.dp).padding(horizontal = SheetTextInset, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(row.ability.name.readable(), fontFamily = FontFamily.Serif, fontSize = 17.sp, lineHeight = 20.sp)
                row.role?.let { AbilityRoleTag(it) }
            }
            // The tick sits beside the value so that a chosen row's name stays on the shared left line.
            if (row.chosen) {
                Text("✓", Modifier.padding(end = 10.dp), color = Accent, fontSize = 18.sp)
            }
            Column(Modifier.widthIn(min = 36.dp), horizontalAlignment = Alignment.End) {
                Text(Progression.abilityPointsLabel(row.points), color = if (row.chosen) Accent else Ink,
                    fontFamily = FontFamily.Serif, fontSize = 22.sp, textAlign = TextAlign.End)
                if (row.showsBank) {
                    BankMarker(row.score.banked)
                }
            }
        }
    }
}

/** The two halves of an ability's next point; a banked boost fills the first. */
@Composable
private fun BankMarker(banked: Boolean) {
    Row(Modifier.semantics(mergeDescendants = true) {
        contentDescription = if (banked) "One banked boost" else "No banked boost"
    }, horizontalArrangement = Arrangement.spacedBy(1.dp)) {
        repeat(2) { half ->
            val shape = RoundedCornerShape(1.dp)
            Box(Modifier.size(width = 7.dp, height = 5.dp)
                .background(if (banked && half == 0) Accent else Color.Transparent, shape)
                .border(1.dp, Accent, shape))
        }
    }
}

/**
 * A milestone's boosted abilities on Levels, each with its current value.
 *
 * @param rows the boosted abilities only.
 * @param edit opens the sheet; null for the automatic milestone, which has nothing to choose.
 */
@Composable
internal fun AbilityBoostCard(label: String, rows: List<AbilityBoostRow>, remaining: Int, invalid: Boolean,
    enabled: Boolean, saving: Boolean, edit: (() -> Unit)?) {
    val errorColor = MaterialTheme.colorScheme.error
    val flagged = invalid && !saving
    val action = if (edit == null) {
        Modifier
    } else {
        Modifier.clickable(enabled = enabled, onClick = edit).semantics {
            contentDescription = "Edit $label"
            if (saving) {
                stateDescription = "Saving"
            } else if (invalid) {
                stateDescription = "Needs attention"
            }
        }
    }
    Surface(Modifier.openChoice(flagged).fillMaxWidth().then(action),
        color = if (flagged) errorColor.copy(alpha = 0.10f).compositeOver(Paper) else if (saving) Wash else Paper,
        border = BorderStroke(1.dp, if (flagged) errorColor else Line)) {
        Box {
            Column(Modifier.alpha(if (saving) 0.55f else 1f).padding(horizontal = 12.dp, vertical = 6.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(label, color = if (flagged) errorColor else Dim, fontSize = 11.sp, lineHeight = 14.sp)
                    if (remaining > 0) {
                        Text("$remaining left", color = if (flagged) errorColor else Dim, fontSize = 11.sp,
                            lineHeight = 14.sp)
                    }
                }
                rows.forEach { row ->
                    Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(row.ability.name.readable(), Modifier.weight(1f), fontFamily = FontFamily.Serif,
                            fontSize = 15.sp, lineHeight = 19.sp)
                        if (row.showsBank) {
                            BankMarker(row.score.banked)
                        }
                        Text(Progression.abilityPointsLabel(row.points), Modifier.widthIn(min = 22.dp), color = Accent,
                            fontFamily = FontFamily.Serif, fontSize = 15.sp, lineHeight = 19.sp,
                            textAlign = TextAlign.End)
                    }
                }
            }
            if (saving) {
                SavingSpinner(Modifier.align(Alignment.CenterEnd).padding(end = 12.dp))
            }
        }
    }
}
