package io.github.jeroenzzx.luxaeris

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.min

/** How the wallpaper is lit: what is left of the [photo] and of the [bronze], how [grey] the photo is and how [warm] all of it. */
data class Tone(val photo: Float = 1f, val grey: Float = 0f, val warm: Float = 0f, val bronze: Float = 1f) {
    /** Part of the way to [other], from 0 to 1. */
    fun toward(other: Tone, part: Float): Tone {
        fun mix(from: Float, to: Float) = from + (to - from) * part
        return Tone(mix(photo, other.photo), mix(grey, other.grey), mix(warm, other.warm), mix(bronze, other.bronze))
    }
}

/** What the wallpaper becomes at night. */
enum class AtNight(val title: Int, val tone: Tone) {
    SAME(R.string.night_same, Tone()),
    DIMMED(R.string.night_dimmed, Tone(photo = 0.40f, bronze = 0.70f)),
    CANDLE(R.string.night_candle, Tone(photo = 0.50f, grey = 0.45f, warm = 1f, bronze = 0.75f)),
    GREY(R.string.night_grey, Tone(photo = 0.42f, grey = 1f, bronze = 0.90f)),
    BRONZE(R.string.night_bronze, Tone(photo = 0f, bronze = 0.90f)),
    FAINT(R.string.night_faint, Tone(photo = 0.07f, bronze = 0.28f)),
    BLACK(R.string.night_black, Tone(photo = 0f, bronze = 0f)),
}

/** The night: what happens then, and whether it comes with the sun or lasts [from] one hour [until] another. */
data class Night(val effect: AtNight = AtNight.SAME, val bySun: Boolean = true, val from: Int = 22, val until: Int = 7) {
    fun tone(millis: Long, zone: TimeZone): Tone = Tone().toward(effect.tone, if (bySun) dusk(millis, zone) else dark(millis, zone))

    /** From 0 at sunset to 1 when the last light has gone, about half an hour later. */
    private fun dusk(millis: Long, zone: TimeZone): Float {
        val (latitude, longitude) = placeOf(zone)
        return (-sunAt(millis, latitude, longitude).height / 6).coerceIn(0.0, 1.0).toFloat()
    }

    /** The same by the clock. It takes ten minutes to come, and ten to go. */
    private fun dark(millis: Long, zone: TimeZone): Float {
        val now = Calendar.getInstance(zone).apply { timeInMillis = millis }.let { it[Calendar.HOUR_OF_DAY] * 60 + it[Calendar.MINUTE] }
        val lasts = Math.floorMod((until - from) * 60, DAY)
        val since = Math.floorMod(now - from * 60, DAY)
        if (since >= lasts) return 0f
        return min(1f, min(since + 1, lasts - since) / 10f)
    }

    companion object {
        private const val DAY = 24 * 60

        fun prefsOf(context: Context): SharedPreferences = context.getSharedPreferences("night", Context.MODE_PRIVATE)

        fun read(prefs: SharedPreferences) = Night(
            // Written down by name, so that another order later on changes nothing.
            AtNight.entries.find { it.name == prefs.getString("effect", null) } ?: AtNight.SAME,
            prefs.getBoolean("sun", true), prefs.getInt("from", 22), prefs.getInt("until", 7),
        )

        fun write(prefs: SharedPreferences, night: Night) = prefs.edit().putString("effect", night.effect.name)
            .putBoolean("sun", night.bySun).putInt("from", night.from).putInt("until", night.until).apply()
    }
}

/** Choosing the night by looking at it: each effect on the [photo] that is on the home screen. */
@Composable
internal fun NightChoice(photo: Photo?) {
    val context = LocalContext.current
    val look = LocalLooks.current.look
    val prefs = remember(context) { Night.prefsOf(context) }
    var night by remember { mutableStateOf(Night.read(prefs)) }
    fun change(next: Night) {
        night = next
        Night.write(prefs, next)
    }
    val examples by produceState<List<ImageBitmap>>(emptyList(), photo, look) {
        value = withContext(Dispatchers.Default) {
            val backdrop = Backdrop.of(context, photo)
            AtNight.entries.map { backdrop.quick(WIDE, HIGH, WIDE / 384f, look, it.tone).asImageBitmap() }
        }
    }
    AtNight.entries.chunked(4).forEach { row ->
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
            row.forEach { effect ->
                val chosen = night.effect == effect
                Column(
                    Modifier.weight(1f).ring().selectable(chosen, role = Role.RadioButton) { change(night.copy(effect = effect)) },
                    Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.fillMaxWidth().aspectRatio(WIDE / HIGH.toFloat()).clip(Fold.Corner).background(Fold.Obsidian)
                            .border(if (chosen) 2.dp else 1.dp, if (chosen) Fold.Bronze else Fold.Rim, Fold.Corner),
                    ) { examples.getOrNull(effect.ordinal)?.let { Image(it, null, Modifier.fillMaxWidth()) } }
                    Text(
                        stringResource(effect.title), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
                        color = if (chosen) Fold.Sand else Fold.Quiet,
                    )
                }
            }
            repeat(4 - row.size) { Box(Modifier.weight(1f)) }
        }
    }
    if (night.effect == AtNight.SAME) return
    Row(Modifier.fillMaxWidth()) {
        Shape(stringResource(R.string.night_sun), night.bySun, Modifier.weight(1f)) { change(night.copy(bySun = true)) }
        Shape(stringResource(R.string.night_clock), !night.bySun, Modifier.weight(1f)) { change(night.copy(bySun = false)) }
    }
    if (night.bySun) {
        Note(R.string.night_sun_about)
    } else {
        // From noon to noon, so that a night fits in one go.
        Rail(stringResource(R.string.night_from), (night.from + 12) % 24, 0..23, "%02d:00".format(night.from)) { change(night.copy(from = (it + 12) % 24)) }
        Rail(stringResource(R.string.night_until), (night.until + 12) % 24, 0..23, "%02d:00".format(night.until)) { change(night.copy(until = (it + 12) % 24)) }
    }
}

private const val WIDE = 270
private const val HIGH = 585
