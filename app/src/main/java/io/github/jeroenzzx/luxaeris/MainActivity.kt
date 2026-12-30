package io.github.jeroenzzx.luxaeris

import android.app.WallpaperManager
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(0), SystemBarStyle.dark(0))
        super.onCreate(savedInstanceState)
        setContent { FoldTheme { Pages() } }
    }
}

private val TABS = listOf(
    Tab(R.string.tab_steps, Icons.List), Tab(R.string.tab_icons, Icons.Grid), Tab(R.string.look_title, Icons.Sliders),
)

@Composable
private fun Pages() {
    var chosen by rememberSaveable { mutableIntStateOf(0) }
    Shell(TABS, chosen, { chosen = it }) {
        when (chosen) {
            0 -> Steps()
            1 -> IconPage()
            else -> Page(stringResource(R.string.look_title)) { LookSettings() }
        }
    }
}

// The steps ----------------------------------------------------------------------------------------------------------

/** The two screens of a Galaxy Z Fold 7: width, height and pixels in a dp. */
private val COVER = Triple(1080, 2520, 2.8125f)
private val INSIDE = Triple(1968, 2184, 2.625f)

private const val THEME_PARK = "com.samsung.android.themedesigner"

@Composable
private fun Steps() = Page(stringResource(R.string.app_name)) {
    val context = LocalContext.current
    val looks = LocalLooks.current
    val scope = rememberCoroutineScope()
    var saved by remember { mutableStateOf<Int?>(null) }

    Panel(stringResource(R.string.step_icons)) {
        Note(R.string.step_icons_about)
        PrimaryButton(stringResource(R.string.step_icons_open), {
            context.open(
                context.packageManager.getLaunchIntentForPackage(THEME_PARK),
                Intent(Intent.ACTION_VIEW, Uri.parse("samsungapps://ProductDetail/$THEME_PARK")),
            )
        }, Modifier.fillMaxWidth())
    }
    Panel(stringResource(R.string.step_palette)) { Note(R.string.step_palette_about) }
    Panel(stringResource(R.string.step_panel)) {
        Note(R.string.step_panel_about)
        Swatch(R.string.colour_ground, Color(0xFF131316))
        Swatch(R.string.colour_off, Fold.Glass)
        Swatch(R.string.colour_on, Color(0xFF7E5642))
        Swatch(R.string.colour_slider, Fold.Bronze)
        Swatch(R.string.colour_symbols, Fold.Sand)
    }
    Panel(stringResource(R.string.step_keyboard)) {
        Note(R.string.step_keyboard_about)
        Swatch(R.string.colour_ground, Fold.Obsidian)
        Swatch(R.string.colour_keys, Fold.Glass)
        Swatch(R.string.colour_enter, Fold.Espresso)
        Swatch(R.string.colour_letters, Fold.Sand)
    }
    Panel(stringResource(R.string.step_wallpaper)) {
        Note(R.string.step_wallpaper_about)
        SecondaryButton(stringResource(R.string.step_wallpaper_set), {
            context.open(
                Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
                    .putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, ComponentName(context, LightWallpaper::class.java)),
                Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER),
            )
        }, Modifier.fillMaxWidth())
        Hairline()
        Note(R.string.step_still_about)
        SecondaryButton(stringResource(R.string.step_still_save), {
            scope.launch {
                saved = withContext(Dispatchers.Default) {
                    if (context.saveStills(looks.look)) R.string.step_still_done else R.string.step_still_failed
                }
            }
        }, Modifier.fillMaxWidth())
        saved?.let { Text(stringResource(it), Modifier.announced(), style = MaterialTheme.typography.bodySmall, color = Fold.Quiet) }
    }
}

@Composable
private fun Note(text: Int) = Text(stringResource(text), style = MaterialTheme.typography.bodyMedium, color = Fold.Quiet)

