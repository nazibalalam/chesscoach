package com.chesscoach.app.ui.play

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.chesscoach.app.data.SavedGameRecord
import com.chesscoach.app.ui.theme.LocalThemeSpec

@Composable
fun ConfirmResignDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceRaised,
        shape = RoundedCornerShape(spec.shapes.lg),
        title = {
            Text("Resign game?", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
        },
        text = {
            Text(
                "This ends the game as a loss and reviews your moves.",
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Resign", color = c.danger)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = c.textSecondary)
            }
        },
    )
}

@Composable
fun ConfirmDeleteGameDialog(
    target: SavedGameRecord,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceRaised,
        shape = RoundedCornerShape(spec.shapes.lg),
        title = {
            Text("Delete game?", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
        },
        text = {
            Text(
                "Remove \"${target.title}\" from saved games?",
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Delete", color = c.danger)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = c.textSecondary)
            }
        },
    )
}
