package com.snow.night.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snow.night.data.Container
import com.snow.night.data.Presets

@Composable
fun FormScreen(
    editing: Container?,
    onCancel: () -> Unit,
    onShortcut: (Container) -> Unit,
    onSave: (Container, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val creating = editing == null
    val initial = editing ?: Container(id = 0, name = "")

    var name by remember { mutableStateOf(initial.name) }
    var count by remember { mutableIntStateOf(1) }
    var country by remember { mutableStateOf(initial.country) }
    var lang by remember { mutableStateOf(initial.lang) }
    var timezone by remember { mutableStateOf(initial.timezone) }
    var geo by remember { mutableStateOf(initial.geo) }
    var homepage by remember { mutableStateOf(initial.homepage) }
    var canvas by remember { mutableStateOf(initial.canvas) }
    var audio by remember { mutableStateOf(initial.audio) }
    var rects by remember { mutableStateOf(initial.rects) }
    var hardware by remember { mutableStateOf(initial.hardware) }
    var worker by remember { mutableStateOf(initial.worker) }
    var blockSw by remember { mutableStateOf(initial.blockSw) }
    var webrtc by remember { mutableStateOf(initial.webrtc) }
    var dnt by remember { mutableStateOf(initial.dnt) }

    val countryOptions = remember {
        listOf(Option("custom", "Custom")) +
            Presets.COUNTRIES.map { Option(it.code, "${it.name}  ${it.lang}  ${it.timezone}") }
    }
    val langOptions = remember { Presets.LANGS.map { Option(it, Presets.langLabel(it)) } }
    val tzOptions = remember { Presets.TIMEZONES.map { Option(it, it) } }

    Column(modifier.fillMaxSize().imePadding()) {
        Text(
            if (creating) "Create containers" else "Edit container",
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            color = Ec.Text,
            modifier = Modifier.padding(16.dp),
        )
        HorizontalDivider(color = Ec.BorderLight)

        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(if (creating) "Name prefix" else "Name") },
                placeholder = { Text("Browser") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            if (creating) {
                LabeledRow("Count") {
                    EcPlainButton("-", { count = (count - 1).coerceAtLeast(1) })
                    Text(
                        "$count",
                        color = Ec.Text,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(48.dp),
                    )
                    EcPlainButton("+", { count = (count + 1).coerceAtMost(50) })
                }
            }

            PickerField(
                label = "Country preset",
                selectedValue = country,
                displayLabel = countryOptions.firstOrNull { it.value == country }?.label ?: "Custom",
                options = countryOptions,
                onPick = { code ->
                    country = code
                    Presets.COUNTRIES.firstOrNull { it.code == code }?.let {
                        lang = it.lang
                        timezone = it.timezone
                    }
                },
            )
            PickerField(
                label = "Language",
                selectedValue = lang,
                displayLabel = Presets.langLabel(lang),
                options = langOptions,
                allowCreate = true,
                onPick = {
                    lang = it
                    country = "custom"
                },
            )
            PickerField(
                label = "Timezone",
                selectedValue = timezone,
                displayLabel = timezone,
                options = tzOptions,
                onPick = {
                    timezone = it
                    country = "custom"
                },
            )

            LabeledRow("Geolocation") {
                SegButton("Block", geo == "deny") { geo = "deny" }
                Spacer(Modifier.width(8.dp))
                SegButton("Ask", geo == "ask") { geo = "ask" }
            }

            OutlinedTextField(
                value = homepage,
                onValueChange = { homepage = it },
                label = { Text("Homepage") },
                placeholder = { Text("Optional") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            ToggleRow("Canvas", canvas) { canvas = it }
            ToggleRow("Audio", audio) { audio = it }
            ToggleRow("Element size", rects) { rects = it }
            ToggleRow("Hardware", hardware) { hardware = it }
            ToggleRow("Worker", worker) { worker = it }
            LabeledRow("Service Worker") {
                SegButton("Block", blockSw) { blockSw = true }
                Spacer(Modifier.width(8.dp))
                SegButton("Allow", !blockSw) { blockSw = false }
            }
            ToggleRow("Do Not Track", dnt) { dnt = it }
            LabeledRow("WebRTC") {
                SegButton("Allow", webrtc == "allow") { webrtc = "allow" }
                Spacer(Modifier.width(8.dp))
                SegButton("Filter", webrtc == "filter") { webrtc = "filter" }
                Spacer(Modifier.width(8.dp))
                SegButton("Block", webrtc == "block") { webrtc = "block" }
            }
        }

        HorizontalDivider(color = Ec.BorderLight)
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (editing != null) EcPlainButton("Shortcut", { onShortcut(editing) })
            Spacer(Modifier.weight(1f))
            EcPlainButton("Cancel", onCancel)
            Spacer(Modifier.width(8.dp))
            EcButton("OK", {
                onSave(
                    Container(
                        id = initial.id,
                        name = name,
                        country = country,
                        lang = lang,
                        timezone = timezone,
                        geo = geo,
                        homepage = homepage,
                        canvas = canvas,
                        audio = audio,
                        rects = rects,
                        hardware = hardware,
                        worker = worker,
                        blockSw = blockSw,
                        webrtc = webrtc,
                        dnt = dnt,
                    ),
                    count,
                )
            })
        }
    }
}

@Composable
private fun LabeledRow(label: String, content: @Composable RowScope.() -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 14.sp, color = Ec.Muted, modifier = Modifier.width(110.dp))
        content()
    }
}

@Composable
private fun ToggleRow(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    LabeledRow(label) {
        SegButton("On", value) { onChange(true) }
        Spacer(Modifier.width(8.dp))
        SegButton("Off", !value) { onChange(false) }
    }
}

@Composable
private fun SegButton(text: String, selected: Boolean, onClick: () -> Unit) {
    if (selected) EcButton(text, onClick) else EcPlainButton(text, onClick)
}
