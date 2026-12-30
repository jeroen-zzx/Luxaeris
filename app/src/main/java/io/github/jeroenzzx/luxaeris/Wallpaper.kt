package io.github.jeroenzzx.luxaeris

import android.app.KeyguardManager
import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Picture
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.service.wallpaper.WallpaperService
import android.view.Choreographer
import android.view.Surface
import android.view.SurfaceHolder
import androidx.compose.ui.geometry.Offset
import androidx.core.content.ContextCompat
import java.util.TimeZone
import kotlin.concurrent.thread
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** The black with the bronze line, as [Modifier.backdrop] draws it, but on any canvas, and with an own photo if there is one. */
class Backdrop(program: String = BACKDROP, private val photo: Photo? = null, private val pictures: Pictures? = null) {
    private val shader = RuntimeShader(LIB + program)
    private val paint = Paint().apply { shader = this@Backdrop.shader }

    private var laid = 0 to 0

    /** The width and the height of the photo as it is drawn. */
    val size = pictures?.photo?.let { it.width to it.height }

    /** Whether somebody was found in the photo, if it was looked for. */
    val someone = pictures?.cut != null

    /** Lays the photo out as a layer for the program, again when the screen gets another size. */
    private fun lay(width: Int, height: Int) {
        if (photo == null || pictures == null || laid == width to height) return
        laid = width to height
        fun layer(picture: Bitmap): Pair<BitmapShader, Fit> {
            val fit = photo.on(width, height, picture.width, picture.height)
            return BitmapShader(picture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                setLocalMatrix(Matrix().apply { setScale(fit.zoom, fit.zoom); postTranslate(fit.left, fit.top) })
                filterMode = BitmapShader.FILTER_MODE_LINEAR
            } to fit
        }
        val (ground, on) = layer(pictures.photo)
        shader.setInputShader("uPhoto", ground)
        pictures.lines?.let {
            val (lines, fit) = layer(it)
            // These are measures and not colours, so they must come through as they are.
            shader.setInputBuffer("uLines", lines)
            shader.setFloatUniform("uZoom", fit.zoom)
            shader.setInputShader("uFine", pictures.fine?.let { fine -> layer(fine).first } ?: ground)
            shader.setFloatUniform("uSharp", if (pictures.fine == null) 0f else photo.sharp)
            val spot = photo.spot ?: Spot()
            val (wide, high) = spot.reach(pictures.photo.width, pictures.photo.height)
            shader.setFloatUniform(
                "uSpot", on.left + spot.across * pictures.photo.width * on.zoom, on.top + spot.down * pictures.photo.height * on.zoom,
                wide * on.zoom, high * on.zoom,
            )
            shader.setFloatUniform("uAround", if (photo.spot == null && !(photo.person && pictures.cut != null)) 1f else photo.around)
            if (pictures.cut != null) shader.setFloatUniform("uPerson", if (photo.person) 1f else 0f)
        }
        pictures.cut?.let {
            shader.setInputBuffer("uMask", layer(it.mask).first)
            shader.setInputShader("uBehind", layer(it.behind).first)
        }
        if (pictures.lines == null) shader.setFloatUniform("uShine", if (photo.shine) 1f else 0f)
        shader.setFloatUniform("uDark", photo.dark)
        shader.setFloatUniform("uDrawn", if (photo.line) 1f else 0f)
    }

