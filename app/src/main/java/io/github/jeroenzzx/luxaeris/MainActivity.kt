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
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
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
import kotlin.math.roundToInt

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
    val photos = remember(context) { PhotoStore(context.applicationContext) }
    var saved by remember { mutableStateOf<Int?>(null) }
    var failed by remember { mutableStateOf(false) }
    var codes by rememberSaveable { mutableStateOf(false) }

    fun openThemePark() = context.open(
        context.packageManager.getLaunchIntentForPackage(THEME_PARK),
        Intent(Intent.ACTION_VIEW, Uri.parse("samsungapps://ProductDetail/$THEME_PARK")),
    )

    Panel(stringResource(R.string.step_colours)) {
        Note(R.string.step_colours_about)
        PrimaryButton(stringResource(R.string.step_colours_go), {
            scope.launch {
                failed = !withContext(Dispatchers.Default) {
                    val (width, height, density) = COVER
                    context.savePicture("Luxaeris-kleuren", Backdrop(SHEET).still(width, height, density, looks.look))
                }
                if (!failed) openThemePark()
            }
        }, Modifier.fillMaxWidth())
        if (failed) Note(R.string.step_still_failed)
        listOf(R.string.step_colours_1, R.string.step_colours_2, R.string.step_colours_3, R.string.step_colours_4)
            .forEachIndexed { index, step ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("${index + 1}", color = Fold.Quiet)
                    Text(stringResource(step))
                }
            }
        Hairline()
        Text(stringResource(R.string.step_example))
        Example()
    }
    Panel(stringResource(R.string.step_icons)) {
        Note(R.string.step_icons_about)
        SecondaryButton(stringResource(R.string.step_icons_open), ::openThemePark, Modifier.fillMaxWidth())
    }
    Panel(stringResource(R.string.step_wallpaper)) {
        Note(R.string.step_wallpaper_about)
        OwnPhoto(photos)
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
                    if (context.saveStills(looks.look, photos.photo)) R.string.step_still_done else R.string.step_still_failed
                }
            }
        }, Modifier.fillMaxWidth())
        saved?.let { Text(stringResource(it), Modifier.announced(), style = MaterialTheme.typography.bodySmall, color = Fold.Quiet) }
    }
    Panel(stringResource(R.string.step_other)) {
        Note(R.string.step_palette_about)
        QuietButton(stringResource(if (codes) R.string.codes_hide else R.string.codes_show), { codes = !codes })
        if (codes) {
            Note(R.string.step_panel_about)
            Text(stringResource(R.string.step_panel))
            Swatch(R.string.colour_ground, Panels.Ground)
            Swatch(R.string.colour_off, Panels.Off)
            Swatch(R.string.colour_on, Panels.On)
            Swatch(R.string.colour_slider, Fold.Bronze)
            Swatch(R.string.colour_symbols, Fold.Sand)
            Hairline()
            Text(stringResource(R.string.step_keyboard))
            Swatch(R.string.colour_ground, Fold.Obsidian)
            Swatch(R.string.colour_keys, Fold.Glass)
            Swatch(R.string.colour_enter, Fold.Espresso)
            Swatch(R.string.colour_letters, Fold.Sand)
        }
    }
}

