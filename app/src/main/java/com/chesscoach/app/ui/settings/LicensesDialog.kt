package com.chesscoach.app.ui.settings

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.AltRoute
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Animation
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import com.chesscoach.app.data.CoachSettings
import com.chesscoach.app.ui.play.formatDelayLabel
import com.chesscoach.app.ui.components.ArrowPreferences
import com.chesscoach.app.ui.components.BoardSoundPlayer
import com.chesscoach.app.ui.components.LocalMotionPreferences
import com.chesscoach.app.ui.components.MiniBoardPreview
import com.chesscoach.app.ui.components.MiniPieceSetPreview
import com.chesscoach.app.ui.components.MotionPreferences
import com.chesscoach.app.ui.components.PieceSet
import com.chesscoach.app.ui.components.SoundPreferences
import com.chesscoach.app.ui.studio.StudioBadge
import com.chesscoach.app.ui.studio.StudioButton
import com.chesscoach.app.ui.studio.StudioButtonVariant
import com.chesscoach.app.ui.studio.StudioCard
import com.chesscoach.app.ui.studio.StudioDivider
import com.chesscoach.app.ui.studio.StudioListRow
import com.chesscoach.app.ui.studio.StudioScaffold
import com.chesscoach.app.ui.studio.StudioSegmentedControl
import com.chesscoach.app.ui.studio.StudioTopBar
import com.chesscoach.app.ui.theme.AccentOption
import com.chesscoach.app.ui.theme.BackdropSpec
import com.chesscoach.app.ui.theme.BoardPalette
import com.chesscoach.app.ui.theme.LocalThemeSpec
import com.chesscoach.app.ui.theme.StudioMetrics
import com.chesscoach.app.ui.theme.SurfaceRole
import com.chesscoach.app.ui.theme.SurfaceStyle
import com.chesscoach.app.ui.theme.ThemeRegistry
import com.chesscoach.app.ui.theme.ThemeSpec
import com.chesscoach.app.ui.theme.studioSurface


@Composable
fun LicensesDialog(onDismiss: () -> Unit) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceRaised,
        shape = RoundedCornerShape(spec.shapes.lg),
        title = { Text("Open-Source Licenses", style = MaterialTheme.typography.titleMedium, color = c.textPrimary) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
            ) {
                Text("Stockfish lite-single (GPLv3)", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                Text(
                    "Chess Coach bundles Stockfish lite-single (compiled natively as libstockfish.so from nmrugg/stockfish.js with LITE_NET=yes) licensed under the GNU General Public License v3.0. Distributing an APK containing Stockfish requires making the corresponding source code available under a GPLv3-compatible license.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                )
                Text("Chess Coach 2.0 Core", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                Text(
                    "Built with Kotlin, Jetpack Compose, AndroidX DataStore, and the native C++17 Chess Coach coaching core.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                )
                Text("Chess Pieces & Attribution", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                Text(
                    "Board piece vector artwork uses the open-source cburnett chess piece set.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = c.accent, fontWeight = FontWeight.SemiBold)
            }
        },
    )
}
