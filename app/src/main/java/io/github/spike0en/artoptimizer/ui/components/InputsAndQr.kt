package io.github.spike0en.artoptimizer.ui.components

import android.graphics.Color as AndroidColor
import androidx.core.graphics.createBitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import io.github.spike0en.artoptimizer.ui.theme.LocalEmphasizedTypography
import io.github.spike0en.artoptimizer.ui.theme.LocalIsTv
import io.github.spike0en.artoptimizer.ui.theme.M3ExpressiveTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
private fun SmallVectorGlyph(isSearch: Boolean, tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(16.dp)) {
        val stroke = 1.8.dp.toPx()
        if (isSearch) {
            val r = size.minDimension * 0.3f
            val center = Offset(size.width * 0.42f, size.height * 0.42f)
            drawCircle(color = tint, radius = r, center = center, style = Stroke(stroke))
            val d = r * 0.7071f
            drawLine(
                color = tint,
                start = Offset(center.x + d, center.y + d),
                end = Offset(size.width * 0.88f, size.height * 0.88f),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        } else {
            val midX = size.width / 2f
            val midY = size.height / 2f
            val len = size.minDimension * 0.34f
            drawLine(tint, Offset(midX - len, midY), Offset(midX + len, midY), stroke, StrokeCap.Round)
            drawLine(tint, Offset(midX, midY - len), Offset(midX, midY + len), stroke, StrokeCap.Round)
        }
    }
}

// Buffers phone input until submit so typing does not trigger per-keystroke validation.
@Composable
fun PackageEntryInput(
    onSubmit: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isTv = LocalIsTv.current
    var draft by rememberSaveable { mutableStateOf("") }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    fun submitAndClear(text: String) {
        if (text.isNotBlank()) {
            onSubmit(text)
            draft = ""
        }
    }

    if (!isTv) {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                label = { Text("Add package ID(s)") },
                placeholder = { Text("com.example.app, app.other") },
                shape = M3ExpressiveTokens.CornerMedium,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    submitAndClear(draft)
                    focusManager.clearFocus()
                    keyboard?.hide()
                }),
            )
            ExpressiveButton(
                onClick = {
                    submitAndClear(draft)
                    focusManager.clearFocus()
                    keyboard?.hide()
                },
                enabled = draft.isNotBlank(),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
            ) {
                Text("Add")
            }
        }
        return
    }

    TvModalTextTrigger(
        displayText = "Add package ID",
        dialogTitle = "Add package ID(s)",
        dialogPlaceholder = "com.example.app, com.other.app",
        confirmLabel = "Add",
        initialValue = "",
        isSearch = false,
        minLines = 1,
        onConfirm = { submitAndClear(it) },
        modifier = modifier,
    )
}

// Uses a modal dialog on TV so D-pad traversal does not open the on-screen keyboard.
@Composable
fun SearchInput(
    value: String,
    onValueChange: (String) -> Unit,
    count: Int,
    modifier: Modifier = Modifier,
) {
    val isTv = LocalIsTv.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    if (!isTv) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier,
            singleLine = true,
            label = { Text("Search ($count)") },
            shape = M3ExpressiveTokens.CornerMedium,
            trailingIcon = if (value.isNotBlank()) {
                {
                    TextButton(onClick = {
                        onValueChange("")
                        focusManager.clearFocus()
                        keyboard?.hide()
                    }) {
                        Text("Clear")
                    }
                }
            } else null,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = {
                focusManager.clearFocus()
                keyboard?.hide()
            }),
        )
        return
    }

    TvModalTextTrigger(
        displayText = if (value.isBlank()) "Search ($count)" else "Search: $value",
        dialogTitle = "Search packages",
        dialogPlaceholder = "Enter app name or package ID",
        confirmLabel = "Apply",
        initialValue = value,
        isSearch = true,
        minLines = 1,
        onConfirm = onValueChange,
        modifier = modifier,
    )
}

