package com.chesscoach.app.ui.app

import android.content.ClipboardManager
import androidx.activity.ComponentActivity
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import com.chesscoach.app.nativebridge.ImportValidationDto
import com.chesscoach.app.ui.components.StackedChoiceRow
import com.chesscoach.app.ui.components.looksLikeFen
import com.chesscoach.app.ui.studio.StudioDivider
import com.chesscoach.app.ui.theme.LocalThemeSpec
import com.chesscoach.app.ui.theme.StudioMetrics
import kotlinx.coroutines.delay

/** Choice dialog shown after selecting/pasting/opening a PGN or FEN. */
@Composable
internal fun ChooseSideImportDialog(
    rawText: String,
    onDismiss: () -> Unit,
    onLoadFen: (String) -> Unit,
    onLoadPgn: (String, Int) -> Unit,
    onLoadAndContinue: (String, Boolean, Boolean) -> Unit,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val isFen = looksLikeFen(rawText)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceRaised,
        shape = RoundedCornerShape(spec.shapes.lg),
        title = {
            Text(
                if (isFen) "Open FEN position" else "How should we open this game?",
                style = MaterialTheme.typography.titleMedium,
                color = c.textPrimary,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
            ) {
                Text(
                    if (isFen) "Analyse the position or continue playing from it."
                    else "Review and analyse, or continue playing from the end position.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                )
                Text(
                    if (isFen) "Analyse" else "Review & analyse",
                    style = MaterialTheme.typography.labelMedium,
                    color = c.textMuted,
                )
                if (isFen) {
                    StackedChoiceRow("Analyse position", "Open in free analysis board", highlighted = true) {
                        onLoadFen(rawText)
                    }
                } else {
                    StackedChoiceRow("I played White", "Track mistakes as White", highlighted = true) {
                        onLoadPgn(rawText, 0)
                    }
                    StackedChoiceRow("I played Black", "Track mistakes as Black") {
                        onLoadPgn(rawText, 1)
                    }
                    StackedChoiceRow("Neither (just analyse)", "Neutral review without affecting stats") {
                        onLoadPgn(rawText, -1)
                    }
                }
                StudioDivider()
                Text(
                    if (isFen) "Continue playing as" else "Continue playing from end",
                    style = MaterialTheme.typography.labelMedium,
                    color = c.textMuted,
                )
                StackedChoiceRow("PvP (both human)", "Play both sides on this device") {
                    onLoadAndContinue(rawText, false, false)
                }
                StackedChoiceRow("PvC (White vs CPU)", "You play White against Stockfish") {
                    onLoadAndContinue(rawText, false, true)
                }
                StackedChoiceRow("CvP (Black vs CPU)", "You play Black against Stockfish") {
                    onLoadAndContinue(rawText, true, false)
                }
                StackedChoiceRow("CvC (CPU vs CPU)", "Watch Stockfish play both sides") {
                    onLoadAndContinue(rawText, true, true)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = c.textSecondary)
            }
        },
    )
}

