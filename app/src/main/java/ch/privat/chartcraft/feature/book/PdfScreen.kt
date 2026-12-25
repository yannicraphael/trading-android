package ch.privat.chartcraft.feature.book

import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.books.PdfPage
import ch.privat.chartcraft.data.content.Book as SourceBook
import ch.privat.chartcraft.ui.components.LoadState
import ch.privat.chartcraft.ui.components.ScreenHeader
import ch.privat.chartcraft.ui.components.SkeletonBlock
import ch.privat.chartcraft.ui.components.StateContainer

private const val MAX_ZOOM = 4f

/** Doppelte Breite, damit die Schrift auch vergrössert scharf bleibt. */
private const val SHARPNESS = 2

/** Seite aus einem eigenen PDF, geöffnet bei der gedruckten Seite [startPage]. */
@Composable
fun PdfRoot(
    book: SourceBook,
    startPage: Int,
    onBack: () -> Unit,
    viewModel: PdfViewModel = viewModel(key = "pdf-$book-$startPage", factory = PdfViewModel.Factory),
) {
    val state by viewModel.page.collectAsStateWithLifecycle()
    var asksForPage by rememberSaveable { mutableStateOf(false) }
    val page = (state as? LoadState.Ready)?.data
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(book.shortTitleRes), onBack = onBack)
        BoxWithConstraints(
            Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            val width = constraints.maxWidth * SHARPNESS
            LaunchedEffect(book, startPage, width) { viewModel.open(book, startPage, width) }
            StateContainer(state, viewModel::load, skeleton = { SkeletonBlock(Modifier.fillMaxSize()) }) {
                Page(it, stringResource(R.string.pdf_page, viewModel.printed(it)))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { viewModel.turn(-1) }, enabled = page != null && page.number > 1) {
                Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.pdf_previous))
            }
            TextButton(onClick = { asksForPage = true }, enabled = page != null, modifier = Modifier.weight(1f)) {
                Text(page?.let { stringResource(R.string.pdf_page_check, viewModel.printed(it)) }.orEmpty())
            }
            IconButton(onClick = { viewModel.turn(1) }, enabled = page != null && page.number < page.count) {
                Icon(painterResource(R.drawable.ic_chevron_right), stringResource(R.string.pdf_next))
            }
        }
    }
    if (asksForPage && page != null) {
        PageDialog(
            shown = viewModel.printed(page),
            onSave = {
                asksForPage = false
                viewModel.correct(printed = it, wanted = startPage)
            },
            onDismiss = { asksForPage = false },
        )
    }
}

/** Zwei Finger vergrössern. Jede neue Seite beginnt wieder oben und in voller Breite. */
@Composable
private fun Page(page: PdfPage, description: String) {
    var zoom by remember(page) { mutableFloatStateOf(1f) }
    var moved by remember(page) { mutableStateOf(Offset.Zero) }
    val transform = rememberTransformableState { zoomChange, pan, _ ->
        zoom = (zoom * zoomChange).coerceIn(1f, MAX_ZOOM)
        moved = if (zoom == 1f) Offset.Zero else moved + pan
    }
    Box(
        Modifier
            .fillMaxSize()
            .clipToBounds()
            .transformable(transform, canPan = { zoom > 1f }),
    ) {
        Box(Modifier.verticalScroll(rememberScrollState(), enabled = zoom == 1f)) {
            Image(
                bitmap = remember(page) { page.image.asImageBitmap() },
                contentDescription = description,
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        val maxX = size.width * (zoom - 1) / 2
                        val maxY = size.height * (zoom - 1) / 2
                        scaleX = zoom
                        scaleY = zoom
                        translationX = moved.x.coerceIn(-maxX, maxX)
                        translationY = moved.y.coerceIn(-maxY, maxY)
                    },
            )
        }
    }
}

/** Je nach Ausgabe stehen vor der Seite 1 unterschiedlich viele Seiten. Eine Angabe genügt für das ganze Buch. */
@Composable
private fun PageDialog(shown: Int, onSave: (Int) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(shown.toString()) }
    val number = text.toIntOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pdf_correct_title)) },
        text = {
            Column {
                Text(stringResource(R.string.pdf_correct_text))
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
