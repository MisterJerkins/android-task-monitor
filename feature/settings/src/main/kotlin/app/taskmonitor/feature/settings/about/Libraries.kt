package app.taskmonitor.feature.settings.about

import android.content.res.Resources
import androidx.annotation.RawRes
import app.taskmonitor.feature.settings.R

/** Licenses of the app and of what it is made of, with their full texts. */
internal enum class License(val title: String, @param:RawRes val text: Int) {
    Apache("Apache License 2.0", R.raw.settings_license_apache_2_0),
    Mit("MIT License", R.raw.settings_license_mit),
    Gpl("GNU General Public License 3", R.raw.settings_license_gpl_3_0),
    ;

    fun readText(resources: Resources): String = resources.openRawResource(text).bufferedReader().use { it.readText() }
}

/** @property copyright line of the authors, as their license asks to keep it */
internal data class Library(val name: String, val copyright: String, val license: License)

/** Everything from outside that gets into the app. Add a library here together with its dependency. */
internal val libraries = listOf(
    Library("AndroidX and Jetpack Compose", "Copyright The Android Open Source Project", License.Apache),
    Library("colormath", "Copyright (c) 2021 AJ Alt", License.Mit),
    Library("Dagger and Hilt", "Copyright The Dagger Authors", License.Apache),
    Library("Guava", "Copyright The Guava Authors", License.Apache),
    Library("Kotlin", "Copyright JetBrains s.r.o. and Kotlin Programming Language contributors", License.Apache),
    Library("kotlinx.coroutines", "Copyright JetBrains s.r.o. and contributors", License.Apache),
    Library("kotlinx.serialization", "Copyright JetBrains s.r.o. and contributors", License.Apache),
    Library("libsu", "Copyright John \"topjohnwu\" Wu", License.Apache),
    Library("Material Color Utilities", "Copyright Google LLC", License.Apache),
    Library("Material Symbols", "Copyright Google LLC", License.Apache),
    Library("MaterialKolor", "Copyright (c) 2026 Jordon de Hoog", License.Mit),
    Library("Okio", "Copyright Square, Inc.", License.Apache),
    Library("Poko", "Copyright Drew Hamilton", License.Apache),
    Library("Shizuku API", "Copyright (c) 2021 RikkaW", License.Mit),
)
