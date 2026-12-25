package com.dompetjatah.app.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

/**
 * The system photo picker for one navigation icon or wallet logo, by its file key. Needs no storage permission:
 * the app only ever sees the picture the user taps.
 */
@Composable
fun rememberNavIconPicker(onPicked: (String, Uri) -> Unit): (String) -> Unit {
    // Saved, because the picker may outlive this activity.
    var waiting by rememberSaveable { mutableStateOf<String?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val key = waiting
        waiting = null
        if (uri != null && key != null) onPicked(key, uri)
    }
    return { key ->
        waiting = key
        launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
}
