package ch.privat.chartcraft.feature.book

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.content.Book as SourceBook
import ch.privat.chartcraft.ui.components.EmptyState
import ch.privat.chartcraft.ui.components.LoadState
import ch.privat.chartcraft.ui.components.Note
import ch.privat.chartcraft.ui.components.NumberText
import ch.privat.chartcraft.ui.components.ScreenHeader
import ch.privat.chartcraft.ui.components.SectionTitle
import ch.privat.chartcraft.ui.components.SettingsButton
import ch.privat.chartcraft.ui.components.SkeletonBlock
import ch.privat.chartcraft.ui.components.StateContainer
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing

private const val SKELETON_ROWS = 8
private const val OPEN_ANGLE = 90f
private val NumberWidth = 40.dp

@Composable
fun ContentsRoot(
    onOpenChapter: (String) -> Unit,
    onOpenReference: () -> Unit,
    onOpenExercises: () -> Unit,
    onOpenOwnBook: (SourceBook) -> Unit,
    onConnectBooks: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: BookViewModel = viewModel(factory = BookViewModel.Factory),
) {
    val book by viewModel.book.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val lastPages by viewModel.lastPages.collectAsStateWithLifecycle()
    ContentsScreen(
        book = book,
        query = query,
        lastPages = lastPages,
        onSearch = viewModel::search,
        onOpenChapter = onOpenChapter,
        onOpenReference = onOpenReference,
        onOpenExercises = onOpenExercises,
        onOpenOwnBook = onOpenOwnBook,
        onConnectBooks = onConnectBooks,
        onOpenSettings = onOpenSettings,
        onRetry = viewModel::load,
    )
}

/** Inhaltsverzeichnis des Buchs mit Suche über alle Texte. [lastPages] enthält die verbundenen eigenen Bücher. */
@Composable
fun ContentsScreen(
    book: LoadState<Book>,
    query: String,
    lastPages: Map<SourceBook, Int>,
    onSearch: (String) -> Unit,
    onOpenChapter: (String) -> Unit,
    onOpenReference: () -> Unit,
    onOpenExercises: () -> Unit,
    onOpenOwnBook: (SourceBook) -> Unit,
    onConnectBooks: () -> Unit,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit,
) {
    var openParts by rememberSaveable { mutableStateOf(emptyList<String>()) }
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = Spacing.l)) {
        item(key = "title") {
            ScreenHeader(stringResource(R.string.book_title)) { SettingsButton(onOpenSettings) }
        }
        item(key = "search") { SearchField(query, onSearch) }
        if (book is LoadState.Ready) {
            val isSearching = query.isNotBlank()
            chapters(
                parts = book.data.search(query),
                isOpen = { isSearching || it.topic.name in openParts },
                onToggle = { part ->
                    val name = part.topic.name
                    openParts = if (name in openParts) openParts - name else openParts + name
                },
                isSearching = isSearching,
                onSearch = onSearch,
                onOpenChapter = onOpenChapter,
                onOpenReference = onOpenReference,
                onOpenExercises = onOpenExercises,
                ownBooks = { ownBooks(lastPages, onOpenOwnBook, onConnectBooks) },
            )
        } else {
            item(key = "state") {
                StateContainer(state = book, onRetry = onRetry, skeleton = { ContentsSkeleton() }) {}
            }
        }
    }
}

