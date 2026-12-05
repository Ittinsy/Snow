package com.snow.night.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snow.night.data.Container
import com.snow.night.data.Presets

@Composable
fun ListScreen(
    containers: List<Container>,
    running: Set<Int>,
    kernelConnected: Boolean,
    onCreate: () -> Unit,
    onOpen: (Container) -> Unit,
    onStop: (Container) -> Unit,
    onEdit: (Container) -> Unit,
    onDelete: (Container) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().padding(16.dp)) {
        if (!kernelConnected) {
            KernelAlert()
            Spacer(Modifier.height(12.dp))
        }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            EcButton("Create", onCreate)
            Spacer(Modifier.weight(1f))
            val active = containers.count { it.id in running }
            Text("${containers.size} total, $active running", fontSize = 12.sp, color = Ec.Muted)
        }

        Spacer(Modifier.height(12.dp))

        if (containers.isEmpty()) {
            Text("No containers yet. Tap Create to add one.", fontSize = 14.sp, color = Ec.Muted)
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                items(containers, key = { it.id }) { c ->
                    ContainerCard(
                        c = c,
                        isRunning = c.id in running,
                        onOpen = { onOpen(c) },
                        onStop = { onStop(c) },
                        onEdit = { onEdit(c) },
                        onDelete = { onDelete(c) },
                    )
                }
            }
        }
    }
}

@Composable
private fun KernelAlert() {
    Surface(
        color = Ec.WarningBg,
        shape = RoundedCornerShape(4.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            "Kernel not connected. Every container opens a blank page for now.",
            fontSize = 13.sp,
            color = Ec.Warning,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun ContainerCard(
    c: Container,
    isRunning: Boolean,
    onOpen: () -> Unit,
    onStop: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        color = Color.White,
        shape = RoundedCornerShape(4.dp),
        border = BorderStroke(1.dp, Ec.BorderLight),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen),
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isRunning) {
                    Box(Modifier.size(8.dp).background(Ec.Success, CircleShape))
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    "#${c.slot}  ${c.name}",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Ec.Text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                "${Presets.countryName(c.country)}  ${c.lang}  ${c.timezone}",
                fontSize = 12.sp,
                color = Ec.Muted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (isRunning) EcButton("Stop", onStop, color = Ec.Warning)
                else EcButton("Start", onOpen, color = Ec.Success)
                Spacer(Modifier.weight(1f))
                EcPlainButton("Edit", onEdit, enabled = !isRunning)
                Spacer(Modifier.width(8.dp))
                EcButton("Delete", onDelete, color = Ec.Danger)
            }
        }
    }
}
