package com.victor.gesturelauncher.data

import androidx.compose.ui.graphics.ImageBitmap

/** One app on the home screen. */
data class AppInfo(
    val label: String,
    val packageName: String,
    val activityName: String,
    val icon: ImageBitmap,
) {
    /** Unique key for the grid (some apps have more than one launcher icon). */
    val key: String get() = "$packageName/$activityName"
}
