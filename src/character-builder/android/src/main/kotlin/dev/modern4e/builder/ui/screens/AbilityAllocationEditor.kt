package dev.modern4e.builder.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.modern4e.builder.*
import dev.modern4e.builder.ui.components.FolioButton
import dev.modern4e.builder.ui.components.FolioStepper
import dev.modern4e.builder.ui.theme.*

/** The left line every text in the ability sheets starts on: the header's own text inset. */
internal val SheetTextInset = 12.dp

/** The space the folio scrollbar already reserves at the right of scrolling content. */
private val ScrollGutter = 8.dp

/** Insets scrolling content so both its edges line up with the header's text. */
private val ScrollingInset = Modifier.padding(start = SheetTextInset, end = SheetTextInset - ScrollGutter)

/**
 * The level 1 ability sheet: the points left, one stepper row per ability and, below the list, the allocation rule and
 * what a secondary ability is for.
 *
 * @param allocation the draft shown.
 * @param mainAbilities the main abilities the class offers; a choice is shown when there is more than one.
 * @param secondary the class's secondary abilities.
 * @param className the class title, or null before a class is chosen.
 * @param change receives the draft after each press.
 */
@Composable
internal fun AbilityAllocationEditor(allocation: AbilityAllocation, mainAbilities: List<Ability>, secondary: List<Ability>,
    className: String?, modifier: Modifier, change: (AbilityAllocation) -> Unit) {
    Column(modifier) {
        PickTallyHeader(Progression.allocationTally(allocation))
        Column(Modifier.weight(1f).fillMaxWidth().folioScroll(rememberScrollState()).padding(top = 6.dp)) {
            if (mainAbilities.size > 1) {
                Column(ScrollingInset.padding(bottom = 4.dp)) {
                    Text("Main ability", fontFamily = FontFamily.Serif)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        mainAbilities.forEach { ability ->
                            val chosen = ability == allocation.mainAbility
                            FolioButton(ability.name.readable(), true, outlined = !chosen, compact = true, fillWidth = false,
                                modifier = Modifier.weight(1f).semantics { selected = chosen }) {
                                if (!chosen) {
                                    change(Progression.changeMainAbility(allocation, ability))
                                }
                            }
                        }
                    }
                }
            }
            Progression.allocationRows(allocation, secondary).forEachIndexed { index, row ->
                if (index > 0) {
                    HorizontalDivider(ScrollingInset, color = Line)
                }
                AbilityAllocationLine(row) { delta ->
                    change(allocation.copy(points = allocation.points + (row.ability to row.value + delta)))
                }
            }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = SheetTextInset)) {
            HorizontalDivider(color = Line)
            Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SheetNote("Each gets 0 to +2. Drop one to −1 to free a point and allow one +3.")
                Progression.secondaryAbilityNote(allocation, secondary, className)?.let { SheetNote(it) }
            }
        }
    }
}

/** One ability: its name over its role tag, then its value between the steppers. A locked row disables both. */
@Composable
private fun AbilityAllocationLine(row: AbilityAllocationRow, adjust: (Int) -> Unit) {
    val name = row.ability.name.readable()
    Row(ScrollingInset.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(name, fontFamily = FontFamily.Serif, fontSize = 17.sp, lineHeight = 20.sp)
            row.role?.let { AbilityRoleTag(it) }
        }
        FolioStepper("−", "Lower $name", row.canLower) { adjust(-1) }
        Text(Progression.abilityPointsLabel(row.value), Modifier.width(48.dp), color = Accent,
            fontFamily = FontFamily.Serif, fontSize = 24.sp, textAlign = TextAlign.Center)
        FolioStepper("+", "Raise $name", row.canRaise) { adjust(1) }
    }
}

/** A small boxed label under an ability's name: filled for the main ability, outlined for a secondary one. */
@Composable
internal fun AbilityRoleTag(role: AbilityRole) {
    val main = role == AbilityRole.MAIN
    val shape = RoundedCornerShape(2.dp)
    Text(role.name, Modifier.padding(top = 2.dp)
        .background(if (main) Accent else Color.Transparent, shape)
        .border(1.dp, if (main) Accent else Line, shape)
        .padding(horizontal = 4.dp),
        color = if (main) Paper else Dim, fontSize = 9.sp, lineHeight = 12.sp, letterSpacing = 1.sp)
}

/** A quiet explanation below an ability sheet's list. */
@Composable
internal fun SheetNote(text: String) {
    Text(text, color = Dim, fontSize = 12.sp, lineHeight = 15.sp)
}
