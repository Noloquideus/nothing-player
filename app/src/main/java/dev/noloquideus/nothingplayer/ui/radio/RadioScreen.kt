package dev.noloquideus.nothingplayer.ui.radio

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.radio.RadioStation
import dev.noloquideus.nothingplayer.radio.RadioSource
import dev.noloquideus.nothingplayer.ui.components.NothingDotTitle
import dev.noloquideus.nothingplayer.ui.components.NothingLabel
import dev.noloquideus.nothingplayer.ui.components.ScreenChrome
import dev.noloquideus.nothingplayer.ui.components.SectionCard
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import dev.noloquideus.nothingplayer.ui.theme.NothingSurfaceHigh
import dev.noloquideus.nothingplayer.ui.theme.NothingWhite
import dev.noloquideus.nothingplayer.settings.tr
import dev.noloquideus.nothingplayer.settings.trNow

@Composable
fun RadioScreen(viewModel: RadioViewModel, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showAddStation by rememberSaveable { mutableStateOf(false) }
    var showFilters by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { viewModel.load() }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        ScreenChrome(tr("RADIO."), tr("INTERNET STATIONS"), onBack) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 190.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                    item {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = state.query,
                                onValueChange = viewModel::setQuery,
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                leadingIcon = { Icon(Icons.Default.Search, null) },
                                placeholder = { Text(tr("Search stations")) },
                                shape = RoundedCornerShape(14.dp),
                            )
                            Box {
                                IconButton(onClick = { showFilters = !showFilters }) {
                                    Icon(Icons.Default.Tune, tr("Filters"), tint = if (showFilters) NothingRed else NothingWhite)
                                }
                                DropdownMenu(
                                    expanded = showFilters,
                                    onDismissRequest = { showFilters = false },
                                ) {
                                    RadioFilterMenu(
                                        state = state,
                                        onSource = { viewModel.selectSource(it); showFilters = false },
                                        onTab = { viewModel.selectTab(it); showFilters = false },
                                        onCountry = { viewModel.selectCountry(it); showFilters = false },
                                        onGenre = { viewModel.selectGenre(it); showFilters = false },
                                    )
                                }
                            }
                            IconButton(onClick = { showAddStation = true }) {
                                Icon(Icons.Default.Add, tr("Add station"), tint = NothingRed)
                            }
                        }
                    }
                    state.error?.let { message ->
                        item {
                            SectionCard {
                                Text(message, color = NothingRed)
                                Button(
                                    onClick = viewModel::clearError,
                                    colors = ButtonDefaults.buttonColors(containerColor = NothingSurfaceHigh),
                                ) { Text(tr("DISMISS")) }
                            }
                        }
                    }
                    if (state.loading) {
                        item {
                            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = NothingRed)
                            }
                        }
                    }
                    if (state.radioReconnecting) {
                        item {
                            Text(tr("RECONNECTING STREAM…"), color = NothingRed, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    if (state.customStations.isNotEmpty()) {
                        item {
                            NothingLabel(tr("CUSTOM STATIONS"))
                        }
                        items(state.customStations, key = { "custom-saved-${it.stationUuid}" }) { station ->
                            StationRow(station, state, viewModel)
                        }
                    }
                    val hasActiveFilters = state.query.isNotBlank() || state.country != null || state.genre != null
                    val stations = when {
                        !hasActiveFilters -> state.stations.ifEmpty { state.featured }
                        else -> state.stations
                    }
                    if (stations.isNotEmpty()) {
                        item {
                            NothingLabel(
                                when {
                                    state.tab == RadioTab.POPULAR -> "POPULAR STATIONS"
                                    else -> tr("STATIONS")
                                },
                            )
                        }
                        if (state.tab == RadioTab.POPULAR && !hasActiveFilters) {
                            item { FeaturedStationCard(stations.first(), state, viewModel) }
                            items(stations.drop(1), key = { it.stationUuid }) { station -> StationRow(station, state, viewModel) }
                        } else {
                            items(stations, key = { it.stationUuid }) { station -> StationRow(station, state, viewModel) }
                        }
                    } else if (!state.loading && state.error == null) {
                        item {
                            Text(tr("No stations found"), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 32.dp))
                        }
                    }
            }
        }
    }
    if (showAddStation) {
        AddStationDialog(
            onDismiss = { showAddStation = false },
            onSave = { name, url, country, frequency ->
                viewModel.addCustomStation(name, url, country, frequency)
                showAddStation = false
            },
        )
    }
}

