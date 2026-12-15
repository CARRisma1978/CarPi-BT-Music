package io.github.carrisma1978.carpibtmusic

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadata
import android.media.browse.MediaBrowser
import android.media.session.MediaController
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import kotlin.concurrent.thread

/**
 * Bluetooth music from the phone. The Pi acts as an A2DP sink (it receives the music) with an
 * AVRCP controller (track info and controls); both are part of Android's Bluetooth app, which
 * also publishes them as a media browser service. This object reads and drives that service,
 * and watches which phone is connected on the A2DP sink profile.
 */
object BtMusic {
    const val TAG = "CarPiBtMusic"
    private const val BT_PACKAGE = "com.android.bluetooth"
    /** BluetoothProfile.A2DP_SINK (a system API constant). */
    private const val A2DP_SINK = 11
    private const val ACTION_SINK_STATE = "android.bluetooth.a2dp-sink.profile.action.CONNECTION_STATE_CHANGED"

    data class Track(val title: String, val artist: String, val album: String, val durationMs: Long, val art: Bitmap?)

    private val main = Handler(Looper.getMainLooper())
    private var app: Context? = null
    private var browser: MediaBrowser? = null
    private var controller: MediaController? = null
    private var sinkProxy: BluetoothProfile? = null

    var phone: BluetoothDevice? = null; private set
    var phoneName: String? = null; private set
    var track: Track? = null; private set
    var state: PlaybackState? = null; private set

    private val listeners = mutableSetOf<() -> Unit>()
    fun addListener(l: () -> Unit) { listeners += l }
    fun removeListener(l: () -> Unit) { listeners -= l }
    private fun changed() = main.post { listeners.toList().forEach { it() } }

    val playing get() = state?.state == PlaybackState.STATE_PLAYING

    /** Where the track is now, in ms (extrapolated while playing). */
    fun positionMs(): Long {
        val s = state ?: return 0
        var p = s.position
        if (s.state == PlaybackState.STATE_PLAYING && s.lastPositionUpdateTime > 0) {
            p += ((SystemClock.elapsedRealtime() - s.lastPositionUpdateTime) * s.playbackSpeed).toLong()
        }
        val d = track?.durationMs ?: 0
        return if (d > 0) p.coerceIn(0, d) else p.coerceAtLeast(0)
    }

    fun start(context: Context) {
        if (app != null) return
        val ctx = context.applicationContext
        app = ctx
        thread(name = "CarPiBtMusic-setup") {
            if (ctx.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                val ok = Root.run("pm grant ${ctx.packageName} ${Manifest.permission.BLUETOOTH_CONNECT}")
                Log.i(TAG, "granted BLUETOOTH_CONNECT with root: $ok")
            }
            main.post { watchPhone(ctx); connectBrowser(ctx) }
        }
    }

