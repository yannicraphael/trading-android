package ch.privat.chartcraft

import android.app.Application
import ch.privat.chartcraft.data.content.ContentRepository

class ChartCraftApplication : Application() {
    val container by lazy { AppContainer(this) }
}

/** Verbindet die Bausteine der App von Hand. Jeder existiert genau einmal. */
class AppContainer(application: Application) {
    val content = ContentRepository(application.assets::open)
}