/** Paste PGN or FEN dialog with live native validation. */
@Composable
internal fun PastePgnDialog(
    activity: ComponentActivity,
    draft: String,
    onDraftChange: (String) -> Unit,
    validate: suspend (String) -> ImportValidationDto,
    onShowToast: (String) -> Unit,
    onDismiss: () -> Unit,
    onImportFen: (String) -> Unit,
    onImportPgn: (String) -> Unit,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val clipboard = remember { activity.getSystemService(ClipboardManager::class.java) }
    var validation by remember { mutableStateOf(ImportValidationDto()) }

    LaunchedEffect(draft) {
        if (draft.isBlank()) {
            validation = ImportValidationDto()
        } else {
            delay(160)
            validation = validate(draft)
        }
    }

    val canImport = validation.valid
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceRaised,
        shape = RoundedCornerShape(spec.shapes.lg),
        title = {
            Text(
                "Paste PGN or FEN",
                style = MaterialTheme.typography.titleMedium,
                color = c.textPrimary,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
            ) {
                Text(
                    "Supports PGN from Chess.com, Lichess, variations, comments, or a raw FEN.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                )
                OutlinedTextField(
                    value = draft,
                    onValueChange = onDraftChange,
                    placeholder = { Text("1. e4 e5 2. Nf3 Nc6 … or paste FEN", color = c.textMuted) },
                    minLines = 5,
                    maxLines = 10,
                    isError = draft.isNotBlank() && !validation.valid && validation.error.isNotBlank(),
                    shape = RoundedCornerShape(spec.shapes.md),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = if (validation.valid) c.accent else c.border,
                        unfocusedBorderColor = if (validation.valid) c.accent.copy(alpha = 0.65f) else c.border,
                        errorBorderColor = c.danger,
                        focusedTextColor = c.textPrimary,
                        unfocusedTextColor = c.textPrimary,
                        focusedContainerColor = c.inset,
                        unfocusedContainerColor = c.inset,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("paste_pgn_input"),
                )
                if (draft.isNotBlank() && (validation.summary.isNotBlank() || validation.error.isNotBlank())) {
                    Text(
                        text = if (validation.valid) "✓ ${validation.summary}" else validation.error,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = if (validation.valid) c.accent else c.danger,
                        modifier = Modifier.testTag("paste_pgn_validation"),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm)) {
                    TextButton(onClick = {
                        val clipText = clipboard?.primaryClip
                            ?.takeIf { it.itemCount > 0 }
                            ?.getItemAt(0)
                            ?.coerceToText(activity)
                            ?.toString()
                            ?.trim()
                        if (!clipText.isNullOrEmpty()) onDraftChange(clipText)
                        else onShowToast("Clipboard is empty")
                    }) {
                        Text("Paste clipboard", color = c.accent, fontWeight = FontWeight.Medium)
                    }
                    if (draft.isNotEmpty()) {
                        TextButton(onClick = { onDraftChange("") }) {
                            Text("Clear", color = c.textSecondary)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = canImport,
                onClick = {
                    val text = draft.trim()
                    if (validation.kind == "fen") onImportFen(text)
                    else onImportPgn(text)
                },
                modifier = Modifier.testTag("paste_pgn_import_button"),
            ) {
                Text(
                    if (validation.kind == "fen") "Load position" else "Import",
                    color = if (canImport) c.accent else c.textMuted,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = c.textSecondary)
            }
        },
    )
}

/** Set FEN dialog with live validation and mode chips. */
@Composable
internal fun SetFenDialog(
    fenInput: String,
    onFenChange: (String) -> Unit,
    validate: suspend (String) -> ImportValidationDto,
    onDismiss: () -> Unit,
    onLoad: (fen: String, mode: String) -> Unit,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    var fenMode by remember { mutableStateOf("analyse") }
    var fenValidation by remember { mutableStateOf(ImportValidationDto()) }

    LaunchedEffect(fenInput) {
        if (fenInput.isBlank()) {
            fenValidation = ImportValidationDto()
        } else {
            delay(160)
            fenValidation = validate(fenInput)
        }
    }

    val canLoadFen = fenValidation.valid && fenValidation.kind == "fen"
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceRaised,
        shape = RoundedCornerShape(spec.shapes.lg),
        title = {
            Text(
                "Set position (FEN)",
                style = MaterialTheme.typography.titleMedium,
                color = c.textPrimary,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
            ) {
                OutlinedTextField(
                    value = fenInput,
                    onValueChange = onFenChange,
                    placeholder = { Text("Paste FEN string", color = c.textMuted) },
                    singleLine = true,
                    isError = fenInput.isNotBlank() && !canLoadFen && fenValidation.error.isNotBlank(),
                    shape = RoundedCornerShape(spec.shapes.md),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = if (canLoadFen) c.accent else c.border,
                        unfocusedBorderColor = if (canLoadFen) c.accent.copy(alpha = 0.65f) else c.border,
                        errorBorderColor = c.danger,
                        focusedTextColor = c.textPrimary,
                        unfocusedTextColor = c.textPrimary,
                        focusedContainerColor = c.inset,
                        unfocusedContainerColor = c.inset,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("set_fen_input"),
                )
                if (fenInput.isNotBlank() && (canLoadFen || fenValidation.error.isNotBlank() || fenValidation.kind == "pgn")) {
                    val msg = when {
                        canLoadFen -> "✓ ${fenValidation.summary}"
                        fenValidation.kind == "pgn" -> "This looks like a PGN. Use Paste PGN instead."
                        else -> fenValidation.error
                    }
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = if (canLoadFen) c.accent else c.danger,
                        modifier = Modifier.testTag("set_fen_validation"),
                    )
                }
                Text(
                    "Open as",
                    style = MaterialTheme.typography.labelMedium,
                    color = c.textMuted,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                ) {
                    listOf(
                        "analyse" to "Analyse",
                        "pvp" to "PvP",
                        "pvc" to "PvC",
                        "cvp" to "CvP",
                        "cvc" to "CvC",
                    ).forEach { (id, label) ->
                        val selected = fenMode == id
                        FilterChip(
                            selected = selected,
                            onClick = { fenMode = id },
                            label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = c.inset,
                                labelColor = c.textSecondary,
                                selectedContainerColor = c.accentSoft,
                                selectedLabelColor = c.accent,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = c.border,
                                selectedBorderColor = c.accent,
                            ),
                            modifier = Modifier.testTag("fen_mode_chip_$id"),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = canLoadFen,
                onClick = {
                    val f = fenInput.trim().replace("\n", " ")
                    onDismiss()
                    if (f.isNotEmpty()) onLoad(f, fenMode)
                },
                modifier = Modifier.testTag("fen_load_button"),
            ) {
                Text(
                    if (fenMode == "analyse") "Load" else "Continue",
                    color = if (canLoadFen) c.accent else c.textMuted,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = c.textSecondary)
            }
        },
    )
}