    // ----- which phone is connected (A2DP sink profile) -----
    @SuppressLint("MissingPermission")
    private fun watchPhone(ctx: Context) {
        val adapter = ctx.getSystemService(BluetoothManager::class.java)?.adapter ?: return
        adapter.getProfileProxy(ctx, object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                sinkProxy = proxy
                refreshPhone()
            }
            override fun onServiceDisconnected(profile: Int) { sinkProxy = null; refreshPhone() }
        }, A2DP_SINK)
        ctx.registerReceiver(object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                refreshPhone()
                // A newly connected phone: (re)connect to the media session too.
                if (controller == null) main.postDelayed({ connectBrowser(c) }, 1500)
            }
        }, IntentFilter(ACTION_SINK_STATE), Context.RECEIVER_EXPORTED)
    }

    @SuppressLint("MissingPermission")
    private fun refreshPhone() {
        val d = try { sinkProxy?.connectedDevices?.firstOrNull() } catch (e: SecurityException) { null }
        phone = d
        phoneName = d?.let { try { it.alias ?: it.name } catch (e: SecurityException) { null } ?: "Phone" }
        if (d == null) { track = null; state = null }
        changed()
    }

    /** Connect / disconnect the music link from the Pi. Returns false if Android refuses. */
    fun setConnected(dev: BluetoothDevice, connect: Boolean): Boolean {
        val p = sinkProxy ?: return false
        return try {
            val m = p.javaClass.getMethod(if (connect) "connect" else "disconnect", BluetoothDevice::class.java)
            (m.invoke(p, dev) as? Boolean) ?: true
        } catch (e: Exception) {
            Log.w(TAG, "${if (connect) "connect" else "disconnect"} refused: ${e.cause?.message ?: e.message}")
            false
        }
    }

    /** Bonded devices, for "Connect" when no phone is connected. */
    @SuppressLint("MissingPermission")
    fun bondedPhones(ctx: Context): List<BluetoothDevice> = try {
        ctx.getSystemService(BluetoothManager::class.java)?.adapter?.bondedDevices?.toList().orEmpty()
    } catch (e: SecurityException) { emptyList() }

    // ----- track info and controls (the Bluetooth app's media browser) -----
    private fun connectBrowser(ctx: Context) {
        if (browser?.isConnected == true) return
        val svc = ctx.packageManager.queryIntentServices(
            Intent("android.media.browse.MediaBrowserService").setPackage(BT_PACKAGE), 0
        ).firstOrNull()?.serviceInfo
        if (svc == null) { Log.w(TAG, "no media browser in $BT_PACKAGE"); return }
        Log.i(TAG, "media browser: ${svc.name}")
        browser?.disconnect()
        val b = MediaBrowser(ctx, ComponentName(svc.packageName, svc.name), object : MediaBrowser.ConnectionCallback() {
            override fun onConnected() {
                val c = MediaController(ctx, browser!!.sessionToken)
                controller?.unregisterCallback(controllerCallback)
                controller = c
                c.registerCallback(controllerCallback, main)
                state = c.playbackState
                setTrack(ctx, c.metadata)
                changed()
            }
            override fun onConnectionSuspended() { controller = null; changed() }
            override fun onConnectionFailed() { Log.w(TAG, "media browser connection failed"); controller = null }
        }, null)
        browser = b
        b.connect()
    }

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(s: PlaybackState?) { state = s; changed() }
        override fun onMetadataChanged(m: MediaMetadata?) { app?.let { setTrack(it, m) } }
        override fun onSessionDestroyed() { controller = null; app?.let { main.postDelayed({ connectBrowser(it) }, 2000) } }
    }

    private fun setTrack(ctx: Context, m: MediaMetadata?) {
        if (m == null) { track = null; changed(); return }
        val t = Track(
            title = m.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "",
            artist = m.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: "",
            album = m.getString(MediaMetadata.METADATA_KEY_ALBUM) ?: "",
            durationMs = m.getLong(MediaMetadata.METADATA_KEY_DURATION),
            art = m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: m.getBitmap(MediaMetadata.METADATA_KEY_ART)
                ?: m.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON),
        )
        track = t
        changed()
        if (t.art == null) {
            // Cover art over Bluetooth (AVRCP) arrives as a content:// URI.
            val uri = m.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)
                ?: m.getString(MediaMetadata.METADATA_KEY_ART_URI)
                ?: m.getString(MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI)
            if (!uri.isNullOrEmpty()) thread(name = "CarPiBtMusic-art") {
                val bmp = try {
                    ctx.contentResolver.openInputStream(Uri.parse(uri))?.use { BitmapFactory.decodeStream(it) }
                } catch (e: Exception) { Log.w(TAG, "art: ${e.message}"); null }
                if (bmp != null) main.post { if (track === t) { track = t.copy(art = bmp); changed() } }
            }
        }
    }

    fun playPause() { val tc = controller?.transportControls ?: return; if (playing) tc.pause() else tc.play() }
    fun next() { controller?.transportControls?.skipToNext() }
    fun previous() { controller?.transportControls?.skipToPrevious() }
}

/** One root command at a time (Magisk). */
object Root {
    fun run(cmd: String): Boolean = try {
        val p = ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start()
        p.inputStream.readBytes()
        p.waitFor() == 0
    } catch (e: Exception) { false }
}