private fun LazyListScope.chapters(
    parts: List<BookPart>,
    isOpen: (BookPart) -> Boolean,
    onToggle: (BookPart) -> Unit,
    isSearching: Boolean,
    onSearch: (String) -> Unit,
    onOpenChapter: (String) -> Unit,
    onOpenReference: () -> Unit,
    onOpenExercises: () -> Unit,
    ownBooks: LazyListScope.() -> Unit,
) {
    if (parts.isEmpty()) {
        item(key = "empty") {
            EmptyState(
                text = stringResource(R.string.search_empty),
                actionLabel = stringResource(R.string.search_clear),
                onAction = { onSearch("") },
            )
        }
    }
    parts.forEach { part ->
        item(key = part.topic.name) {
            PartRow(part, isOpen(part), onToggle = { onToggle(part) }.takeUnless { isSearching }, Modifier.animateItem())
        }
        if (isOpen(part)) {
            items(part.chapters, key = { it.id }) { chapter ->
                EntryRow(chapter.number, chapter.card.title, chapter.card.summary, Modifier.animateItem()) {
                    onOpenChapter(chapter.id)
                }
            }
        }
    }
    if (!isSearching) {
        ownBooks()
        item(key = "practice") { PartTitle(stringResource(R.string.practice)) }
        item(key = "exercises") {
            EntryRow(
                number = stringResource(R.string.practice_letter),
                title = stringResource(R.string.exercises),
                text = stringResource(R.string.exercises_summary),
                onClick = onOpenExercises,
            )
        }
        item(key = "appendix") { PartTitle(stringResource(R.string.appendix)) }
        item(key = "reference") {
            EntryRow(
                number = stringResource(R.string.appendix_letter),
                title = stringResource(R.string.reference_title),
                text = stringResource(R.string.reference_summary),
                onClick = onOpenReference,
            )
        }
    }
}

/** Die drei Bücher als eigene PDFs, direkt zum Lesen. */
private fun LazyListScope.ownBooks(
    lastPages: Map<SourceBook, Int>,
    onOpen: (SourceBook) -> Unit,
    onConnect: () -> Unit,
) {
    item(key = "own-books") { PartTitle(stringResource(R.string.own_books)) }
    items(SourceBook.entries, key = { it.name }) { book ->
        val page = lastPages[book]
        val title = stringResource(book.titleRes)
        EntryRow(
            number = title.take(1),
            title = title,
            text = when {
                page == null -> stringResource(R.string.pdf_connect)
                page > 1 -> stringResource(R.string.pdf_continue, page)
                else -> stringResource(R.string.pdf_start)
            },
            onClick = { if (page == null) onConnect() else onOpen(book) },
        )
    }
}

@Composable
private fun SearchField(query: String, onSearch: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onSearch,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.l, vertical = Spacing.xs),
        label = { Text(stringResource(R.string.search_hint)) },
        trailingIcon = if (query.isEmpty()) {
            null
        } else {
            {
                IconButton(onClick = { onSearch("") }) {
                    Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.search_clear))
                }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        singleLine = true,
    )
}

/** Ein Teil des Buchs. Bei der Suche ist [onToggle] null, dann stehen alle Treffer offen da. */
@Composable
private fun PartRow(part: BookPart, isOpen: Boolean, onToggle: (() -> Unit)?, modifier: Modifier = Modifier) {
    val state = stringResource(if (isOpen) R.string.part_open else R.string.part_closed)
    val angle by animateFloatAsState(if (isOpen) OPEN_ANGLE else 0f)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onToggle == null) {
                    Modifier
                } else {
                    Modifier
                        .clickable(role = Role.Button, onClick = onToggle)
                        .semantics { stateDescription = state }
                },
            )
            .heightIn(min = Sizes.primaryButton)
            .padding(horizontal = Spacing.l, vertical = Spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SectionTitle(
            stringResource(R.string.part_title, part.number, stringResource(part.topic.labelRes)),
            Modifier.weight(1f),
        )
        NumberText(
            text = part.chapters.size.toString(),
            contentDescription = pluralStringResource(R.plurals.part_chapters, part.chapters.size, part.chapters.size),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (onToggle != null) {
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.graphicsLayer { rotationZ = angle },
            )
        }
    }
}

@Composable
private fun PartTitle(text: String) {
    SectionTitle(text, Modifier.padding(start = Spacing.l, top = Spacing.xl, end = Spacing.l, bottom = Spacing.xs))
}

@Composable
private fun EntryRow(
    number: String,
    title: String,
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = Sizes.touchTarget)
            .padding(horizontal = Spacing.l, vertical = Spacing.s),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalAlignment = Alignment.Top,
    ) {
        NumberText(number, Modifier.widthIn(min = NumberWidth), color = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Note(text)
        }
    }
}

@Composable
private fun ContentsSkeleton() {
    Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        repeat(SKELETON_ROWS) {
            SkeletonBlock(
                Modifier
                    .fillMaxWidth()
                    .height(Sizes.primaryButton),
            )
        }
    }
}
