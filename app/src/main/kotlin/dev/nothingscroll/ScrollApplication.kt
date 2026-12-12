package dev.nothingscroll

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.flow.MutableStateFlow

@HiltAndroidApp
class ScrollApplication : Application()

object Connection {
    val connected = MutableStateFlow(false)
    val warning = MutableStateFlow<String?>(null)
}
