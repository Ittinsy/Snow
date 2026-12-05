package com.snow.night

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.snow.night.data.Container
import com.snow.night.data.ContainerStore
import java.lang.ref.WeakReference

object ContainerRuntime {
    const val EXTRA_ID = "container_id"

    var running by mutableStateOf<Set<Int>>(emptySet())
        private set

    private val activities = mutableMapOf<Int, WeakReference<ContainerActivity>>()

    fun register(id: Int, activity: ContainerActivity) {
        activities[id] = WeakReference(activity)
        running = running + id
    }

    fun unregister(id: Int, activity: ContainerActivity) {
        if (activities[id]?.get() === activity) {
            activities.remove(id)
            running = running - id
            Profiles.cleanup(activity.applicationContext)
        }
    }

    fun intent(context: Context, c: Container) = Intent(context, ContainerActivity::class.java).apply {
        action = Intent.ACTION_VIEW
        data = uriOf(c.id)
        putExtra(EXTRA_ID, c.id)
        addFlags(Intent.FLAG_ACTIVITY_NEW_DOCUMENT)
    }

    fun open(context: Context, c: Container) {
        context.startActivity(intent(context, c))
    }

    fun stop(id: Int) {
        activities[id]?.get()?.finishAndRemoveTask()
    }

    fun delete(context: Context, store: ContainerStore, id: Int) {
        activities.remove(id)?.get()?.release()
        running = running - id
        context.getSystemService(ActivityManager::class.java).appTasks
            .filter { it.taskInfo.baseIntent.data == uriOf(id) }
            .forEach { it.finishAndRemoveTask() }
        store.delete(id)
        Profiles.cleanup(context)
        Shortcut.disable(context, id)
    }

    private fun uriOf(id: Int): Uri = Uri.parse("container://$id")
}
