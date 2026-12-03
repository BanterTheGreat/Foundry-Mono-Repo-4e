package dev.modern4e.builder.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.modern4e.builder.ui.theme.*

private val ChevronWidth = 32.dp
private val PositionWidth = 80.dp

/**
 * Pages through a folio: previous, the position (which opens the full list) and next.
 *
 * @param page the open page, from zero.
 * @param savedPage the page holding the saved choice, or -1.
 * @param one what a page holds, and [many] its plural.
 * @param indexOpen the full list is showing, so the control only leads back.
 * @param savedColor the mark for the saved page on the position line.
 */
@Composable
internal fun FolioPageStepper(
    page: Int, count: Int, savedPage: Int, one: String, many: String, indexOpen: Boolean, savedColor: Color,
    previous: () -> Unit, next: () -> Unit, toggleIndex: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (!indexOpen) {
            Chevron("Previous $one", forward = false, enabled = page > 0, action = previous)
        }
        val description = if (indexOpen) "Back to $one" else "All $many, showing ${page + 1} of $count"
        Column(
            Modifier.width(if (indexOpen) PositionWidth + ChevronWidth * 2 else PositionWidth).heightIn(min = 48.dp)
                .clip(RoundedCornerShape(3.dp)).background(Wash)
                .clickable(role = Role.Button, onClick = toggleIndex)
                .semantics(mergeDescendants = true) { contentDescription = description }
                .padding(horizontal = 3.dp, vertical = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            if (indexOpen) {
                StepperAction("Back to $one")
            } else {
                val position = buildAnnotatedString {
                    append("${page + 1}")
                    withStyle(SpanStyle(color = Dim, fontSize = 12.sp, fontStyle = FontStyle.Italic)) { append(" of ") }
                    append("$count")
                }
                Text(position, Modifier.clearAndSetSemantics { }, color = Ink, fontFamily = FontFamily.Serif,
                    fontSize = 16.sp, lineHeight = 18.sp, maxLines = 1)
                StepperAction("All $many")
                PositionLine(page, count, savedPage, savedColor)
            }
        }
        if (!indexOpen) {
            Chevron("Next $one", forward = true, enabled = page < count - 1, action = next)
        }
    }
}

@Composable
private fun StepperAction(text: String) {
    Text(text.uppercase(), Modifier.clearAndSetSemantics { }, color = Accent, fontSize = 9.sp, lineHeight = 11.sp,
        letterSpacing = 1.sp, fontWeight = FontWeight.Bold, maxLines = 1)
}

/** A hairline with a segment at the open page and a square at the saved one. */
@Composable
private fun PositionLine(page: Int, count: Int, savedPage: Int, savedColor: Color) {
    Canvas(Modifier.padding(top = 2.dp).fillMaxWidth().height(4.dp)) {
        val thickness = 2.dp.toPx()
        val top = (size.height - thickness) / 2
        val share = size.width / count.coerceAtLeast(1)
        drawRect(Line, Offset(0f, top), Size(size.width, thickness))
        val segment = maxOf(share, 6.dp.toPx())
        drawRect(Accent, Offset(minOf(page * share, size.width - segment), top), Size(segment, thickness))
        if (savedPage >= 0) {
            val mark = size.height
            drawRect(savedColor, Offset((savedPage + 0.5f) * share - mark / 2, 0f), Size(mark, mark))
        }
    }
}

/** A thin hand-drawn chevron with a full-height press target. */
@Composable
private fun Chevron(description: String, forward: Boolean, enabled: Boolean, action: () -> Unit) {
    Box(
        Modifier.size(width = ChevronWidth, height = 48.dp).clip(RoundedCornerShape(3.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = action)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(width = 7.dp, height = 12.dp)) {
            val color = if (enabled) Accent else Accent.copy(alpha = 0.25f)
            val tip = Offset(if (forward) size.width else 0f, size.height / 2)
            val back = if (forward) 0f else size.width
            drawLine(color, Offset(back, 0f), tip, 1.5.dp.toPx())
            drawLine(color, tip, Offset(back, size.height), 1.5.dp.toPx())
        }
    }
}
