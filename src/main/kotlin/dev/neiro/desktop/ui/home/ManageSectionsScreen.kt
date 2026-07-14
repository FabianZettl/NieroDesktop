package dev.neiro.desktop.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.neiro.desktop.data.prefs.DesktopPreferences
import dev.neiro.desktop.ui.theme.LocalNeiroPalette
import java.util.UUID
import kotlin.math.roundToInt

@Composable
fun ManageSectionsScreen(onBack: () -> Unit) {
    val palette  = LocalNeiroPalette.current
    val prefs    by DesktopPreferences.prefs.collectAsState()
    val hasLastFm = prefs.lastFmUsername.isNotBlank()

    var sections by remember(prefs.homeSectionsJson) {
        val loaded = if (prefs.homeSectionsJson.isNotBlank())
            prefs.homeSectionsJson.toHomeSectionConfigs()
        else
            DEFAULT_HOME_SECTIONS
        mutableStateOf(loaded)
    }

    fun saveSections(list: List<HomeSectionConfig>) {
        sections = list
        DesktopPreferences.save(prefs.copy(homeSectionsJson = list.toJson()))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        // ── Header ────────────────────────────────────────────────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Home anpassen",
                color = palette.textPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    saveSections(sections + HomeSectionConfig(
                        id = UUID.randomUUID().toString(),
                        title = "New Section",
                        contentType = SectionContentType.ALBUMS,
                        sortType = AlbumSortType.RECENTLY_ADDED,
                        enabled = true
                    ))
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Abschnitt hinzufügen")
            }
        }

        HorizontalDivider(color = palette.textSecondary.copy(alpha = 0.12f))

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(sections, key = { _, s -> s.id }) { index, section ->
                SectionCard(
                    config    = section,
                    hasLastFm = hasLastFm,
                    index     = index,
                    total     = sections.size,
                    onUpdate  = { transform -> saveSections(sections.map { if (it.id == section.id) transform(it) else it }) },
                    onDelete  = { saveSections(sections.filter { it.id != section.id }) },
                    onMoveUp  = {
                        if (index > 0) {
                            val list = sections.toMutableList()
                            val tmp = list[index]; list[index] = list[index - 1]; list[index - 1] = tmp
                            saveSections(list)
                        }
                    },
                    onMoveDown = {
                        if (index < sections.size - 1) {
                            val list = sections.toMutableList()
                            val tmp = list[index]; list[index] = list[index + 1]; list[index + 1] = tmp
                            saveSections(list)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun SectionCard(
    config: HomeSectionConfig,
    hasLastFm: Boolean,
    index: Int,
    total: Int,
    onUpdate: ((HomeSectionConfig) -> HomeSectionConfig) -> Unit,
    onDelete: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit
) {
    val palette  = LocalNeiroPalette.current
    var expanded by remember(config.id) { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surface)
            .border(0.5.dp, palette.textSecondary.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
    ) {
        // ── Header row ────────────────────────────────────────────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Reorder
            Column {
                IconButton(onClick = onMoveUp, enabled = index > 0, modifier = Modifier.size(28.dp)) {
                    Icon(
                        Icons.Default.KeyboardArrowUp, "Up",
                        tint = if (index > 0) palette.textPrimary else palette.textSecondary.copy(alpha = 0.3f),
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onMoveDown, enabled = index < total - 1, modifier = Modifier.size(28.dp)) {
                    Icon(
                        Icons.Default.KeyboardArrowDown, "Down",
                        tint = if (index < total - 1) palette.textPrimary else palette.textSecondary.copy(alpha = 0.3f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(Modifier.width(4.dp))

            // Title + summary
            Column(modifier = Modifier.weight(1f)) {
                Text(config.title, color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    buildSectionSummary(config),
                    color = palette.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 1
                )
            }

            // Enable toggle
            Switch(
                checked = config.enabled,
                onCheckedChange = { onUpdate { it.copy(enabled = !it.enabled) } },
                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = palette.accent),
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            // Expand / collapse
            IconButton(onClick = { expanded = !expanded }, modifier = Modifier.size(36.dp)) {
                Icon(
                    if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    null,
                    tint = palette.textSecondary
                )
            }
        }

        // ── Expanded panel ────────────────────────────────────────────────────
        AnimatedVisibility(visible = expanded, enter = expandVertically(), exit = shrinkVertically()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.background.copy(alpha = 0.4f))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HorizontalDivider(color = palette.textSecondary.copy(alpha = 0.15f))

                // Title
                NeiroTextField(
                    value = config.title,
                    onValueChange = { v -> onUpdate { it.copy(title = v) } },
                    label = "Section Title"
                )

                // Content Type
                FilterLabel("Content Type", palette.textSecondary)
                ChipRow {
                    SectionContentType.entries.forEach { type ->
                        NeiroChip(
                            label = type.displayName,
                            selected = config.contentType == type,
                            accent = palette.accent,
                            onClick = {
                                onUpdate {
                                    it.copy(
                                        contentType = type,
                                        // Top Tracks only exists as a Last.fm feature here
                                        dataSource = if (type == SectionContentType.TRACKS) DataSource.LASTFM else it.dataSource
                                    )
                                }
                            }
                        )
                    }
                }

                // Layout
                FilterLabel("Layout", palette.textSecondary)
                ChipRow {
                    SectionLayout.entries.forEach { layout ->
                        NeiroChip(layout.label, config.layout == layout, palette.accent) {
                            onUpdate { it.copy(layout = layout) }
                        }
                    }
                }

                // Item Size
                FilterLabel("Item Size", palette.textSecondary)
                ChipRow {
                    ItemSize.entries.forEach { sz ->
                        NeiroChip(sz.label, config.itemSize == sz, palette.accent) {
                            onUpdate { it.copy(itemSize = sz) }
                        }
                    }
                }

                // Item Shape
                FilterLabel("Item Shape", palette.textSecondary)
                ChipRow {
                    ItemShape.entries.forEach { shape ->
                        NeiroChip(shape.label, config.itemShape == shape, palette.accent) {
                            onUpdate { it.copy(itemShape = shape) }
                        }
                    }
                }

                // Items count
                FilterLabel("Items to Show: ${config.size}", palette.textSecondary)
                Slider(
                    value = config.size.toFloat(),
                    onValueChange = { v -> onUpdate { it.copy(size = v.roundToInt().coerceIn(1, 50)) } },
                    valueRange = 1f..50f,
                    colors = SliderDefaults.colors(thumbColor = palette.accent, activeTrackColor = palette.accent),
                    modifier = Modifier.fillMaxWidth()
                )

                // ── ALBUMS ────────────────────────────────────────────────────
                if (config.contentType == SectionContentType.ALBUMS) {
                    HorizontalDivider(color = palette.textSecondary.copy(alpha = 0.15f))
                    FilterLabel("SORT ORDER", palette.accent)
                    ChipRow {
                        AlbumSortType.entries.forEach { sort ->
                            val isLastFmSort = sort == AlbumSortType.MOST_PLAYED || sort == AlbumSortType.RECENTLY_PLAYED
                            NeiroChip(
                                label = if (hasLastFm && isLastFmSort) "⬡ ${sort.displayName}" else sort.displayName,
                                selected = config.sortType == sort,
                                accent = palette.accent
                            ) {
                                onUpdate {
                                    it.copy(
                                        sortType = sort,
                                        dataSource = if (hasLastFm && isLastFmSort) DataSource.LASTFM else DataSource.SUBSONIC
                                    )
                                }
                            }
                        }
                    }
                    if (hasLastFm) {
                        Text("⬡ = uses Last.fm data", color = palette.textSecondary, fontSize = 11.sp)
                    }

                    val albumUsesLastFm = hasLastFm && (
                        config.sortType == AlbumSortType.MOST_PLAYED ||
                        config.sortType == AlbumSortType.RECENTLY_PLAYED
                    )
                    // Self-heal sections created/left over before dataSource was wired up to the sort choice.
                    LaunchedEffect(config.id, albumUsesLastFm, config.dataSource) {
                        val expected = if (albumUsesLastFm) DataSource.LASTFM else DataSource.SUBSONIC
                        if (config.contentType == SectionContentType.ALBUMS && config.dataSource != expected) {
                            onUpdate { it.copy(dataSource = expected) }
                        }
                    }
                    if (albumUsesLastFm) {
                        FilterLabel("Last.fm Time Range", palette.textSecondary)
                        ChipRow {
                            LastFmPeriod.entries.forEach { period ->
                                NeiroChip(period.displayName, config.lastFmPeriod == period, palette.accent) {
                                    // This picker only ever shows when Last.fm is already implied —
                                    // make sure dataSource actually reflects that.
                                    onUpdate { it.copy(lastFmPeriod = period, dataSource = DataSource.LASTFM) }
                                }
                            }
                        }
                    } else {
                        NeiroTextField(
                            value = config.genre ?: "",
                            onValueChange = { v -> onUpdate { it.copy(genre = v.takeIf { it.isNotBlank() }) } },
                            label = "Genre (leave empty for all)"
                        )
                        FilterLabel("Played in Last", palette.textSecondary)
                        ChipRow {
                            listOf(null to "Any", 7 to "7 days", 14 to "14 days", 30 to "30 days",
                                   90 to "3 months", 180 to "6 months", 365 to "1 year").forEach { (days, label) ->
                                NeiroChip(label, config.playedInLastDays == days, palette.accent) {
                                    onUpdate { it.copy(playedInLastDays = days) }
                                }
                            }
                        }
                        FilterLabel("Minimum Play Count", palette.textSecondary)
                        ChipRow {
                            listOf(null to "Any", 1 to "1+", 5 to "5+", 10 to "10+",
                                   25 to "25+", 50 to "50+").forEach { (count, label) ->
                                NeiroChip(label, config.minPlayCount == count, palette.accent) {
                                    onUpdate { it.copy(minPlayCount = count) }
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Starred Only", color = palette.textPrimary, fontSize = 13.sp)
                                Text("Show only starred/favorited albums",
                                    color = palette.textSecondary, fontSize = 11.sp)
                            }
                            Switch(
                                checked = config.starredOnly,
                                onCheckedChange = { onUpdate { it.copy(starredOnly = !it.starredOnly) } },
                                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = palette.accent)
                            )
                        }
                        FilterLabel("Year Range", palette.textSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NeiroTextField(
                                value = config.yearFrom?.toString() ?: "",
                                onValueChange = { v -> onUpdate { it.copy(yearFrom = v.toIntOrNull()) } },
                                label = "From",
                                modifier = Modifier.weight(1f)
                            )
                            NeiroTextField(
                                value = config.yearTo?.toString() ?: "",
                                onValueChange = { v -> onUpdate { it.copy(yearTo = v.toIntOrNull()) } },
                                label = "To",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // ── ARTISTS ───────────────────────────────────────────────────
                if (config.contentType == SectionContentType.ARTISTS) {
                    HorizontalDivider(color = palette.textSecondary.copy(alpha = 0.15f))
                    FilterLabel("SORT ORDER", palette.accent)
                    ChipRow {
                        ArtistSortType.entries.forEach { sort ->
                            val isLastFmSort = sort == ArtistSortType.MOST_PLAYED || sort == ArtistSortType.RECENTLY_PLAYED
                            NeiroChip(
                                label = if (hasLastFm && isLastFmSort) "⬡ ${sort.displayName}" else sort.displayName,
                                selected = config.artistSortType == sort,
                                accent = palette.accent
                            ) {
                                onUpdate {
                                    it.copy(
                                        artistSortType = sort,
                                        dataSource = if (hasLastFm && isLastFmSort) DataSource.LASTFM else DataSource.SUBSONIC
                                    )
                                }
                            }
                        }
                    }
                    if (hasLastFm) {
                        Text("⬡ = uses Last.fm data", color = palette.textSecondary, fontSize = 11.sp)
                    }
                    val artistUsesLastFm = hasLastFm && (
                        config.artistSortType == ArtistSortType.MOST_PLAYED ||
                        config.artistSortType == ArtistSortType.RECENTLY_PLAYED
                    )
                    // Self-heal sections created/left over before dataSource was wired up to the sort choice.
                    LaunchedEffect(config.id, artistUsesLastFm, config.dataSource) {
                        val expected = if (artistUsesLastFm) DataSource.LASTFM else DataSource.SUBSONIC
                        if (config.contentType == SectionContentType.ARTISTS && config.dataSource != expected) {
                            onUpdate { it.copy(dataSource = expected) }
                        }
                    }
                    if (artistUsesLastFm) {
                        FilterLabel("Last.fm Time Range", palette.textSecondary)
                        ChipRow {
                            LastFmPeriod.entries.forEach { period ->
                                NeiroChip(period.displayName, config.lastFmPeriod == period, palette.accent) {
                                    onUpdate { it.copy(lastFmPeriod = period, dataSource = DataSource.LASTFM) }
                                }
                            }
                        }
                    } else {
                        NeiroTextField(
                            value = config.artistGenre ?: "",
                            onValueChange = { v -> onUpdate { it.copy(artistGenre = v.takeIf { it.isNotBlank() }) } },
                            label = "Genre (leave empty for all)"
                        )
                    }
                }

                // ── TRACKS (Last.fm Top Tracks) ───────────────────────────────
                if (config.contentType == SectionContentType.TRACKS) {
                    HorizontalDivider(color = palette.textSecondary.copy(alpha = 0.15f))
                    // Top Tracks only exists as a Last.fm feature — make sure dataSource
                    // is correct even for sections created/left over before this was enforced.
                    LaunchedEffect(config.id, config.dataSource) {
                        if (config.dataSource != DataSource.LASTFM) {
                            onUpdate { it.copy(dataSource = DataSource.LASTFM) }
                        }
                    }
                    FilterLabel("Last.fm Time Range", palette.textSecondary)
                    ChipRow {
                        LastFmPeriod.entries.forEach { period ->
                            NeiroChip(period.displayName, config.lastFmPeriod == period, palette.accent) {
                                onUpdate { it.copy(lastFmPeriod = period, dataSource = DataSource.LASTFM) }
                            }
                        }
                    }
                }

                // Delete
                HorizontalDivider(color = palette.textSecondary.copy(alpha = 0.15f))
                TextButton(
                    onClick = onDelete,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Icon(Icons.Default.Delete, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Abschnitt löschen")
                }
            }
        }
    }
}

// ── Reusable sub-components ───────────────────────────────────────────────────

@Composable
private fun FilterLabel(text: String, color: androidx.compose.ui.graphics.Color) {
    Text(text, color = color, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp)
}

@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        content()
    }
}

@Composable
private fun NeiroChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val palette = LocalNeiroPalette.current
    val bg = if (selected) accent else palette.surface
    val fg = if (selected) Color.White else palette.textSecondary
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .border(0.5.dp, if (selected) Color.Transparent else palette.textSecondary.copy(alpha = 0.2f), RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 5.dp)
    ) {
        Text(label, color = fg, fontSize = 12.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
private fun NeiroTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier.fillMaxWidth()
) {
    val palette = LocalNeiroPalette.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, color = palette.textSecondary, fontSize = 12.sp) },
        singleLine = true,
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = palette.accent,
            unfocusedBorderColor = palette.textSecondary.copy(alpha = 0.3f),
            focusedTextColor = palette.textPrimary,
            unfocusedTextColor = palette.textPrimary,
            cursorColor = palette.accent
        )
    )
}
