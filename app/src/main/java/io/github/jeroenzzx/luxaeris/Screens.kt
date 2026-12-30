package io.github.jeroenzzx.luxaeris

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.media.ThumbnailUtils
import android.net.Uri
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Where a wallpaper goes. */
enum class Where(val title: Int, val flags: Int) {
    HOME(R.string.where_home, WallpaperManager.FLAG_SYSTEM), LOCK(R.string.where_lock, WallpaperManager.FLAG_LOCK),
    BOTH(R.string.where_both, WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK),
}

/** What a screen shows now. */
enum class Shown(val title: Int) { MOVING(R.string.shown_moving), STILL(R.string.shown_still), OTHER(R.string.shown_other) }

/** What is on the home screen and on the lock screen. */
data class OnScreens(val home: Shown, val lock: Shown) {
    /** The screen that moves along although only the other one was wanted. */
    fun unasked(wanted: Where): Where? = when {
        wanted == Where.HOME && lock == Shown.MOVING -> Where.LOCK
        wanted == Where.LOCK && home == Shown.MOVING -> Where.HOME
        else -> null
    }
}

/**
 * An app may put a picture on either screen by itself, but a moving wallpaper only by way of a window of the system, which
 * has the last word on the screen. So this looks afterwards at what came of it.
 */
class Screens(private val context: Context) {
    private val manager = WallpaperManager.getInstance(context)
    private val prefs = context.getSharedPreferences("screens", Context.MODE_PRIVATE)

    fun now(): OnScreens {
        val home = shown(WallpaperManager.FLAG_SYSTEM)
        // Without one of its own the lock screen shows that of the home screen.
        val own = runCatching { manager.getWallpaperId(WallpaperManager.FLAG_LOCK) >= 0 }.getOrDefault(false)
        return OnScreens(home, if (own) shown(WallpaperManager.FLAG_LOCK) else home)
    }

    private fun shown(flag: Int): Shown = runCatching {
        when {
            manager.getWallpaperInfo(flag)?.component == ComponentName(context, LightWallpaper::class.java) -> Shown.MOVING
            // Each wallpaper has a number of its own, so another one in its place shows.
            prefs.getInt("$flag", -1).let { it > 0 && it == manager.getWallpaperId(flag) } -> Shown.STILL
            else -> Shown.OTHER
        }
    }.getOrDefault(Shown.OTHER)

    /** Puts the light at rest on [where], and leaves the other screen alone. Not on the main thread. */
    fun still(where: Where, look: Look, scenes: Scenes): Boolean = when {
        where != Where.BOTH || scenes.home == scenes.lock -> still(where, look, if (where == Where.LOCK) scenes.lock else scenes.home)
        else -> still(Where.HOME, look, scenes.home) && still(Where.LOCK, look, scenes.lock)
    }

    private fun still(where: Where, look: Look, photo: Photo?): Boolean = runCatching {
        val (width, height) = size()
        val picture = Backdrop.of(context, photo).still(width, height, context.resources.displayMetrics.density, look)
        val number = put(picture, where)
        prefs.edit().apply {
            for (flag in listOf(WallpaperManager.FLAG_SYSTEM, WallpaperManager.FLAG_LOCK)) if (where.flags and flag != 0) putInt("$flag", number)
        }.apply()
        number > 0
    }.getOrDefault(false)

    /** Puts any other picture on [where], as it is. Not on the main thread. */
    fun other(where: Where, from: Uri): Boolean = runCatching {
        val picture = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, from)) { decoder, info, _ ->
            val (width, height) = keptSize(info.size.width, info.size.height)
            decoder.setTargetSize(width, height)
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
        val (width, height) = size()
        put(ThumbnailUtils.extractThumbnail(picture, width, height), where) > 0
    }.getOrDefault(false)

    private fun put(picture: Bitmap, where: Where) = manager.setBitmap(picture, null, true, where.flags)

    private fun size() = context.getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds.let { it.width() to it.height() }
}

/** Choosing a screen, and putting the wallpaper there. */
@Composable
internal fun PutOnScreens(photos: PhotoStore) {
    val context = LocalContext.current
    val look = LocalLooks.current.look
    val scope = rememberCoroutineScope()
    val screens = remember(context) { Screens(context) }
    var now by remember { mutableStateOf(screens.now()) }
    var where by rememberSaveable(photos.apart) {
        mutableStateOf(if (photos.apart || now == OnScreens(Shown.MOVING, Shown.MOVING)) Where.BOTH else Where.HOME)
    }
    var said by remember { mutableStateOf<Int?>(null) }
    var busy by remember { mutableStateOf(false) }
    LifecycleResumeEffect(screens) {
        now = screens.now()
        onPauseOrDispose {}
    }
    fun put(way: (Screens) -> Boolean) {
        if (busy) return
        busy = true
        said = null
        scope.launch {
            val done = withContext(Dispatchers.Default) { way(screens) }
            now = screens.now()
            said = if (done) R.string.where_done else R.string.where_failed
            busy = false
        }
    }
    val unasked = if (photos.apart) null else now.unasked(where)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { from ->
        if (from != null && unasked != null) put { it.other(unasked, from) }
    }

    Text(stringResource(R.string.where))
    FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
        Where.entries.forEach { Chip(stringResource(it.title), where == it) { where = it; said = null } }
    }
    val scenes = photos.scenes
    PrimaryButton(stringResource(R.string.where_moving), {
        said = null
        context.open(
            Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
                .putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, ComponentName(context, LightWallpaper::class.java)),
            Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER),
        )
    }, Modifier.fillMaxWidth())
    Note(if (photos.apart) R.string.where_apart_about else R.string.where_moving_about)
    SecondaryButton(stringResource(R.string.where_still), { put { it.still(where, look, scenes) } }, Modifier.fillMaxWidth())
    Note(R.string.where_still_about)
    if (busy) Text(stringResource(R.string.where_busy), Modifier.announced(), color = Fold.Quiet)
    said?.let { Text(stringResource(it), Modifier.announced()) }
    for ((screen, shown) in listOf(Where.HOME to now.home, Where.LOCK to now.lock)) {
        Row(Modifier.fillMaxWidth().together(), Arrangement.spacedBy(12.dp)) {
            Text(stringResource(screen.title), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(shown.title), style = MaterialTheme.typography.bodyMedium, color = Fold.Quiet)
        }
    }
    if (unasked != null) {
        Text(stringResource(if (unasked == Where.LOCK) R.string.where_lock_too else R.string.where_home_too), Modifier.announced())
        SecondaryButton(stringResource(if (unasked == Where.LOCK) R.string.where_lock_photo else R.string.where_home_photo), {
            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }, Modifier.fillMaxWidth())
    }
}
