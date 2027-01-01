package io.github.jeroenzzx.luxaeris

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.core.graphics.drawable.toBitmap
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.Signature
import java.util.zip.ZipInputStream
import javax.security.auth.x500.X500Principal
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/*
 * The icons of an icon pack are fixed pictures inside an app. So to show colours of your choice, this app makes a second,
 * small app on the phone, with only pictures in it: an icon for each app that is there. It is signed with a key that
 * never leaves the phone, and Android asks before it installs it.
 */

internal const val PACK = "io.github.jeroenzzx.luxaeris.icons"

/** What tools/pack.py made room for. */
private const val PLACES = 800
private const val CALENDARS = 3
private const val VERSION = 0x5A17C0DE

/** How far the pack is. */
internal sealed interface Making {
    data object Idle : Making
    data class Drawing(val done: Int, val all: Int) : Making
    data object Asking : Making
    data object Done : Making
    /** [old] when a pack with another key is in the way. */
    data class Failed(val old: Boolean = false) : Making
}

/** Makes the pack and has Android install it. One at a time, also when the screen is turned or closed meanwhile. */
internal object PackMaker {
    var state by mutableStateOf<Making>(Making.Idle)
        private set

    /** The question from Android may have been swiped away without an answer, so while it asks a new pack can be made. */
    val busy get() = state is Making.Drawing

    /** The attempt that counts. An earlier one may still end after it. */
    private var current = -1

    fun settled() {
        if (state is Making.Done || state is Making.Failed) state = Making.Idle
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    fun make(context: Context, tint: Tint, apps: List<Installed>, onDone: () -> Unit) {
        if (busy) return
        state = Making.Drawing(0, apps.size)
        scope.launch { work(context, tint, apps, onDone) }
    }

    private suspend fun work(context: Context, tint: Tint, apps: List<Installed>, onDone: () -> Unit) {
        try {
            val apk = withContext(Dispatchers.Default) { context.pack(tint, apps) { state = Making.Drawing(it, apps.size) } }
            state = Making.Asking
            withContext(Dispatchers.IO) { context.install(apk, onDone) }
        } catch (e: CancellationException) {
            state = Making.Idle
            throw e
        } catch (e: Exception) {
            Log.w("Luxaeris", "No icon pack", e)
            state = Making.Failed()
        }
    }

    private fun Context.install(apk: ByteArray, onDone: () -> Unit) {
        val installer = packageManager.packageInstaller
        // What was left behind by an attempt that never ended.
        current = -1
        installer.mySessions.forEach { runCatching { installer.abandonSession(it.sessionId) } }
        val about = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(PACK)
            setSize(apk.size.toLong())
        }
        val id = installer.createSession(about)
        current = id
        val app = applicationContext
        val answer = "$packageName.PACK"
        val listener = object : BroadcastReceiver() {
            fun ended(how: Making) {
                if (id == current) state = how
            }

            override fun onReceive(context: Context, intent: Intent) {
                if (intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1) != id) return
                when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
                    PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                        val question = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                        runCatching { app.startActivity(question!!.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure { installer.abandonSession(id) }
                        return
                    }
                    PackageInstaller.STATUS_SUCCESS -> {
                        onDone()
                        ended(Making.Done)
                    }
                    PackageInstaller.STATUS_FAILURE_ABORTED -> ended(Making.Idle)
                    else -> {
                        Log.w("Luxaeris", "Not installed: $status ${intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)}")
                        ended(Making.Failed(status == PackageInstaller.STATUS_FAILURE_CONFLICT || status == PackageInstaller.STATUS_FAILURE_INCOMPATIBLE))
                    }
                }
                app.unregisterReceiver(this)
            }
        }
        ContextCompat.registerReceiver(app, listener, IntentFilter(answer), ContextCompat.RECEIVER_NOT_EXPORTED)
        try {
            installer.openSession(id).use { session ->
                session.openWrite("pack", 0, apk.size.toLong()).use {
                    it.write(apk)
                    session.fsync(it)
                }
                // Android adds the outcome, so it has to be one that can be changed. It only goes to this app.
                val back = PendingIntent.getBroadcast(app, id, Intent(answer).setPackage(packageName), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
                session.commit(back.intentSender)
            }
        } catch (e: Exception) {
            app.unregisterReceiver(listener)
            runCatching { installer.abandonSession(id) }
            throw e
        }
    }
}

