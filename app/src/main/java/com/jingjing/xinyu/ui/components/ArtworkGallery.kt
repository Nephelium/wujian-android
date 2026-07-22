package com.jingjing.xinyu.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.jingjing.xinyu.R
import com.jingjing.xinyu.domain.time.logicalDate
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime

enum class ArtworkPeriod(val label: String) {
    DAWN("清晨"),
    DAY("白天"),
    DUSK("黄昏"),
    NIGHT("深夜"),
}

private val artworkGallery: Map<ArtworkPeriod, IntArray> = mapOf(
    ArtworkPeriod.DAWN to intArrayOf(
        R.drawable.wujian_dream_01_window,
        R.drawable.wujian_dream_06_clouds,
        R.drawable.wujian_time_07_dawn_bedroom,
        R.drawable.wujian_time_08_dawn_garden,
        R.drawable.wujian_time_09_dawn_kitchen,
    ),
    ArtworkPeriod.DAY to intArrayOf(
        R.drawable.wujian_dream_02_meadow,
        R.drawable.wujian_dream_03_pond,
        R.drawable.wujian_time_10_day_library,
        R.drawable.wujian_time_11_day_seaside,
        R.drawable.wujian_time_12_day_conservatory,
        R.drawable.wujian_home_mist,
    ),
    ArtworkPeriod.DUSK to intArrayOf(
        R.drawable.wujian_dream_04_reading,
        R.drawable.wujian_time_13_dusk_tram_stop,
        R.drawable.wujian_time_14_dusk_riverside,
        R.drawable.wujian_time_15_dusk_tea,
    ),
    ArtworkPeriod.NIGHT to intArrayOf(
        R.drawable.wujian_dream_05_journal,
        R.drawable.wujian_time_16_night_desk,
        R.drawable.wujian_time_17_night_balcony,
        R.drawable.wujian_time_18_night_rain,
        R.drawable.wujian_rain_desk,
    ),
)

@Stable
data class TimeAwareArtwork(
    @DrawableRes val drawableRes: Int,
    val period: ArtworkPeriod,
    val showNext: () -> Unit,
)

@Composable
fun rememberTimeAwareArtwork(slot: String): TimeAwareArtwork {
    var now by remember(slot) { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(slot) {
        while (true) {
            val current = LocalDateTime.now()
            now = current
            val waitMillis = Duration.between(current, nextBoundary(current)).toMillis().coerceAtLeast(1_000)
            delay(waitMillis)
        }
    }
    var shuffle by rememberSaveable(slot) { mutableIntStateOf(0) }
    val period = periodFor(now.toLocalTime())
    val gallery = requireNotNull(artworkGallery[period])
    val seed = "$slot|${logicalDate(now)}|${period.name}".hashCode() and Int.MAX_VALUE
    val index = (seed + shuffle) % gallery.size
    return TimeAwareArtwork(
        drawableRes = gallery[index],
        period = period,
        showNext = { shuffle = (shuffle + 1) % gallery.size },
    )
}

/** Selects once for this saved page state, so recomposition never causes image flicker. */
@Composable
@DrawableRes
fun rememberRandomArtwork(slot: String): Int {
    return rememberTimeAwareArtwork(slot).drawableRes
}

fun periodFor(time: LocalTime): ArtworkPeriod = when (time.hour) {
    in 5..9 -> ArtworkPeriod.DAWN
    in 10..16 -> ArtworkPeriod.DAY
    in 17..20 -> ArtworkPeriod.DUSK
    else -> ArtworkPeriod.NIGHT
}

private fun nextBoundary(now: LocalDateTime): LocalDateTime {
    val date = now.toLocalDate()
    val todayFive = date.atTime(5, 0)
    val todayTen = date.atTime(10, 0)
    val todaySeventeen = date.atTime(17, 0)
    val todayTwentyOne = date.atTime(21, 0)
    return when {
        now.isBefore(todayFive) -> todayFive
        now.isBefore(todayTen) -> todayTen
        now.isBefore(todaySeventeen) -> todaySeventeen
        now.isBefore(todayTwentyOne) -> todayTwentyOne
        else -> date.plusDays(1).atTime(5, 0)
    }
}