/** Choosing an own photo for under the light, and how it lies there. */
@Composable
private fun OwnPhoto(photos: PhotoStore) {
    val context = LocalContext.current
    val look = LocalLooks.current.look
    val scope = rememberCoroutineScope()
    var failed by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { from ->
        if (from != null) scope.launch {
            val file = withContext(Dispatchers.IO) { photos.bring(from) }
            failed = file == null
            if (file != null) {
                photos.change(photos.photo?.copy(file = file, across = 0.5f, down = 0.5f) ?: Photo(file))
                withContext(Dispatchers.IO) { photos.tidy() }
            }
        }
    }
    val photo = photos.photo
    SecondaryButton(stringResource(if (photo == null) R.string.photo_choose else R.string.photo_other), {
        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }, Modifier.fillMaxWidth())
    if (failed) Text(stringResource(R.string.photo_failed), Modifier.announced(), color = Fold.Quiet)
    if (photo == null) return

    val shown by produceState<Pair<Photo, List<ImageBitmap>>?>(null, photo, look) {
        value = photo to withContext(Dispatchers.Default) {
            val backdrop = Backdrop.of(context, photo)
            listOf(COVER, INSIDE).map { (width, height, density) ->
                backdrop.quick(width / 3, height / 3, density / 3, look).asImageBitmap()
            }
        }
    }
    // Contours that were not made before take a second or two.
    val drawing = photo.contours && shown?.first.let { it == null || !it.contours || it.file != photo.file || it.detail != photo.detail }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.Bottom) {
        listOf(COVER to R.string.photo_cover, INSIDE to R.string.photo_inside).forEachIndexed { index, (screen, about) ->
            // As wide as the screens are to each other when both are as high.
            val shape = screen.first / screen.second.toFloat()
            Box(Modifier.weight(shape).aspectRatio(shape).clip(Fold.Corner).background(Fold.Obsidian).border(1.dp, Fold.Rim, Fold.Corner)) {
                shown?.second?.getOrNull(index)?.let { Image(it, stringResource(about), Modifier.fillMaxWidth()) }
            }
        }
    }
    Row(Modifier.fillMaxWidth()) {
        listOf(R.string.photo_style_photo to false, R.string.photo_style_contours to true).forEach { (title, contours) ->
            Shape(stringResource(title), photo.contours == contours, Modifier.weight(1f)) {
                photos.change(photos.photo?.styled(contours))
            }
        }
    }
    if (photo.contours) Note(if (drawing) R.string.photo_drawing else R.string.photo_contours_about)
    key(photo.file, photo.contours) {
        if (photo.contours) {
            Rail(stringResource(R.string.photo_detail), photo.detail, DETAILS) { photos.change(photos.photo?.copy(detail = it)) }
        }
        Percent(R.string.photo_dark, photo.dark, if (photo.contours) 0..20 else 0..16) { photos.change(photos.photo?.copy(dark = it)) }
        Percent(R.string.photo_across, photo.across, 0..20) { photos.change(photos.photo?.copy(across = it)) }
        Percent(R.string.photo_down, photo.down, 0..20) { photos.change(photos.photo?.copy(down = it)) }
    }
    ToggleRow(stringResource(R.string.photo_line), photo.line) { photos.change(photos.photo?.copy(line = it)) }
    QuietButton(stringResource(R.string.photo_remove), {
        photos.change(null)
        scope.launch(Dispatchers.IO) { photos.tidy() }
    })
    Hairline()
}

/** A slider in steps of five percent. */
@Composable
private fun Percent(title: Int, value: Float, range: IntRange, onChange: (Float) -> Unit) {
    val steps = (value * 20).roundToInt()
    Rail(stringResource(title), steps, range, stringResource(R.string.look_percent, steps * 5)) { onChange(it / 20f) }
}

/** The colours of the quick panel. */
private object Panels {
    val Ground = Color(0xFF131316)
    val Off = Fold.Glass
    val On = Color(0xFF7E5642)
}

/** A quick panel and a keyboard in small, to compare the phone with. */
@Composable
private fun Example() = Column(
    Modifier.fillMaxWidth().background(Panels.Ground, Fold.Corner).border(1.dp, Fold.Rim, Fold.Corner).padding(16.dp),
    Arrangement.spacedBy(14.dp),
) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        listOf(Icons.Waves to true, Icons.Pulse to true, Icons.Bars to false, Icons.Play to false).forEach { (icon, on) ->
            Box(Modifier.size(46.dp).background(if (on) Panels.On else Panels.Off, CircleShape), Alignment.Center) {
                Icon(icon, null, Modifier.size(20.dp), Fold.Sand)
            }
        }
    }
    Box(Modifier.fillMaxWidth().height(14.dp).background(Panels.Off, CircleShape)) {
        Box(Modifier.fillMaxWidth(0.6f).height(14.dp).background(Fold.Bronze, CircleShape))
    }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(5.dp)) {
        "asdfgh".forEach {
            Box(Modifier.weight(1f).height(34.dp).background(Fold.Glass, Fold.Corner), Alignment.Center) {
                Text("$it", style = MaterialTheme.typography.bodyMedium)
            }
        }
        Box(Modifier.weight(1.5f).height(34.dp).background(Panels.On, Fold.Corner))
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

private fun Context.saveStills(look: Look, photo: Photo?): Boolean = listOf("cover" to COVER, "open" to INSIDE).all { (name, screen) ->
    val (width, height, density) = screen
    savePicture("Luxaeris-$name", Backdrop.of(this, photo).still(width, height, density, look))
}

/** Puts a picture in the album of this app, in place of an earlier one with the same name. */
private fun Context.savePicture(name: String, picture: Bitmap): Boolean {
    val album = Environment.DIRECTORY_PICTURES + "/Luxaeris"
    val all = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
    // Without a permission an app only sees, and so only removes, pictures it made itself.
    contentResolver.delete(
        all, "${MediaStore.Images.Media.DISPLAY_NAME} = ? AND ${MediaStore.Images.Media.RELATIVE_PATH} = ?", arrayOf("$name.png", "$album/"),
    )
    val about = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "$name.png")
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        put(MediaStore.Images.Media.RELATIVE_PATH, album)
        put(MediaStore.Images.Media.IS_PENDING, 1)
    }
    val place = contentResolver.insert(all, about) ?: return false
    val written = runCatching {
        contentResolver.openOutputStream(place)!!.use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }.getOrDefault(false)
    if (written) {
        contentResolver.update(place, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
    } else {
        contentResolver.delete(place, null, null)
    }
    return written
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
