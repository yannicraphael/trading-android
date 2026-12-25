package ch.privat.chartcraft.feature.book

import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.books.PdfPage
import ch.privat.chartcraft.data.content.Book as SourceBook
import ch.privat.chartcraft.ui.components.LoadState
import ch.privat.chartcraft.ui.components.MoreMenu
import ch.privat.chartcraft.ui.components.ScreenHeader
import ch.privat.chartcraft.ui.components.SkeletonBlock
import ch.privat.chartcraft.ui.components.StateContainer
import ch.privat.chartcraft.ui.theme.ChartCraftTheme
import kotlin.math.abs
import kotlinx.coroutines.launch

private const val MAX_ZOOM = 4f
private const val TAP_ZOOM = 2f

/** So viel der Breite muss man wischen, damit die Seite wechselt. */
private const val TURN_SHARE = 0.2f

/** Doppelte Breite, damit die Schrift auch vergrössert scharf bleibt. */
private const val SHARPNESS = 2

/** Seite aus einem eigenen PDF, geöffnet bei der gedruckten Seite [startPage] oder mit null bei der letzten. */
@Composable
fun PdfRoot(
    book: SourceBook,
    startPage: Int?,
    onBack: () -> Unit,
    viewModel: PdfViewModel = viewModel(key = "pdf-$book-$startPage", factory = PdfViewModel.Factory),
) {
    val state by viewModel.page.collectAsStateWithLifecycle()
    var question by rememberSaveable { mutableStateOf<PageQuestion?>(null) }
    val page = (state as? LoadState.Ready)?.data
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(book.shortTitleRes), onBack = onBack) {
            MoreMenu(stringResource(R.string.pdf_correct_title), enabled = page != null) {
                question = PageQuestion.CORRECT
            }
        }
        BoxWithConstraints(
            Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            val width = constraints.maxWidth * SHARPNESS
            LaunchedEffect(book, startPage, width) { viewModel.open(book, startPage, width) }
            StateContainer(state, viewModel::load, skeleton = { SkeletonBlock(Modifier.fillMaxSize()) }) {
                Page(it, pageLabel(viewModel.printed(it)), onTurn = viewModel::turn)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { viewModel.turn(-1) }, enabled = page != null && page.number > 1) {
                Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.pdf_previous))
            }
            TextButton(
                onClick = { question = PageQuestion.GO_TO },
                modifier = Modifier.weight(1f),
                enabled = page != null,
            ) {
                Text(
                    text = page?.let { pageLabel(viewModel.printed(it)) }.orEmpty(),
                    style = ChartCraftTheme.numbers.compact,
                )
            }
            IconButton(onClick = { viewModel.turn(1) }, enabled = page != null && page.number < page.count) {
                Icon(painterResource(R.drawable.ic_chevron_right), stringResource(R.string.pdf_next))
            }
        }
    }
    val asked = question
    if (asked != null && page != null) {
        PageDialog(
            question = asked,
            shown = viewModel.printed(page),
            onSave = {
                question = null
                when (asked) {
                    PageQuestion.GO_TO -> viewModel.goTo(it)
                    PageQuestion.CORRECT -> viewModel.correct(printed = it, wanted = startPage)
                }
            },
            onDismiss = { question = null },
        )
    }
}

/** Der Umschlag und die ersten Blätter liegen vor der gedruckten Seite 1. */
@Composable
private fun pageLabel(printed: Int): String =
    if (printed > 0) stringResource(R.string.pdf_page, printed) else stringResource(R.string.pdf_cover)

/**
 * Zwei Finger oder ein Doppeltipp vergrössern, in voller Breite blättert Wischen mit [onTurn].
 * Jede neue Seite beginnt wieder oben und in voller Breite.
 */
@Composable
private fun Page(page: PdfPage, description: String, onTurn: (by: Int) -> Unit) {
    val scroll = remember(page) { ScrollState(0) }
    var zoom by remember(page) { mutableFloatStateOf(1f) }
    var moved by remember(page) { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val drag = remember(page) { Animatable(0f) }
    val scope = rememberCoroutineScope()
    fun show(newZoom: Float, at: Offset) {
        zoom = newZoom
        moved = at.within(size, newZoom, scroll)
    }
    val transform = rememberTransformableState { zoomChange, pan, _ ->
        show((zoom * zoomChange).coerceIn(1f, MAX_ZOOM), moved + pan)
    }
    val turn by rememberUpdatedState(onTurn)
    val swipe = rememberDraggableState { scope.launch { drag.snapTo(drag.value + it) } }
    Box(
        Modifier
            .fillMaxSize()
            .clipToBounds()
            .pointerInput(page) {
                detectTapGestures(
                    onDoubleTap = { at ->
                        // Die angetippte Stelle bleibt unter dem Finger.
                        val middle = Offset(size.width / 2f, size.height / 2f)
                        val point = at + Offset(0f, scroll.value.toFloat()) - middle
                        if (zoom > 1f) show(1f, Offset.Zero) else show(TAP_ZOOM, point * (1 - TAP_ZOOM))
                    },
                )
            }
            .draggable(
                state = swipe,
                orientation = Orientation.Horizontal,
                enabled = zoom == 1f,
                onDragStopped = {
                    val by = if (drag.value < 0) 1 else -1
                    if (abs(drag.value) > size.width * TURN_SHARE && page.number + by in 1..page.count) {
                        turn(by)
                    } else {
                        scope.launch { drag.animateTo(0f) }
                    }
                },
            )
            .transformable(transform, canPan = { zoom > 1f }),
    ) {
        Box(Modifier.verticalScroll(scroll, enabled = zoom == 1f)) {
            Image(
                bitmap = remember(page) { page.image.asImageBitmap() },
                contentDescription = description,
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { size = it }
                    .graphicsLayer {
                        scaleX = zoom
                        scaleY = zoom
                        translationX = moved.x + drag.value
                        translationY = moved.y
                    },
            )
        }
    }
}

/** Begrenzt die Verschiebung auf die Ränder der Seite, auch wenn sie vor dem Vergrössern gescrollt war. */
private fun Offset.within(size: IntSize, zoom: Float, scroll: ScrollState): Offset {
    val maxX = size.width * (zoom - 1) / 2
    val maxY = size.height * (zoom - 1) / 2
    if (zoom == 1f) return Offset.Zero
    return Offset(x.coerceIn(-maxX, maxX), y.coerceIn(-maxY - (scroll.maxValue - scroll.value), maxY + scroll.value))
}

private enum class PageQuestion(@StringRes val titleRes: Int, @StringRes val textRes: Int?) {
    GO_TO(R.string.pdf_go_to, null),

    /** Je nach Ausgabe stehen vor der Seite 1 unterschiedlich viele Seiten. Eine Angabe genügt für das ganze Buch. */
    CORRECT(R.string.pdf_correct_title, R.string.pdf_correct_text),
}

@Composable
private fun PageDialog(question: PageQuestion, shown: Int, onSave: (Int) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(if (shown > 0) shown.toString() else "") }
    val number = text.toIntOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(question.titleRes)) },
        text = {
            Column {
                question.textRes?.let { Text(stringResource(it)) }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(stringResource(R.string.pdf_correct_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { number?.let(onSave) }, enabled = number != null) { Text(stringResource(R.string.done)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
