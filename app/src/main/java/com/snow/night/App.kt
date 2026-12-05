package com.snow.night

import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.snow.night.data.Container
import com.snow.night.data.ContainerStore
import com.snow.night.ui.Ec
import com.snow.night.ui.FormScreen
import com.snow.night.ui.ListScreen

private const val KERNEL_CONNECTED = true

private sealed interface Screen {
    data object Home : Screen
    data class Form(val editing: Container?) : Screen
}

@Composable
fun App(store: ContainerStore) {
    val context = LocalContext.current
    var containers by remember { mutableStateOf(store.list()) }
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
    var pendingDelete by remember { mutableStateOf<Container?>(null) }

    BackHandler(enabled = screen is Screen.Form) { screen = Screen.Home }

    Scaffold(containerColor = Color.White) { inner ->
        val pad = Modifier.padding(inner)
        when (val s = screen) {
            Screen.Home -> ListScreen(
                containers = containers,
                running = ContainerRuntime.running,
                kernelConnected = KERNEL_CONNECTED,
                onCreate = { screen = Screen.Form(null) },
                onOpen = { ContainerRuntime.open(context, it) },
                onStop = { ContainerRuntime.stop(it.id) },
                onEdit = { screen = Screen.Form(it) },
                onDelete = { pendingDelete = it },
                modifier = pad,
            )
            is Screen.Form -> FormScreen(
                editing = s.editing,
                onCancel = { screen = Screen.Home },
                onShortcut = { Shortcut.pin(context, it) },
                onSave = { c, count ->
                    if (s.editing == null) store.create(c, count) else store.update(c)
                    containers = store.list()
                    screen = Screen.Home
                },
                modifier = pad,
            )
        }
    }

    pendingDelete?.let { c ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = Color.White,
            title = { Text("Confirm") },
            text = { Text("Delete ${c.name}? Its data will be deleted too.") },
            confirmButton = {
                TextButton(onClick = {
                    ContainerRuntime.delete(context, store, c.id)
                    containers = store.list()
                    pendingDelete = null
                }) { Text("Delete", color = Ec.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            },
        )
    }
}
