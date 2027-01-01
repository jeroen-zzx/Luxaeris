package io.github.jeroenzzx.luxaeris

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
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
    val photos = remember(context) { PhotoStore(context.applicationContext) }
    var saved by remember { mutableStateOf<Int?>(null) }
    var failed by remember { mutableStateOf(false) }
    var codes by rememberSaveable { mutableStateOf(false) }

    Panel(stringResource(R.string.step_colours)) {
        Note(R.string.step_colours_about)
        PrimaryButton(stringResource(R.string.step_colours_go), {
            scope.launch {
                failed = !withContext(Dispatchers.Default) {
                    val (width, height, density) = COVER
                    context.savePicture("Luxaeris-kleuren", Backdrop(SHEET).still(width, height, density, looks.look))
                }
                if (!failed) context.openThemePark()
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
        SecondaryButton(stringResource(R.string.step_icons_open), context::openThemePark, Modifier.fillMaxWidth())
        Note(R.string.step_icons_colour)
    }
    Panel(stringResource(R.string.step_wallpaper)) {
        Note(R.string.step_wallpaper_about)
        ToggleRow(stringResource(R.string.apart), photos.apart, stringResource(R.string.apart_about)) { photos.split(it) }
        var lock by rememberSaveable { mutableStateOf(false) }
        if (photos.apart) Row(Modifier.fillMaxWidth()) {
            listOf(R.string.where_home to false, R.string.where_lock to true).forEach { (title, second) ->
                Shape(stringResource(title), lock == second, Modifier.weight(1f)) { lock = second }
            }
        }
        val shown = if (photos.apart && lock) photos.lock else photos.home
        key(shown) { OwnPhoto(shown) }
        PutOnScreens(photos)
        Hairline()
        Note(R.string.step_still_about)
        QuietButton(stringResource(R.string.step_still_save), {
            scope.launch {
                saved = withContext(Dispatchers.Default) {
                    if (context.saveStills(looks.look, shown.photo)) R.string.step_still_done else R.string.step_still_failed
                }
            }
        })
        saved?.let { Text(stringResource(it), Modifier.announced(), style = MaterialTheme.typography.bodySmall, color = Fold.Quiet) }
    }
    Panel(stringResource(R.string.step_night)) {
        Note(R.string.step_night_about)
        NightChoice(photos.home.photo)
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
private fun OwnPhoto(photos: PhotoOf) {
    val context = LocalContext.current
    val look = LocalLooks.current.look
    val scope = rememberCoroutineScope()
    var failed by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { from ->
        if (from != null) scope.launch {
            val file = withContext(Dispatchers.IO) { photos.bring(from) }
            val spot = if (file != null && photos.photo?.spot != null) withContext(Dispatchers.Default) { photos.spot(file) } else null
            failed = file == null
            if (file != null) {
                photos.change(photos.photo?.copy(file = file, across = 0.5f, down = 0.5f, spot = spot) ?: Photo(file))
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

    val shown by produceState<Preview?>(null, photo) {
        // Two of them, since each keeps the size of its own screen.
        value = withContext(Dispatchers.Default) { Preview(photo, List(2) { Backdrop.of(context, photo) }) }
    }
    // Cutting out and contours that were not made before take a few seconds.
    val old = shown?.photo?.takeIf { it.file == photo.file }
    val drawing = photo.contours && (old == null || !old.contours || old.detail != photo.detail)
    val cutting = photo.cut && old?.cut != true
    val light = LocalLight.current
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.Bottom) {
        listOf(COVER to R.string.photo_cover, INSIDE to R.string.photo_inside).forEachIndexed { index, (screen, about) ->
            // As wide as the screens are to each other when both are as high.
            val shape = screen.first / screen.second.toFloat()
            val said = stringResource(about)
            Box(Modifier.weight(shape).aspectRatio(shape).clip(Fold.Corner).background(Fold.Obsidian).border(1.dp, Fold.Rim, Fold.Corner)) {
                shown?.backdrops?.get(index)?.let { backdrop ->
                    Canvas(Modifier.matchParentSize().semantics { contentDescription = said; role = Role.Image }) {
                        val glint = light.glint.value
                        // The same movement as on the wallpaper, as far as it can be told from the light in the app.
                        val eye = (glint - AT_REST * SUN_SHARE).let { Offset(it.x / look.sideways.coerceAtLeast(0.2f), it.y / look.forward.coerceAtLeast(0.2f)) }
                        backdrop.draw(
                            drawContext.canvas.nativeCanvas, size.width.toInt(), size.height.toInt(), screen.third * size.width / screen.first, look,
                            Sky(0f, 0f, 1f, light.red, light.green, light.blue), light.sun.value, glint, lean = Backdrop.leanOf(eye),
                        )
                    }
                }
                val size = shown?.backdrops?.first()?.size
                if (photo.contours && photo.spot != null && size != null) SpotOver(photo, size) { across, down ->
                    photos.change(photos.photo?.run { copy(spot = spot?.copy(across = across, down = down)) })
                }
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
    if (cutting) Note(R.string.photo_cutting) else if (drawing) Note(R.string.photo_drawing) else if (photo.contours) Note(R.string.photo_contours_about)
    key(photo.file, photo.contours) {
        Percent(R.string.photo_depth, photo.depth, 0..20) { photos.change(photos.photo?.copy(depth = it)) }
        if (photo.cut && !cutting && shown?.backdrops?.first()?.someone == false) Note(R.string.photo_nobody)
        if (photo.contours) {
            Percent(R.string.photo_sharp, photo.sharp, 0..20) { photos.change(photos.photo?.copy(sharp = it)) }
            Rail(stringResource(R.string.photo_detail), photo.detail, DETAILS) { photos.change(photos.photo?.copy(detail = it)) }
            Row(Modifier.fillMaxWidth()) {
                Shape(stringResource(R.string.photo_everywhere), photo.spot == null && !photo.person, Modifier.weight(1f)) {
                    photos.change(photos.photo?.copy(spot = null, person = false))
                }
                Shape(stringResource(R.string.photo_person), photo.person, Modifier.weight(1f)) {
                    photos.change(photos.photo?.copy(spot = null, person = true))
                }
                Shape(stringResource(R.string.photo_spot), photo.spot != null, Modifier.weight(1f)) {
                    if (photo.spot == null) scope.launch {
                        val spot = withContext(Dispatchers.Default) { photos.spot(photo.file) }
                        // Another photo may have come in the meantime.
                        photos.photo?.let { if (it.file == photo.file) photos.change(it.copy(spot = spot, person = false)) }
                    }
                }
            }
            photo.spot?.let { spot ->
                Note(R.string.photo_spot_about)
                key(spot.across, spot.down) {
                    Percent(R.string.photo_spot_size, spot.size, 2..30) {
                        photos.change(photos.photo?.run { copy(spot = this.spot?.copy(size = it)) })
                    }
                }
            }
            if (photo.spot != null || photo.person) {
                Percent(R.string.photo_around, photo.around, 0..20) { photos.change(photos.photo?.copy(around = it)) }
            }
        }
        Percent(R.string.photo_dark, photo.dark, if (photo.contours) 0..20 else 0..16) { photos.change(photos.photo?.copy(dark = it)) }
        Percent(R.string.photo_across, photo.across, 0..20) { photos.change(photos.photo?.copy(across = it)) }
        Percent(R.string.photo_down, photo.down, 0..20) { photos.change(photos.photo?.copy(down = it)) }
    }
    if (!photo.contours) ToggleRow(stringResource(R.string.photo_shine), photo.shine) { photos.change(photos.photo?.copy(shine = it)) }
    ToggleRow(stringResource(R.string.photo_line), photo.line) { photos.change(photos.photo?.copy(line = it)) }
    QuietButton(stringResource(R.string.photo_remove), {
        photos.change(null)
        scope.launch(Dispatchers.IO) { photos.tidy() }
    })
    Hairline()
}

/** The two screens with a [photo] on them. */
private class Preview(val photo: Photo, val backdrops: List<Backdrop>)

/** Shows on an example where the lines gather. A tap brings them there. */
@Composable
private fun BoxScope.SpotOver(photo: Photo, size: Pair<Int, Int>, onMove: (Float, Float) -> Unit) {
    val (across, down) = size
    val move by rememberUpdatedState(onMove)
    Canvas(Modifier.matchParentSize().pointerInput(photo.file, photo.across, photo.down, size) {
        detectTapGestures {
            val (x, y) = photo.under(it.x, it.y, this.size.width, this.size.height, across, down)
            move(x, y)
        }
    }) {
        val spot = photo.spot ?: return@Canvas
        val fit = photo.on(this.size.width.toInt(), this.size.height.toInt(), across, down)
        val (wide, high) = spot.reach(across, down)
        drawOval(
            Fold.Sand.copy(alpha = 0.55f),
            Offset(fit.left + (spot.across * across - wide) * fit.zoom, fit.top + (spot.down * down - high) * fit.zoom),
            Size(2 * wide * fit.zoom, 2 * high * fit.zoom),
            style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))),
        )
    }
}

/** A slider in steps of five percent. */
@Composable
internal fun Percent(title: Int, value: Float, range: IntRange, onChange: (Float) -> Unit) {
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
internal fun Note(text: Int) = Text(stringResource(text), style = MaterialTheme.typography.bodyMedium, color = Fold.Quiet)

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

internal fun Context.openThemePark() = open(
    packageManager.getLaunchIntentForPackage(THEME_PARK), Intent(Intent.ACTION_VIEW, Uri.parse("samsungapps://ProductDetail/$THEME_PARK")),
)

/** Opens the first of [ways] that this phone knows. */
internal fun Context.open(vararg ways: Intent?) {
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

/**
 * An app on this phone. [icon] is its picture in this pack, or 0, and [glyph] the name of its lines. With [days] in front
 * of the day of the month it is the name of the lines for that day. Launchers only find an icon that is there for [exact]ly
 * this start screen; the pack made on the phone has the right one in any case.
 */
class Installed(val name: String, val component: String, val icon: Int, val glyph: String? = null, val days: String? = null, val exact: Boolean = true)

/** The icon for an app of which the start screen has another name than the pack knows: the one that most of its others have. */
fun usual(icons: List<String>): String? = icons.groupingBy { it }.eachCount().maxByOrNull { it.value }?.takeIf { it.value * 2 > icons.size }?.key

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
    Panel(stringResource(R.string.colours_title)) {
        Note(R.string.colours_about)
        ColourChoice(drawn)
    }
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
    val renamed = drawn.filter { !it.exact }
    if (missing.isNotEmpty() || renamed.isNotEmpty()) {
        Panel(stringResource(R.string.icons_missing)) {
            if (missing.isNotEmpty()) {
                Note(R.string.icons_missing_about)
                Text(missing.joinToString { it.name })
            }
            if (renamed.isNotEmpty()) {
                Note(R.string.icons_renamed_about)
                Text(renamed.joinToString { it.name })
            }
            SecondaryButton(stringResource(R.string.icons_share), {
                val list = (missing + renamed).joinToString("\n") { "${it.name}: ${it.component}" }
                context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, list), null))
            }, Modifier.fillMaxWidth())
        }
    }
    Text(stringResource(R.string.icons_source), Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, color = Fold.Quiet)
}

private fun Context.installed(): List<Installed> {
    val apps = packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
    val wanted = apps.associateBy { "ComponentInfo{${it.activityInfo.packageName}/${it.activityInfo.name}}" }
    val packages = apps.groupBy({ it.activityInfo.packageName }, { mutableListOf<String>() }).mapValues { it.value.first() }
    val icons = HashMap<String, String>()
    val days = HashMap<String, String>()
    resources.getXml(R.xml.appfilter).use { xml ->
        while (xml.next() != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
            if (xml.eventType != org.xmlpull.v1.XmlPullParser.START_TAG || xml.name !in listOf("item", "calendar")) continue
            val component = xml.getAttributeValue(null, "component")
            if (xml.name == "item") packages[component?.substringAfter('{')?.substringBefore('/')]?.add(xml.getAttributeValue(null, "drawable"))
            if (component !in wanted) continue
            if (xml.name == "item") icons[component] = xml.getAttributeValue(null, "drawable") else days[component] = xml.getAttributeValue(null, "prefix")
        }
    }
    return wanted.map { (component, app) ->
        val drawable = icons[component] ?: usual(packages.getValue(app.activityInfo.packageName))
        val icon = drawable?.let { resources.getIdentifier(it, "drawable", packageName) } ?: 0
        Installed(
            app.loadLabel(packageManager).toString(), component.removeSurrounding("ComponentInfo{", "}"), icon, drawable?.removePrefix("fold_"),
            days[component]?.removePrefix("fold_"), component in icons || component in days,
        )
    }.sortedBy { it.name.lowercase() }
}