    /** Draws it over the whole [canvas], or as a veil over what is already there when it is less than fully [solid]. */
    fun draw(
        canvas: android.graphics.Canvas, width: Int, height: Int, density: Float, look: Look, sky: Sky, sun: Offset, glint: Offset,
        tone: Tone = Tone(), solid: Float = 1f, lean: Offset = Offset.Zero,
    ) {
        paint.alpha = (solid * 255).toInt()
        if (pictures != null) {
            shader.setFloatUniform("uTone", tone.photo, tone.grey, tone.warm, tone.bronze)
        } else {
            // Without a photo there is only the bronze on its black.
            paint.colorFilter = if (tone.bronze == 1f) null else ColorMatrixColorFilter(ColorMatrix().apply { setScale(tone.bronze, tone.bronze, tone.bronze, 1f) })
        }
        lay(width, height)
        if (photo != null && someone) {
            val most = photo.depth * FURTHEST * density
            // The nearer something is, the more it goes against the eye.
            shader.setFloatUniform("uShift", lean.x * most, -lean.y * most)
            shader.setFloatUniform("uGrow", 1f / (1f - 2f * most / min(width, height)))
        }
        shader.setFloatUniform("uOrigin", 0f, 0f)
        shader.setFloatUniform("uSize", width.toFloat(), height.toFloat())
        shader.setFloatUniform("uWindow", width.toFloat(), height.toFloat())
        shader.setFloatUniform("uDp", density)
        shader.setFloatUniform("uRadius", 0f)
        shader.setFloatUniform("uWide", if (width / density >= 600f) 1f else 0f)
        shader.setFloatUniform("uLine", look.line.ordinal.toFloat())
        shader.setFloatUniform("uWarm", look.warmth)
        shader.setFloatUniform("uGain", look.bronze, look.glass, look.grain)
        shader.setFloatUniform("uSun", sun.x, sun.y)
        shader.setFloatUniform("uGlint", glint.x, glint.y)
        shader.setFloatUniform("uLamp", sky.red, sky.green, sky.blue)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
    }

    /** One picture of it at rest, for a screen on which nothing may move. */
    fun still(width: Int, height: Int, density: Float, look: Look): Bitmap {
        val drawn = quick(width, height, density, look)
        return drawn.copy(Bitmap.Config.ARGB_8888, false).also { drawn.recycle() }
    }

    /** The same, but it stays on the graphics chip: only to show. */
    fun quick(width: Int, height: Int, density: Float, look: Look, tone: Tone = Tone()): Bitmap {
        val picture = Picture()
        draw(picture.beginRecording(width, height), width, height, density, look, Sky.NOON, AT_REST, AT_REST * SUN_SHARE, tone)
        picture.endRecording()
        // These programs only run on the graphics chip.
        return Bitmap.createBitmap(picture, width, height, Bitmap.Config.HARDWARE)
    }

    companion object {
        /** How far a person moves at most, in dp. What is behind goes the other way. */
        private const val FURTHEST = 16f

        /** How far the eye is aside, from where it sees the phone: up to 1 each way, and gently towards that. */
        fun leanOf(eye: Offset): Offset {
            val far = eye / 0.35f
            return far / sqrt(1f + far.x * far.x + far.y * far.y)
        }

        /** With the photo, or the black when there is none or it can't be read. Not on the main thread. */
        fun of(context: Context, photo: Photo?): Backdrop {
            val pictures = photo?.let { PhotoStore.load(context, it) } ?: return Backdrop()
            return Backdrop(program(pictures.lines != null, pictures.cut != null), photo, pictures)
        }
    }
}

/**
 * A picture for Theme Park, which makes the colours of a theme from a photo: a large sheet of satin bronze in black. Three
 * colours, so that there is little to choose wrong, and good enough to look at as a wallpaper.
 */
const val SHEET = """
half4 main(float2 p) {
  float2 at = p / uWindow;
  float edge = mix(-0.12, 1.20, smoothstep(0.02, 1.0, at.y));
  float d = (at.x - edge) * uWindow.x / uDp;
  float inside = 1.0 - smoothstep(-0.8, 0.8, d);
  float v = 0.60 + 0.19 * lobe(at.x * 0.7 - at.y + 0.42, 0.30);
  v += 0.24 * exp(-abs(d) / 2.2);
  float3 c = mix(float3(0.039, 0.039, 0.047), bronzeRamp(v), inside);
  return half4(half3(c + dither(p)), 1.0);
}
"""

/** A spring that never swings past where it is going, the same as the apps have. */
class Spring(private val stiffness: Float, start: Offset) {
    var place = start
        private set
    private var speed = Offset.Zero

