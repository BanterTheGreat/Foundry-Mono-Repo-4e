package dev.modern4e.builder.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.modern4e.builder.*
import dev.modern4e.builder.ui.components.*
import dev.modern4e.builder.ui.theme.*
import kotlinx.coroutines.launch

/**
 * The Swipe Folio: one entry per page under a fixed header, with Clear, the page stepper and Save in one footer row. Clear
 * shows only for a saved choice. Save chooses the open page; nothing is drafted by browsing.
 *
 * @param saved the entry the character holds, which the folio opens on.
 * @param utilityColors whether list titles take their power frequency colour.
 * @param targets the earlier powers a replacement sheet can swap, listed above the options.
 * @param clearable whether there is a saved choice to remove.
 */
@Composable
internal fun ColumnScope.SwipeFolioPicker(
    kind: SwipeFolioKind,
    level: Int,
    options: PickerOptions.Ready,
    taken: Set<String>,
    saved: String?,
    busy: Boolean,
    utilityColors: Boolean,
    replacing: Boolean,
    targets: List<EntryChoice>,
    replacementTarget: ChoiceSlotId?,
    requirementTitles: Map<String, String>,
    requirementClassIds: Set<String>,
    clearable: Boolean,
    changeTarget: (ChoiceSlotId) -> Unit,
    clear: () -> Unit,
    save: (BuilderOption) -> Unit,
) {
    val visible = options.visible
    val pager = rememberPagerState(initialPage = swipeFolioStartPage(visible, saved)) { visible.size }
    val scope = rememberCoroutineScope()
    var indexOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    // Turning the page takes back a pending Clear, so Save always means what the sheet shows.
    var clearedOn by remember { mutableStateOf<Int?>(null) }
    val page = pager.currentPage.coerceIn(0, (visible.size - 1).coerceAtLeast(0))
    val cleared = clearedOn == page
    val current = visible.getOrNull(page)
    val header = swipeFolioHeader(kind, level, visible, replacing,
        targets.firstOrNull { it.slot == replacementTarget }?.selection?.savedTitle)
    LaunchedEffect(page) {
        if (clearedOn != page) {
            clearedOn = null
        }
    }

    SwipeFolioHeaderPanel(header, cleared)

    if (indexOpen) {
        val results = visibleReaderPowers(options, query)
        val list = rememberLazyListState(initialFirstVisibleItemIndex = if (page == 0) 0 else page + targets.size)
        FolioSearchField(query, "Search ${kind.many}", Modifier.fillMaxWidth().padding(top = 6.dp)) { query = it }
        Text("${results.size} matching ${if (results.size == 1) kind.one else kind.many}",
            Modifier.padding(top = 4.dp, bottom = 6.dp), color = Dim, fontSize = 12.sp)
        LazyColumn(Modifier.weight(1f).fillMaxWidth().folioScroll(list), state = list,
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(targets, key = { "replace:${it.instanceId}" }) { old ->
                ChoiceCard("Replace ${old.selection.savedTitle}", replacementTarget == old.slot, false, true, null,
                    { changeTarget(old.slot) }, compact = true) { }
            }
            items(results, key = { "folio:${it.metadata.metadata.id}" }) { row ->
                val id = row.metadata.metadata.id
                val entry = row.option?.entry?.entry
                val titleColor = when {
                    !row.pickerSelectable(taken) -> MaterialTheme.colorScheme.error
                    utilityColors -> entry?.let(::powerChoiceUsage)?.let(::powerChoiceColor) ?: Ink
                    else -> Ink
                }
                ChoiceCard(row.metadata.metadata.title, saved == id, false, true, entry?.pickerPowerLevel()
                    ?.takeIf { kind == SwipeFolioKind.POWER }?.toString(), {
                    val target = visible.indexOfFirst { it.metadata.metadata.id == id }
                    indexOpen = false
                    query = ""
                    scope.launch { pager.scrollToPage(target) }
                }, compact = true, titleColor = titleColor, viewed = current?.metadata?.metadata?.id == id) { }
            }
        }
    } else {
        HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth().padding(top = 6.dp)
            .semantics { contentDescription = "${kind.many.replaceFirstChar { it.titlecase() }} pages" },
            pageSpacing = 12.dp, key = { visible[it].metadata.metadata.id }) { index ->
            Column(Modifier.fillMaxSize().folioScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SwipeFolioPage(kind, visible[index], taken, requirementTitles, requirementClassIds)
            }
        }
    }

    HorizontalDivider(color = Line, modifier = Modifier.padding(top = 6.dp))
    val saveButton = swipeFolioSave(current, taken, saved, cleared,
        replacementReady = !replacing || replacementTarget != null, indexOpen = indexOpen)
    // Equal sides keep the stepper centred whatever the two buttons say.
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        // The sheet closes from its handle, outside it or with Back, so this side is only for removing a saved choice.
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (clearable && !indexOpen) {
                FolioTextButton(if (cleared) "Undo" else "Clear", !busy) {
                    clearedOn = if (cleared) null else page
                }
            }
        }
        FolioPageStepper(
            page, visible.size, visible.indexOfFirst { it.metadata.metadata.id == saved }, kind.one, kind.many, indexOpen,
            savedColor = powerChoiceColor("daily") ?: Ink,
            previous = { scope.launch { pager.animateScrollToPage(page - 1) } },
            next = { scope.launch { pager.animateScrollToPage(page + 1) } },
            toggleIndex = {
                indexOpen = !indexOpen
                query = ""
            },
        )
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            FolioButton(saveButton.label, saveButton.enabled && !busy, compact = true, fillWidth = false) {
                if (cleared) {
                    clear()
                } else {
                    current?.option?.let(save)
                }
            }
        }
    }
}

