package io.github.jeroenzzx.luxaeris

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What is remembered: the choice itself, and with which choice and for which apps the pack was made. */
private class TintStore(private val prefs: SharedPreferences) {
    fun read() = Tint(
        // Written down by name, so that another order later on changes nothing.
        Way.entries.find { it.name == prefs.getString("way", null) } ?: Way.CORNERS,
        prefs.getInt("corners", 8).and(15).takeIf { it != 0 } ?: 8, prefs.getFloat("strength", 0.5f), prefs.getBoolean("all", true),
    )

    fun write(tint: Tint) = prefs.edit().putString("way", tint.way.name).putInt("corners", tint.corners)
        .putFloat("strength", tint.strength).putBoolean("all", tint.all).apply()

    val made get() = prefs.getString("made", null)
    val madeFor: Set<String> get() = prefs.getStringSet("apps", null).orEmpty()

    fun made(tint: Tint, apps: Set<String>) = prefs.edit().putString("made", "$tint").putStringSet("apps", apps).apply()
}

/** Apps that most people know, to show the choice on. Others fill up what is missing. */
private val KNOWN = listOf(
    "whatsapp", "youtube", "gmail", "instagram", "google_maps", "spotify", "google_photos", "netflix", "google_chrome", "ing", "telegram", "facebook",
)
private const val EXAMPLES = 8

/** Choosing how the colours of the apps come through in their icons, and making an icon pack of that. */
@Composable
internal fun ColourChoice(apps: List<Installed>) {
    val context = LocalContext.current
    val store = remember(context) { TintStore(context.getSharedPreferences("colours", Context.MODE_PRIVATE)) }
    var tint by remember { mutableStateOf(store.read()) }
    fun change(next: Tint) {
        tint = next
        store.write(next)
        PackMaker.settled()
    }

    val some by produceState<List<Pair<List<Stroke>, AppColours>>>(emptyList(), apps) {
        value = withContext(Dispatchers.Default) {
            val few = apps.sortedBy { app -> KNOWN.indexOf(app.glyph).let { if (it < 0) KNOWN.size else it } }.distinctBy { it.glyph }.take(EXAMPLES)
            val lines = context.glyphs(few.mapNotNull { it.glyph }.toSet())
            few.mapNotNull { app -> lines[app.glyph]?.let { it to context.coloursOf(app.component) } }
        }
    }
    val examples by produceState<List<ImageBitmap>>(emptyList(), some, tint) {
        value = withContext(Dispatchers.Default) { some.map { (glyph, colours) -> icon(glyph, tint, colours).asImageBitmap() } }
    }
    examples.chunked(4).forEach { row ->
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
            row.forEach { Image(it, null, Modifier.weight(1f).aspectRatio(1f)) }
            repeat(4 - row.size) { Row(Modifier.weight(1f)) {} }
        }
    }

    Way.entries.chunked(3).forEach { row ->
        Row(Modifier.fillMaxWidth()) {
            row.forEach { way ->
                // Only the light in the corners itself can come from more than one.
                Shape(stringResource(way.title), tint.way == way, Modifier.weight(1f)) {
                    change(if (way == Way.CORNERS) tint.copy(way = way) else tint.copy(way = way, corners = 1 shl tint.main))
                }
            }
        }
    }
    if (tint.way in listOf(Way.CORNERS, Way.EDGE, Way.BRONZE)) {
        Note(if (tint.way == Way.CORNERS) R.string.corners_about else R.string.corner_about)
        CORNERS.withIndex().chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { (which, title) ->
                    Shape(stringResource(title), tint.corners and (1 shl which) != 0, Modifier.weight(1f)) {
                        change(if (tint.way == Way.CORNERS) tint.turned(which) else tint.copy(corners = 1 shl which))
                    }
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth()) {
        Shape(stringResource(R.string.colours_all), tint.all, Modifier.weight(1f)) { change(tint.copy(all = true)) }
        Shape(stringResource(R.string.colours_main), !tint.all, Modifier.weight(1f)) { change(tint.copy(all = false)) }
    }
    Percent(R.string.colours_strength, tint.strength, 2..20) { change(tint.copy(strength = it)) }

    Hairline()
    val state = PackMaker.state
    PrimaryButton(stringResource(R.string.pack_make), {
        if (!context.packageManager.canRequestPackageInstalls()) {
            context.open(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")))
        } else {
            val with = tint
            PackMaker.make(context.applicationContext, with, apps) { store.made(with, apps.map { it.component }.toSet()) }
        }
    }, Modifier.fillMaxWidth(), enabled = !PackMaker.busy && apps.isNotEmpty())

    val there = remember(state) { runCatching { context.packageManager.getPackageInfo(PACK, 0) }.isSuccess }
    val news = remember(state, apps) { apps.count { it.component !in store.madeFor } }
    val said = when (state) {
        is Making.Drawing -> stringResource(R.string.pack_drawing, state.done, state.all)
        Making.Asking -> stringResource(R.string.pack_asking)
        Making.Done -> stringResource(R.string.pack_done)
        is Making.Failed -> stringResource(if (state.old) R.string.pack_old else R.string.pack_failed)
        Making.Idle -> when {
            !there -> stringResource(R.string.pack_about)
            store.made != "$tint" -> stringResource(R.string.pack_changed)
            news > 0 -> stringResource(R.string.pack_news, news)
            else -> stringResource(R.string.pack_there)
        }
    }
    Text(said, Modifier.announced(), color = Fold.Quiet)
    if (there && !PackMaker.busy) {
        SecondaryButton(stringResource(R.string.step_icons_open), context::openThemePark, Modifier.fillMaxWidth())
        QuietButton(stringResource(R.string.pack_remove), {
            context.open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$PACK")))
        })
    }
    LaunchedEffect(Unit) { PackMaker.settled() }
}

private val CORNERS = listOf(R.string.corner_top_left, R.string.corner_top_right, R.string.corner_bottom_left, R.string.corner_bottom_right)