/** A colour with its code. A tap copies the code, to paste it in the app of Samsung. */
@Composable
private fun Swatch(title: Int, colour: Color) {
    val context = LocalContext.current
    val code = "#%06X".format(colour.toArgb() and 0xFFFFFF)
    val name = stringResource(title)
    Row(
        Modifier.fillMaxWidth().ring().clickable(onClickLabel = stringResource(R.string.colour_copy), role = Role.Button) {
            // Android itself shows that something was copied. Without the hash, since that is how a field for a code wants it.
            context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(name, code.drop(1)))
        }.heightIn(min = 48.dp),
        Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
    ) {
        Box(Modifier.size(28.dp).background(colour, Fold.Corner).border(1.dp, Fold.Rim, Fold.Corner))
        Text(name, Modifier.weight(1f))
        Text(code, color = Fold.Quiet)
    }
}

/** Opens the first of [ways] that this phone knows. */
private fun Context.open(vararg ways: Intent?) {
    for (way in ways) {
        try {
            startActivity(way ?: continue)
            return
        } catch (_: ActivityNotFoundException) {
            // The next one, then.
        }
    }
}

private fun Context.saveStills(look: Look): Boolean = listOf("cover" to COVER, "open" to INSIDE).all { (name, screen) ->
    val (width, height, density) = screen
    val about = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "Luxaeris-$name.png")
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Luxaeris")
        put(MediaStore.Images.Media.IS_PENDING, 1)
    }
    val place = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, about) ?: return@all false
    val written = runCatching {
        contentResolver.openOutputStream(place)!!.use { Backdrop().still(width, height, density, look).compress(Bitmap.CompressFormat.PNG, 100, it) }
    }.getOrDefault(false)
    if (written) {
        contentResolver.update(place, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
    } else {
        contentResolver.delete(place, null, null)
    }
    written
}

// The icons ----------------------------------------------------------------------------------------------------------

/** An app on this phone. [icon] is its picture in this pack, or 0. */
class Installed(val name: String, val component: String, val icon: Int)

@Composable
private fun IconPage() = Page(stringResource(R.string.tab_icons), widest = 760.dp) {
    val context = LocalContext.current
    val apps by produceState<List<Installed>?>(null) { value = withContext(Dispatchers.Default) { context.installed() } }
    val all = apps
    if (all == null) {
        Panel { Text(stringResource(R.string.icons_looking)) }
        return@Page
    }
    val (drawn, missing) = all.partition { it.icon != 0 }
    Panel(stringResource(R.string.icons_count, drawn.size, all.size)) {
        FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp), Arrangement.spacedBy(14.dp)) {
            drawn.forEach {
                Column(Modifier.width(72.dp).together(), Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) {
                    Image(painterResource(it.icon), null, Modifier.size(60.dp))
                    Text(
                        it.name, style = MaterialTheme.typography.bodySmall, color = Fold.Quiet, textAlign = TextAlign.Center,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
    if (missing.isNotEmpty()) {
        Panel(stringResource(R.string.icons_missing)) {
            Note(R.string.icons_missing_about)
            Text(missing.joinToString { it.name })
            SecondaryButton(stringResource(R.string.icons_share), {
                val list = missing.joinToString("\n") { "${it.name}: ${it.component}" }
                context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, list), null))
            }, Modifier.fillMaxWidth())
        }
    }
    Text(stringResource(R.string.icons_source), Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, color = Fold.Quiet)
}

private fun Context.installed(): List<Installed> {
    val apps = packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
    val wanted = apps.associateBy { "ComponentInfo{${it.activityInfo.packageName}/${it.activityInfo.name}}" }
    val icons = HashMap<String, String>()
    resources.getXml(R.xml.appfilter).use { xml ->
        while (xml.next() != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
            if (xml.eventType != org.xmlpull.v1.XmlPullParser.START_TAG || xml.name != "item") continue
            val component = xml.getAttributeValue(null, "component")
            if (component in wanted) icons[component] = xml.getAttributeValue(null, "drawable")
        }
    }
    return wanted.map { (component, app) ->
        val icon = icons[component]?.let { resources.getIdentifier(it, "drawable", packageName) } ?: 0
        Installed(app.loadLabel(packageManager).toString(), component.removeSurrounding("ComponentInfo{", "}"), icon)
    }.sortedBy { it.name.lowercase() }
}