@Composable
private fun TabRow(selected: RadioTab, onSelect: (RadioTab) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            RadioTab.POPULAR to tr("POPULAR"),
            RadioTab.COUNTRIES to tr("COUNTRIES"),
            RadioTab.GENRES to tr("GENRES"),
        ).forEach { (tab, label) ->
            Surface(
                onClick = { onSelect(tab) },
                color = if (selected == tab) NothingRed else NothingSurfaceHigh,
                shape = RoundedCornerShape(18.dp),
            ) { Text(label, modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp), color = NothingWhite, fontSize = 12.sp) }
        }
    }
}

@Composable
private fun SourceRow(selected: RadioSource, onSelect: (RadioSource) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        RadioSource.entries.filterNot { it == RadioSource.CUSTOM }.forEach { source ->
            Surface(
                onClick = { onSelect(source) },
                color = if (selected == source) NothingRed else NothingSurfaceHigh,
                shape = RoundedCornerShape(14.dp),
            ) {
                Text(source.title.uppercase(), modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), color = NothingWhite, fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun FilterMenuItems(
    title: String,
    values: List<String>,
    selected: String?,
    onSelect: (String?) -> Unit,
) {
    DropdownMenuItem(
        text = { Text(title, color = NothingRed, fontWeight = FontWeight.Bold) },
        onClick = {},
        enabled = false,
    )
    DropdownMenuItem(
        text = { Text(tr("ALL")) },
        onClick = { onSelect(null) },
    )
    values.forEach { value ->
        DropdownMenuItem(
            text = { Text(if (selected == value) "✓ $value" else value) },
            onClick = { onSelect(value.takeIf { it != selected }) },
        )
    }
}

@Composable
private fun RadioFilterMenu(
    state: RadioUiState,
    onSource: (RadioSource) -> Unit,
    onTab: (RadioTab) -> Unit,
    onCountry: (String?) -> Unit,
    onGenre: (String?) -> Unit,
) {
    DropdownMenuItem(
        text = { Text(tr("RESOURCES"), color = NothingRed, fontWeight = FontWeight.Bold) },
        onClick = {},
        enabled = false,
    )
    RadioSource.entries.filterNot { it == RadioSource.CUSTOM }.forEach { source ->
        DropdownMenuItem(
            text = { Text(if (state.source == source) "✓ ${source.title.uppercase()}" else source.title.uppercase()) },
            onClick = { onSource(source) },
        )
    }
    DropdownMenuItem(
        text = { Text(tr("BROWSE"), color = NothingRed, fontWeight = FontWeight.Bold) },
        onClick = {},
        enabled = false,
    )
    listOf(
        RadioTab.POPULAR to tr("POPULAR"),
        RadioTab.COUNTRIES to tr("COUNTRIES"),
        RadioTab.GENRES to tr("GENRES"),
    ).forEach { (tab, label) ->
        DropdownMenuItem(
            text = { Text(if (state.tab == tab) "✓ $label" else label) },
            onClick = { onTab(tab) },
        )
    }
    when (state.tab) {
        RadioTab.COUNTRIES -> FilterMenuItems(tr("COUNTRY"), COUNTRIES, state.country, onCountry)
        RadioTab.GENRES -> FilterMenuItems(tr("GENRE"), GENRES, state.genre, onGenre)
        else -> Unit
    }
}

@Composable
private fun FeaturedStationCard(station: RadioStation, state: RadioUiState, viewModel: RadioViewModel) {
    SectionCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            NothingLabel(tr("ON AIR"), color = NothingRed)
            Text(
                listOfNotNull(station.bitrate?.takeIf { it > 0 }?.let { "$it KBPS" }, station.codec).joinToString(" · ").ifBlank { tr("STREAM") },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
            )
        }
        RadioArtwork(station, Modifier.fillMaxWidth().height(170.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(station.cleanName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(station.subtitle(includeSource = state.source == RadioSource.ALL), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            QualitySelector(station, viewModel)
            PlayButton(station, state, viewModel)
        }
    }
}

@Composable
private fun StationRow(station: RadioStation, state: RadioUiState, viewModel: RadioViewModel) {
    Surface(color = NothingSurface, shape = RoundedCornerShape(14.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            RadioArtwork(station, Modifier.size(48.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(station.cleanName, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(station.subtitle(includeSource = state.source == RadioSource.ALL), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (station.isCustom) {
                var confirmRemove by rememberSaveable(station.stationUuid) { mutableStateOf(false) }
                IconButton(onClick = { confirmRemove = true }) {
                    Icon(Icons.Default.DeleteOutline, tr("Remove custom station"), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (confirmRemove) AlertDialog(
                    onDismissRequest = { confirmRemove = false },
                    title = { Text(tr("Remove custom station")) },
                    text = { Text(station.cleanName) },
                    confirmButton = { TextButton(onClick = { confirmRemove = false; viewModel.removeCustomStation(station) }) { Text(tr("REMOVE")) } },
                    dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text(tr("CANCEL")) } },
                )
            }
            PlayButton(station, state, viewModel, compact = true)
        }
    }
}

@Composable
private fun PlayButton(station: RadioStation, state: RadioUiState, viewModel: RadioViewModel, compact: Boolean = false) {
    val active = state.activeStation == station.stationUuid
    val resolving = state.resolvingStation == station.stationUuid
    Surface(
        onClick = { if (active) viewModel.togglePlayPause() else viewModel.play(station) },
        modifier = Modifier.size(if (compact) 42.dp else 52.dp),
        shape = CircleShape,
        color = if (active) NothingRed else NothingSurfaceHigh,
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (resolving) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = NothingWhite)
            else Icon(if (active && state.playing) Icons.Default.Pause else Icons.Default.PlayArrow, tr("Play"), tint = NothingWhite)
        }
    }
}

@Composable
private fun RadioArtwork(station: RadioStation, modifier: Modifier = Modifier) {
    Canvas(modifier.background(Color(0xFF202020), RoundedCornerShape(14.dp))) {
        val columns = 25
        val rows = 9
        val cell = minOf(size.width / columns, size.height / rows)
        val seed = station.stationUuid.hashCode().ushr(1)
        for (y in 0 until rows) for (x in 0 until columns) {
            val wave = kotlin.math.sin(x * 0.65 + seed % 7) * 2.5 + rows / 2.0
            val lit = kotlin.math.abs(y - wave) < 1.8 || ((x * 31 + y * 17 + seed) % 19 == 0)
            drawCircle(
                color = if (lit) NothingWhite else Color(0xFF383838),
                radius = cell * 0.18f,
                center = Offset((x + .5f) * cell, (y + .5f) * cell + (size.height - rows * cell) / 2f),
            )
        }
    }
}

@Composable
private fun QualitySelector(station: RadioStation, viewModel: RadioViewModel) {
    var expanded by rememberSaveable(station.stationUuid) { mutableStateOf(false) }
    Box {
        TextButton(onClick = { expanded = true }) { Text(tr("QUALITY"), color = NothingWhite, fontSize = 10.sp) }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            RadioQuality.entries.forEach { quality ->
                DropdownMenuItem(
                    text = { Text(quality.name) },
                    onClick = { expanded = false; viewModel.play(station, quality) },
                )
            }
        }
    }
}

private fun RadioStation.subtitle(includeSource: Boolean = false): String = listOfNotNull(
    country,
    frequencyLabel?.let { "$it MHz" },
    cleanTags.firstOrNull(),
    codec?.uppercase(),
    source.title.takeIf { includeSource },
).joinToString(" · ").ifBlank { trNow("Internet radio") }

private fun sourceCaption(source: RadioSource): String = when (source) {
    RadioSource.ALL -> trNow("Search across every catalog")
    RadioSource.RADIO_BROWSER -> trNow("Community catalog · radio-browser.info")
    RadioSource.ONLINE_RADIOS -> trNow("65,000+ stations · data by onlineradios.app")
    RadioSource.SOMAFM -> trNow("Commercial-free listener-supported streams · personal use")
    RadioSource.RADIO_PARADISE -> trNow("Eclectic commercial-free radio · official streams")
    RadioSource.CUSTOM -> trNow("User stream")
}

private val COUNTRIES = listOf(trNow("Russia"), trNow("United Kingdom"), trNow("United States"), trNow("Germany"), trNow("France"), trNow("Japan"))
private val GENRES = listOf(trNow("Electronic"), trNow("Rock"), trNow("Pop"), trNow("Jazz"), "Phonk", trNow("Ambient"), trNow("Lo-Fi"), trNow("Classical"))

@Composable
private fun AddStationDialog(
    onDismiss: () -> Unit,
    onSave: (name: String, url: String, country: String, frequency: String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var url by rememberSaveable { mutableStateOf("") }
    var country by rememberSaveable { mutableStateOf("") }
    var frequency by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("ADD CUSTOM STATION")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text(tr("Station name")) }, singleLine = true)
                OutlinedTextField(url, { url = it }, label = { Text(tr("Stream URL")) }, singleLine = true)
                OutlinedTextField(country, { country = it }, label = { Text(tr("Country (optional)")) }, singleLine = true)
                OutlinedTextField(frequency, { frequency = it }, label = { Text(tr("Frequency MHz (optional)")) }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name, url, country, frequency) }) { Text(tr("SAVE"), color = NothingRed) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("CANCEL")) } },
    )
}