/** The whole pack as an app, signed. */
private suspend fun Context.pack(tint: Tint, apps: List<Installed>, onProgress: (Int) -> Unit): ByteArray {
    val context = currentCoroutineContext()
    val some = apps.take(PLACES)
    // An app for which the day changes on its icon has 31 of them.
    val days = some.filter { it.days != null }.take(CALENDARS)
    val lines = glyphs(buildSet {
        add("own_luxaeris")
        some.forEach { add(it.glyph!!) }
        days.forEach { app -> (1..31).forEach { add(app.days + it) } }
    })
    val files = LinkedHashMap<String, ByteArray>()
    assets.open("pack.apk").use { from ->
        ZipInputStream(from).let { zip -> generateSequence { zip.nextEntry }.forEach { files[it.name] = zip.readBytes() } }
    }
    fun put(name: String, picture: ByteArray) {
        files["res/drawable-nodpi-v4/$name.png"] = picture
    }
    put("fold_back", icon(null).webp())
    put("pack", icon(lines["own_luxaeris"], tint, RAINBOW).webp())
    val items = some.mapIndexedNotNull { index, app ->
        context.ensureActive()
        val colours = coloursOf(app.component)
        val name = "fold_%03d".format(java.util.Locale.ROOT, index)
        put(name, icon(lines[app.glyph] ?: return@mapIndexedNotNull null, tint, colours).webp())
        val which = days.indexOf(app)
        if (which >= 0) (1..31).forEach { day -> put("fold_day${which}_$day", icon(lines[app.days + day], tint, colours).webp()) }
        onProgress(index + 1)
        app to name
    }
    fun component(app: Installed) = "component" to "ComponentInfo{${app.component}}"
    val filter = listOf(Element("iconback", "img1" to "fold_back"), Element("scale", "factor" to "0.62")) +
        days.mapIndexed { which, app -> Element("calendar", component(app), "prefix" to "fold_day${which}_") } +
        items.map { (app, name) -> Element("item", component(app), "drawable" to name) }
    val list = listOf(Element("category", "title" to "Luxaeris")) + items.map { (_, name) -> Element("item", "drawable" to name) }
    // Some launchers look in the resources, others in the assets.
    mapOf("appfilter" to filter, "drawable" to list).forEach { (name, elements) ->
        files["res/xml/$name.xml"] = binaryXml(elements)
        files["assets/$name.xml"] = plainXml(elements).toByteArray()
    }
    files["AndroidManifest.xml"] = files.getValue("AndroidManifest.xml").dated((System.currentTimeMillis() / 60_000).toInt())
    val key = packKey()
    return signed(archive(files), key.certificate.encoded, key.certificate.publicKey.encoded) { about ->
        Signature.getInstance("SHA256withECDSA").run {
            initSign(key.privateKey)
            update(about)
            sign()
        }
    }
}

/** The manifest with [version] as its number, in place of the one from tools/pack.py. */
internal fun ByteArray.dated(version: Int): ByteArray = copyOf().also { copy ->
    val numbers = ByteBuffer.wrap(copy).order(ByteOrder.LITTLE_ENDIAN)
    numbers.putInt((0..copy.size - 4 step 4).single { numbers.getInt(it) == VERSION }, version)
}

internal fun plainXml(elements: List<Element>) = buildString {
    fun safe(text: String) = text.replace("&", "&amp;").replace("<", "&lt;").replace("\"", "&quot;")
    append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<resources>\n")
    elements.forEach { element -> append("<${element.name}${element.attributes.joinToString("") { (name, value) -> " $name=\"${safe(value)}\"" }} />\n") }
    append("</resources>\n")
}

private val RAINBOW = AppColours(listOf(0xFFE8503A, 0xFFF0B030, 0xFF35A870, 0xFF3F7FE8).map { it.toInt() }, 0xFFE8503A.toInt())

/** The key for the pack. Android keeps it, and it cannot be taken out. */
private fun packKey(): KeyStore.PrivateKeyEntry {
    val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    if (!store.containsAlias("pack")) {
        KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, "AndroidKeyStore").run {
            initialize(
                KeyGenParameterSpec.Builder("pack", KeyProperties.PURPOSE_SIGN).setDigests(KeyProperties.DIGEST_SHA256)
                    .setCertificateSubject(X500Principal("CN=Luxaeris icons")).build(),
            )
            generateKeyPair()
        }
    }
    return KeyStore.PrivateKeyEntry(store.getKey("pack", null) as PrivateKey, store.getCertificateChain("pack"))
}

/** The colours in the own icon of the app behind [component]. */
internal fun Context.coloursOf(component: String): AppColours {
    val info = runCatching { packageManager.getActivityInfo(ComponentName.unflattenFromString(component)!!, PackageManager.ComponentInfoFlags.of(0)) }.getOrNull()
    val picture = runCatching { info?.let(::ownIcon)?.toBitmap(96, 96) }.getOrNull() ?: return coloursOf(IntArray(0))
    return coloursOf(IntArray(96 * 96).also { picture.getPixels(it, 0, 96, 0, 0, 96, 96) })
}

/** Straight from the app itself: a phone with a theme on it may answer with the icon from that theme. */
private fun Context.ownIcon(info: ActivityInfo): Drawable? =
    runCatching { packageManager.getResourcesForApplication(info.applicationInfo).getDrawable(info.iconResource, null) }.getOrNull()
        ?: info.loadIcon(packageManager)
