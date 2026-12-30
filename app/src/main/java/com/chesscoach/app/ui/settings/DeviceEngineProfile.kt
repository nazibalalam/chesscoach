package com.chesscoach.app.ui.settings

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import kotlin.math.roundToInt

/**
 * Hardware-derived Stockfish lite-single performance recommendations for the current device.
 * Balances engine strength with UI responsiveness, memory headroom (two concurrent engine
 * processes may run during play + review), and thermal throttling on mobile CPUs.
 */
internal data class DeviceEngineProfile(
    val cpuCores: Int,
    val totalRamMb: Long,
    val isLowRam: Boolean,
    val is64Bit: Boolean,
    val recommendedOppMs: Int,
    val recommendedMultiPv: Int,
    val recommendedSearchTimeMs: Int,
    val recommendedDepth: Int,
    val recommendedThreads: Int,
    val recommendedHashMb: Int,
) {
    val summaryLabel: String
        get() {
            val ramLabel = if (totalRamMb >= 1024L) {
                val gb = (totalRamMb / 1024.0 * 10.0).roundToInt() / 10.0
                if (gb % 1.0 == 0.0) "${gb.toInt()} GB" else "$gb GB"
            } else {
                "$totalRamMb MB"
            }
            return "$cpuCores cores · $ramLabel RAM"
        }

    companion object {
        fun detect(context: Context): DeviceEngineProfile {
            val cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val memInfo = ActivityManager.MemoryInfo()
            val totalRamMb = if (am != null) {
                am.getMemoryInfo(memInfo)
                (memInfo.totalMem / (1024L * 1024L)).coerceAtLeast(512L)
            } else {
                4096L
            }
            val isLowRam = am?.isLowRamDevice ?: (totalRamMb < 2500L)
            val is64Bit = Build.SUPPORTED_64_BIT_ABIS.isNotEmpty()

            val lowTier = isLowRam || !is64Bit || totalRamMb < 3500L || cpuCores <= 3
            val midTier = !lowTier && (cpuCores <= 6 || totalRamMb < 7500L)

            val recommendedThreads = when {
                lowTier -> 1
                cpuCores <= 5 || totalRamMb < 5500L -> 2
                cpuCores <= 7 || totalRamMb < 9500L -> 3
                else -> 4
            }

            val recommendedHashMb = when {
                isLowRam || totalRamMb < 3500L -> 16
                totalRamMb < 5500L -> 32
                totalRamMb < 7500L -> 64
                totalRamMb < 11500L -> 128
                else -> 256
            }

            val recommendedMultiPv = when {
                isLowRam || totalRamMb < 3500L || cpuCores <= 2 -> 1
                cpuCores <= 4 || totalRamMb < 4500L -> 2
                else -> 3
            }

            val recommendedSearchTimeMs = when {
                lowTier -> 250
                cpuCores <= 5 || totalRamMb < 5500L -> 500
                else -> 1000
            }

            val recommendedDepth = when {
                lowTier -> 10
                midTier -> 12
                else -> 16
            }

            val recommendedOppMs = when {
                lowTier -> 150
                midTier -> 450
                else -> 1000
            }

            return DeviceEngineProfile(
                cpuCores = cpuCores,
                totalRamMb = totalRamMb,
                isLowRam = isLowRam,
                is64Bit = is64Bit,
                recommendedOppMs = recommendedOppMs,
                recommendedMultiPv = recommendedMultiPv,
                recommendedSearchTimeMs = recommendedSearchTimeMs,
                recommendedDepth = recommendedDepth,
                recommendedThreads = recommendedThreads,
                recommendedHashMb = recommendedHashMb,
            )
        }
    }
}
