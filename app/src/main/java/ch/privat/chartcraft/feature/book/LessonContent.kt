package ch.privat.chartcraft.feature.book

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.unit.dp
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.books.startPages
import ch.privat.chartcraft.data.content.Book as SourceBook
import ch.privat.chartcraft.data.content.BookSource
import ch.privat.chartcraft.data.content.Lesson
import ch.privat.chartcraft.data.content.LessonBlock
import ch.privat.chartcraft.ui.chart.CandleSketch
import ch.privat.chartcraft.ui.components.SectionTitle
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing

private const val TABULAR_NUMBERS = "tnum"

/** Schmale Spalten trennen lange Wörter nach deutschen Regeln, unabhängig von der Sprache des Geräts. */
private val ContentLocale = LocaleList("de-CH")
private val MarkerWidth = 20.dp
private val SketchWidth = 108.dp
private val SketchHeight = 104.dp

@Composable
internal fun LessonContent(lesson: Lesson, marks: SectionMarks, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xl)) {
        lesson.sections.forEach { section ->
            Column(marks.mark(section.title), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                SectionTitle(section.title)
                section.blocks.forEach { Block(it) }
            }
        }
    }
}

@Composable
private fun Block(block: LessonBlock) = when (block) {
    is LessonBlock.Paragraph -> Text(block.text, style = lessonText())
    is LessonBlock.Points -> Points(block)
    is LessonBlock.Table -> Table(block)
    is LessonBlock.Chart -> Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        SchemaChart(block.chart)
        Text(
            text = block.caption,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    is LessonBlock.Pattern -> Pattern(block)
}

/** Das Bild ist nur eine Skizze. Alles Nötige steht im Text daneben. */
@Composable
private fun Pattern(block: LessonBlock.Pattern) = Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
    HorizontalDivider()
    Row(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CandleSketch(block.candles, Modifier.size(SketchWidth, SketchHeight))
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(block.name, style = MaterialTheme.typography.titleMedium)
            Text(block.text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun Points(block: LessonBlock.Points) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        block.items.forEachIndexed { index, item ->
            Row(
                modifier = Modifier.semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                Text(
                    text = if (block.ordered) "${index + 1}." else "•",
                    style = lessonText(),
                    modifier = Modifier.widthIn(min = MarkerWidth),
                )
                Text(item, style = lessonText())
            }
        }
    }
}

/** Zellen brechen um statt abzuschneiden, damit auch grosse Schrift vollständig lesbar bleibt. */
@Composable
private fun Table(table: LessonBlock.Table) {
    Column {
        TableRow(table.header, MaterialTheme.typography.labelLarge)
        table.rows.forEach { row ->
            HorizontalDivider()
            TableRow(row, MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun TableRow(cells: List<String>, style: TextStyle) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.s)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        cells.forEach { cell ->
            Text(
                text = cell,
                style = style.copy(
                    fontFeatureSettings = TABULAR_NUMBERS,
                    hyphens = Hyphens.Auto,
                    localeList = ContentLocale,
                ),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** Wo sich das Thema in den drei Büchern nachlesen lässt, oder der Hinweis, dass es dort nicht vorkommt. Bei [connected] Büchern öffnet jede Seitenangabe das PDF. */
@Composable
internal fun Sources(
    sources: List<BookSource>,
    connected: Set<SourceBook>,
    onOpenPage: (SourceBook, page: Int) -> Unit,
    onConnect: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        SectionTitle(stringResource(R.string.lesson_sources))
        if (sources.isEmpty()) {
            Text(
                text = stringResource(R.string.lesson_no_sources),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@Column
        }
        sources.forEach { source ->
            Text(
                text = stringResource(R.string.lesson_source, stringResource(source.book.titleRes), source.pages),
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = TABULAR_NUMBERS),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (source.book in connected) {
                FlowRow {
                    startPages(source.pages).forEach { (range, first) ->
                        TextButton(
                            onClick = { onOpenPage(source.book, first) },
                            modifier = Modifier.heightIn(min = Sizes.touchTarget),
                        ) { Text(stringResource(R.string.pdf_open, range)) }
                    }
                }
            }
        }
        if (sources.none { it.book in connected }) {
            TextButton(onClick = onConnect, modifier = Modifier.heightIn(min = Sizes.touchTarget)) {
                Text(stringResource(R.string.pdf_connect))
            }
        }
    }
}

@Composable
private fun lessonText(): TextStyle = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = TABULAR_NUMBERS)

@get:StringRes
internal val SourceBook.titleRes: Int
    get() = when (this) {
        SourceBook.SALOMON -> R.string.book_salomon
        SourceBook.MURPHY -> R.string.book_murphy
        SourceBook.ROLLER -> R.string.book_roller
    }

@get:StringRes
internal val SourceBook.shortTitleRes: Int
    get() = when (this) {
        SourceBook.SALOMON -> R.string.book_salomon_short
        SourceBook.MURPHY -> R.string.book_murphy_short
        SourceBook.ROLLER -> R.string.book_roller_short
    }