@Composable
fun ConsoleCommandInput(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isTv = LocalIsTv.current
    if (!isTv) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier.fillMaxWidth(),
            label = { Text("Command after adb shell") },
            placeholder = { Text("pm list packages -3") },
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
            shape = M3ExpressiveTokens.CornerMedium,
            minLines = 3,
        )
        return
    }

    TvModalTextTrigger(
        displayText = if (value.isBlank()) "Select to enter shell command" else value,
        dialogTitle = "Command after adb shell",
        dialogPlaceholder = "pm list packages -3",
        confirmLabel = "Done",
        initialValue = value,
        isSearch = false,
        minLines = 3,
        monospace = true,
        onConfirm = onValueChange,
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
private fun TvModalTextTrigger(
    displayText: String,
    dialogTitle: String,
    dialogPlaceholder: String,
    confirmLabel: String,
    initialValue: String,
    isSearch: Boolean,
    minLines: Int,
    onConfirm: (String) -> Unit,
    modifier: Modifier = Modifier,
    monospace: Boolean = false,
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    var opened by rememberSaveable { mutableStateOf(false) }
    var draft by rememberSaveable { mutableStateOf(initialValue) }
    val triggerFocus = remember { FocusRequester() }
    val fieldFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(editing) {
        if (editing) {
            runCatching { fieldFocus.requestFocus() }
        } else if (opened) {
            runCatching { triggerFocus.requestFocus() }
        }
    }

    ExpressiveOutlinedButton(
        onClick = {
            draft = initialValue
            opened = true
            editing = true
        },
        modifier = modifier.focusRequester(triggerFocus),
        shape = if (minLines > 1) M3ExpressiveTokens.CornerLarge else M3ExpressiveTokens.CornerFull,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    ) {
        if (minLines == 1) {
            SmallVectorGlyph(isSearch = isSearch, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = displayText,
            maxLines = if (minLines > 1) 2 else 1,
            overflow = TextOverflow.Ellipsis,
            style = if (monospace) {
                MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
            } else {
                MaterialTheme.typography.labelLarge
            },
            color = if (initialValue.isBlank() && minLines > 1) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        )
    }

    if (editing) {
        fun finish(save: Boolean) {
            if (save) onConfirm(draft)
            keyboard?.hide()
            editing = false
        }

        AlertDialog(
            onDismissRequest = { finish(false) },
            title = {
                Text(
                    text = dialogTitle,
                    style = LocalEmphasizedTypography.current.titleLargeEmphasized,
                )
            },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(fieldFocus),
                    placeholder = { Text(dialogPlaceholder) },
                    textStyle = if (monospace) {
                        MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
                    } else {
                        MaterialTheme.typography.bodyMedium
                    },
                    shape = M3ExpressiveTokens.CornerMedium,
                    minLines = minLines,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { finish(true) }),
                )
            },
            confirmButton = {
                ExpressiveButton(onClick = { finish(true) }) { Text(confirmLabel) }
            },
            dismissButton = {
                ExpressiveOutlinedButton(onClick = { finish(false) }) { Text("Cancel") }
            },
            shape = M3ExpressiveTokens.CornerExtraLarge,
        )
    }
}

@Composable
fun PairingQr(
    url: String,
    modifier: Modifier = Modifier,
) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = url) {
        value = withContext(Dispatchers.Default) {
            val size = 320
            val matrix = QRCodeWriter().encode(
                url,
                BarcodeFormat.QR_CODE,
                size,
                size,
                mapOf(EncodeHintType.MARGIN to 2),
            )
            val pixels = IntArray(matrix.width * matrix.height) { index ->
                if (matrix[index % matrix.width, index / matrix.width]) AndroidColor.BLACK else AndroidColor.WHITE
            }
            createBitmap(matrix.width, matrix.height).apply {
                setPixels(pixels, 0, matrix.width, 0, 0, matrix.width, matrix.height)
            }.asImageBitmap()
        }
    }

    val outer = 24.dp
    val pad = 12.dp
    Surface(
        shape = M3ExpressiveTokens.nestedCorner(outer, 0.dp),
        color = Color.White,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.size(220.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad),
            contentAlignment = Alignment.Center,
        ) {
            val img = bitmap
            if (img != null) {
                Image(
                    bitmap = img,
                    contentDescription = "QR code for pairing page",
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(M3ExpressiveTokens.nestedCorner(outer, pad)),
                )
            } else {
                ExpressiveLoadingIndicator(size = 40.dp)
            }
        }
    }
}