/** What is being chosen, and the warning while a Clear waits to be saved. */
@Composable
private fun SwipeFolioHeaderPanel(header: SwipeFolioHeader, cleared: Boolean) {
    Surface(Modifier.fillMaxWidth(), color = Wash, border = BorderStroke(1.dp, Line), shape = RoundedCornerShape(3.dp)) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 5.dp)) {
            Text(header.title, color = Ink, fontFamily = FontFamily.Serif, fontSize = 16.sp, lineHeight = 18.sp)
            Text(if (cleared) "Cleared. Save to remove your choice." else header.subtitle,
                color = if (cleared) Accent else Dim, fontSize = 11.sp, lineHeight = 13.sp)
        }
    }
}

/** One entry in full: a power's card, or a theme's or paragon path's features and powers. */
@Composable
private fun SwipeFolioPage(kind: SwipeFolioKind, row: BuilderOptionRow, taken: Set<String>,
    requirementTitles: Map<String, String>, requirementClassIds: Set<String>) {
    val title = row.metadata.metadata.title
    val entry = row.option?.entry?.entry
    if (entry == null) {
        Text(title, color = Ink, fontFamily = FontFamily.Serif, fontSize = 18.sp)
        Text("Definition is unavailable.", color = Dim, fontSize = 12.sp)
        return
    }
    if (kind != SwipeFolioKind.POWER) {
        Text(title, color = if (row.pickerSelectable(taken)) Ink else MaterialTheme.colorScheme.error,
            fontFamily = FontFamily.Serif, fontSize = 18.sp)
    }
    val eligible = row.option?.eligibility == Eligibility.ELIGIBLE
    if (row.metadata.metadata.id in taken) {
        Text("✗ Already chosen in another slot", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
    }
    if (kind == SwipeFolioKind.POWER || !eligible) {
        EntryRequirements(row, requirementTitles, requirementClassIds)
    }
    if (kind == SwipeFolioKind.POWER) {
        PowerBlock(entry)
    } else {
        val details = remember(entry, row.advancementDefinitions) { advancementDetail(entry, row.advancementDefinitions) }
        AdvancementDetails(details)
    }
}
