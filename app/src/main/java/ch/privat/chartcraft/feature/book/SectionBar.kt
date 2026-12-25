package ch.privat.chartcraft.feature.book

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import ch.privat.chartcraft.ui.components.TextTab
import ch.privat.chartcraft.ui.theme.Spacing
import kotlinx.coroutines.launch

/** Merkt sich, wie weit unten im Kapitel jeder Abschnitt beginnt. */
internal class SectionMarks {
    /** Der ganze scrollbare Inhalt. Er wird immer vor seinen Abschnitten platziert. */
    var content: LayoutCoordinates? = null
    private val tops = mutableStateMapOf<String, Int>()

    /** Titel und Anfang, von oben nach unten. */
    val sections: List<Pair<String, Int>> get() = tops.toList().sortedBy { it.second }

    fun mark(title: String): Modifier = Modifier.onPlaced { section ->
        val parent = content?.takeIf { it.isAttached } ?: return@onPlaced
        tops[title] = parent.localPositionOf(section).y.toInt()
    }
}

/** Welcher Abschnitt gerade gelesen wird. Ganz unten ist es der letzte, auch wenn er nicht bis oben reicht. */
internal fun currentSection(tops: List<Int>, scroll: Int, maxScroll: Int, reach: Int): Int = when {
    tops.isEmpty() -> 0
    maxScroll > 0 && scroll >= maxScroll -> tops.lastIndex
    else -> tops.indexOfLast { it <= scroll + reach }.coerceAtLeast(0)
}

/** Springt zu einem Abschnitt und läuft beim Lesen mit. */
@Composable
internal fun SectionBar(marks: SectionMarks, scroll: ScrollState) {
    val sections by remember(marks) { derivedStateOf { marks.sections } }
    val reach = with(LocalDensity.current) { Spacing.xl.roundToPx() }
    val gap = with(LocalDensity.current) { Spacing.m.roundToPx() }
    val current by remember(marks, scroll, reach) {
        derivedStateOf { currentSection(sections.map { it.second }, scroll.value, scroll.maxValue, reach) }
    }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    LaunchedEffect(current) { list.animateScrollToItem(current) }
    LazyRow(Modifier.selectableGroup(), state = list, contentPadding = PaddingValues(horizontal = Spacing.xs)) {
        itemsIndexed(sections, key = { _, section -> section.first }) { index, (title, top) ->
            TextTab(title, isSelected = index == current, onClick = { scope.launch { scroll.animateScrollTo(top - gap) } })
        }
    }
}