    /** Moves on for [seconds] towards [goal], and says whether there is still some way to go. */
    fun step(goal: Offset, seconds: Float): Boolean {
        val pace = sqrt(stiffness)
        val away = place - goal
        val push = speed + away * pace
        val fade = exp(-pace * seconds)
        place = goal + (away + push * seconds) * fade
        speed = (speed - push * (pace * seconds)) * fade
        if ((place - goal).getDistance() > 0.0005f || speed.getDistance() > 0.002f) return true
        jump(goal)
        return false
    }

    fun jump(goal: Offset) {
        place = goal
        speed = Offset.Zero
    }
}

/**
 * The bronze line as a wallpaper. Its light is the one from the apps: the sun, and how the phone is held. It only listens
 * and draws while the wallpaper is in sight, and draws nothing while the phone lies still.
 *
 * Some phones, those of Samsung among them, only put a moving wallpaper on the home and the lock screen together. So it finds
 * out by itself which of the two is in sight and draws what belongs there.
 */
class LightWallpaper : WallpaperService() {
    override fun onCreateEngine(): Engine = Bronze()

    private inner class Bronze : Engine(), SensorEventListener, SharedPreferences.OnSharedPreferenceChangeListener,
        Choreographer.FrameCallback {
        private val sensors = getSystemService(SensorManager::class.java)
        private val power = getSystemService(PowerManager::class.java)
        private val prefs = getSharedPreferences("look", Context.MODE_PRIVATE)
        private var look = Look.from(prefs.getString("look", null))
        private val nights = Night.prefsOf(this@LightWallpaper)
        private var night = Night.read(nights)
        private var tone = Tone()
        private val photos = listOf(PhotoStore.prefsOf(this@LightWallpaper), PhotoStore.lockPrefsOf(this@LightWallpaper), nights)
        private var scenes = Scenes(null, null)
        private var home = Backdrop()
        private var lock = home
        private val guard = getSystemService(KeyguardManager::class.java)
        private val wallpapers = WallpaperManager.getInstance(this@LightWallpaper)
        private val clock = Handler(Looper.getMainLooper())

        /** Whether the lock screen is in sight, and how far its picture has come forward, from 0 to 1. */
        private var locked = false
        private var veil = 0f
        private var sky = Sky.now()
        private var looked = 0L
        private var eye = Eye()
        private val turn = FloatArray(9)
        private var aim = AT_REST
        private var mirrored = AT_REST * SUN_SHARE
        private val sun = Spring(60f, aim)
        private val glint = Spring(120f, mirrored)
        private var leaning = Offset.Zero
        private val lean = Spring(90f, leaning)
        private var width = 0
        private var height = 0
        private var seen = false
        private var waiting = false
        private var before = 0L

        private val saving = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                when (intent.action) {
                    // The next thing in sight is the lock screen, so that is what already has to be there.
                    Intent.ACTION_SCREEN_OFF -> turn(onLock = isFor(WallpaperManager.FLAG_LOCK), atOnce = true)
                    Intent.ACTION_SCREEN_ON -> {
                        turn(onLock = lockInSight(), atOnce = true)
                        watch()
                    }
                    Intent.ACTION_USER_PRESENT -> turn(onLock = lockInSight(), atOnce = false)
                    else -> if (seen) listen()
                }
            }
        }

        override fun onCreate(holder: SurfaceHolder) {
            super.onCreate(holder)
            prefs.registerOnSharedPreferenceChangeListener(this)
            photos.forEach { it.registerOnSharedPreferenceChangeListener(this) }
            develop()
            ContextCompat.registerReceiver(
                this@LightWallpaper, saving,
                IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED).apply {
                    addAction(Intent.ACTION_SCREEN_OFF)
                    addAction(Intent.ACTION_SCREEN_ON)
                    addAction(Intent.ACTION_USER_PRESENT)
                },
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }

        override fun onDestroy() {
            quiet()
            prefs.unregisterOnSharedPreferenceChangeListener(this)
            photos.forEach { it.unregisterOnSharedPreferenceChangeListener(this) }
            unregisterReceiver(saving)
            super.onDestroy()
        }

        override fun onVisibilityChanged(visible: Boolean) {
            seen = visible
            if (visible) {
                // Whoever picks up the phone again may hold it in another way.
                eye = Eye()
                night = Night.read(nights)
                time()
                develop()
                turn(onLock = lockInSight(), atOnce = true)
                listen()
                draw()
                watch()
            } else {
                quiet()
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            this.width = width
            this.height = height
            draw()
        }

        override fun onSurfaceRedrawNeeded(holder: SurfaceHolder) = draw()

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            width = 0
            quiet()
        }

        private fun quiet() {
            sensors.unregisterListener(this)
            Choreographer.getInstance().removeFrameCallback(this)
            clock.removeCallbacksAndMessages(null)
            waiting = false
            veil = if (locked) 1f else 0f
        }

        /** Whether the system has this wallpaper on the screen of [flag]. */
        private fun isFor(flag: Int): Boolean {
            if (isPreview) return flag == WallpaperManager.FLAG_SYSTEM
            if (wallpaperFlags and flag != 0) return true
            // A lock screen without a wallpaper of its own shows the one of the home screen.
            return flag == WallpaperManager.FLAG_LOCK && runCatching { wallpapers.getWallpaperId(flag) < 0 }.getOrDefault(false)
        }

        private fun lockInSight() = onLock(isFor(WallpaperManager.FLAG_SYSTEM), isFor(WallpaperManager.FLAG_LOCK), guard.isKeyguardLocked)

        /** Goes to the picture of the lock screen or back to that of the home screen, [atOnce] or softly. */
        private fun turn(onLock: Boolean, atOnce: Boolean) {
            val new = onLock != locked
            locked = onLock
            if (atOnce || !seen || !lively()) {
                val goal = if (locked) 1f else 0f
                if (veil == goal && !new) return
                veil = goal
                draw()
            } else if (new) {
                move()
            }
        }

        /** Android does not tell an app when the lock goes, so while the lock screen is in sight this looks for itself. */
        private fun watch() {
            clock.removeCallbacksAndMessages(null)
            if (!seen || !locked || home === lock) return
            clock.postDelayed({
                turn(onLock = lockInSight(), atOnce = false)
                watch()
            }, OFTEN)
        }

        private fun lively() = Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f

        override fun onCommand(action: String?, x: Int, y: Int, z: Int, extras: Bundle?, resultRequested: Boolean): Bundle? {
            // This comes a little earlier than anything else, on phones that send it.
            if (action == GOING_AWAY && isFor(WallpaperManager.FLAG_SYSTEM)) turn(onLock = false, atOnce = false)
            return super.onCommand(action, x, y, z, extras, resultRequested)
        }

        /** The light of this moment. */
        private fun time() {
            looked = System.currentTimeMillis()
            sky = Sky.now()
            tone = if (isPreview) Tone() else night.tone(looked, TimeZone.getDefault())
        }

        private fun listen() {
            sensors.unregisterListener(this)
            time()
            val sensor = sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            if (sensor != null && lively() && (look.inPowerSave || !power.isPowerSaveMode)) {
                sensors.registerListener(this, sensor, THIRTY_TIMES_A_SECOND)
            } else {
                aim = AT_REST
                mirrored = AT_REST * SUN_SHARE
                leaning = Offset.Zero
                move()
            }
        }

        override fun onSensorChanged(event: SensorEvent) {
            val now = System.currentTimeMillis()
            if (now - looked > EVERY_MINUTE) {
                val old = tone
                time()
                if (tone != old) move()
            }
            SensorManager.getRotationMatrixFromVector(turn, event.values)
            val rotation = displayContext?.display?.rotation ?: Surface.ROTATION_0
            val from = seenBy(turn, sky, rotation)
            val mirror = eye.seenBy(turn, rotation)
            val to = Offset(mirror.x * look.sideways, mirror.y * look.forward) + from * SUN_SHARE
            if ((from - aim).getDistance() > STILL || (to - mirrored).getDistance() > STILL) {
                aim = from
                mirrored = to
                leaning = Backdrop.leanOf(mirror)
                move()
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

        private fun move() {
            if (waiting || !seen) return
            waiting = true
            before = 0L
            Choreographer.getInstance().postFrameCallback(this)
        }

        override fun doFrame(now: Long) {
            if (!waiting) return
            val passed = if (before == 0L) FRAME else (now - before) / 1e9f
            // A screen of 120 hertz gets every second frame: a reflection this soft looks the same, at half the work.
            if (passed < FRAME * 0.75f) {
                Choreographer.getInstance().postFrameCallback(this)
                return
            }
            before = now
            val a = sun.step(aim, passed.coerceAtMost(0.1f))
            val b = glint.step(mirrored, passed.coerceAtMost(0.1f))
            val d = lean.step(leaning, passed.coerceAtMost(0.1f))
            val goal = if (locked) 1f else 0f
            val step = passed.coerceAtMost(0.05f) / SOFTLY
            veil = if (veil < goal) min(goal, veil + step) else max(goal, veil - step)
            draw()
            waiting = a || b || d || veil != goal
            if (waiting) Choreographer.getInstance().postFrameCallback(this)
        }

        /** Puts the own photos under the light. Reading them takes a moment, so until then the old ones stay. */
        private fun develop() {
            val next = PhotoStore.scenes(this@LightWallpaper)
            if (next == scenes) return
            scenes = next
            thread {
                val forHome = Backdrop.of(this@LightWallpaper, next.home)
                val forLock = if (next.lock == next.home) forHome else Backdrop.of(this@LightWallpaper, next.lock)
                ContextCompat.getMainExecutor(this@LightWallpaper).execute {
                    if (scenes != next) return@execute
                    home = forHome
                    lock = forLock
                    draw()
                    watch()
                }
            }
        }

        private fun draw() {
            val surface = surfaceHolder.surface
            if (width == 0 || !surface.isValid) return
            val density = (displayContext ?: this@LightWallpaper).resources.displayMetrics.density
            val canvas = surface.lockHardwareCanvas() ?: return
            try {
                if (veil < 1f || home === lock) home.draw(canvas, width, height, density, look, sky, sun.place, glint.place, tone, lean = lean.place)
                if (veil > 0f && home !== lock) lock.draw(canvas, width, height, density, look, sky, sun.place, glint.place, tone, veil, lean.place)
            } finally {
                surface.unlockCanvasAndPost(canvas)
            }
        }

        override fun onSharedPreferenceChanged(changed: SharedPreferences, key: String?) {
            if (changed !== prefs) {
                // While someone moves the sliders in the app, the wallpaper is out of sight and waits.
                if (seen) develop()
                return
            }
            val old = look
            look = Look.from(prefs.getString("look", null))
            if (look.warmth != old.warmth) notifyColorsChanged()
            if (seen) {
                listen()
                draw()
            }
        }

        /** From these Samsung makes the colour palette for the quick panel, the settings and its own apps. */
        override fun onComputeColors() = paletteOf(look)
    }

    private companion object {
        const val FRAME = 1 / 60f

        /** Seconds from the one picture to the other. */
        const val SOFTLY = 0.22f

        /** Milliseconds between two looks at the lock. */
        const val OFTEN = 80L
        const val GOING_AWAY = "android.wallpaper.keyguardgoingaway"
    }
}

fun paletteOf(look: Look): WallpaperColors {
    fun warm(red: Int, green: Int, blue: Int) = Color.valueOf(
        red / 255f, (green / 255f * (1f - 0.09f * look.warmth)).coerceIn(0f, 1f), (blue / 255f * (1f - 0.24f * look.warmth)).coerceIn(0f, 1f),
    )
    return WallpaperColors(
        warm(0xB5, 0x80, 0x5F), warm(0xE3, 0xAE, 0x8E), warm(0x4F, 0x32, 0x26), WallpaperColors.HINT_SUPPORTS_DARK_THEME,
    )
}
