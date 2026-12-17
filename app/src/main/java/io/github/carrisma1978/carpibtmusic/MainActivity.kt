package io.github.carrisma1978.carpibtmusic

import android.app.Activity
import android.app.AlertDialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast

/**
 * Layout A: album art on the left; title, artist, album, progress and big controls on the
 * right; the connected phone and Connect / Disconnect in a bar along the top.
 * Built in code, sized for the 1024 x 600 screen at density 160 (1 dp = 1 px).
 */
class MainActivity : Activity() {
    private lateinit var phoneText: TextView
    private lateinit var linkButton: Button
    private lateinit var art: ImageView
    private lateinit var title: TextView
    private lateinit var artist: TextView
    private lateinit var album: TextView
    private lateinit var progress: ProgressBar
    private lateinit var posText: TextView
    private lateinit var durText: TextView
    private lateinit var playButton: ImageView
    private lateinit var spectrum: SpectrumView
    private val ART = 4
    private var viewMode = 0
    private val main = Handler(Looper.getMainLooper())
    private val refresh: () -> Unit = { update() }
    private val ticker = object : Runnable {
        override fun run() { updateProgress(); main.postDelayed(this, 500) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        viewMode = getSharedPreferences("carpibtmusic", MODE_PRIVATE).getInt("viewMode", 0)
        setContentView(buildLayout())
        BtMusic.start(this)
        // Android's own pop-ups: "Nearby devices" (which phone is connected) and the microphone
        // permission, which the spectrum analyser needs to read what is playing (not the mic).
        val missing = listOf(android.Manifest.permission.BLUETOOTH_CONNECT, android.Manifest.permission.RECORD_AUDIO)
            .filter { checkSelfPermission(it) != android.content.pm.PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) requestPermissions(missing.toTypedArray(), 1)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        if (BtMusic.hasPermission(this)) BtMusic.permissionGranted()
        else toast("Without \"Nearby devices\" the phone's name can't be shown")
        startAnalyser()
    }

    override fun onResume() {
        super.onResume()
        BtMusic.addListener(refresh)
        update()
        main.post(ticker)
        startAnalyser()
    }

    override fun onPause() {
        spectrum.stopCapture()
        BtMusic.removeListener(refresh)
        main.removeCallbacks(ticker)
        super.onPause()
    }

    private fun buildLayout(): View = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL

        // Top bar: phone + Connect / Disconnect
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(getColor(R.color.bar))
            setPadding(dp(16), 0, dp(16), 0)
            addView(ImageView(context).apply { setImageResource(R.drawable.ic_carpi) },
                LinearLayout.LayoutParams(dp(36), dp(36)))
            phoneText = text("", 20f).apply { setPadding(dp(14), 0, 0, 0) }
            addView(phoneText, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            linkButton = Button(context).apply {
                isAllCaps = false
                textSize = 16f
                setOnClickListener { onLinkButton() }
            }
            addView(linkButton)
            addView(ImageView(context).apply {
                setImageResource(R.drawable.ic_info)
                imageTintList = ColorStateList.valueOf(getColor(R.color.text_dim))
                setPadding(dp(12), dp(12), dp(12), dp(12))
                contentDescription = "About"
                setOnClickListener { startActivity(android.content.Intent(this@MainActivity, AboutActivity::class.java)) }
            }, LinearLayout.LayoutParams(dp(56), dp(56)).apply { marginStart = dp(8) })
        }, LinearLayout.LayoutParams(MATCH_PARENT, dp(64)))

        // Art left, everything else right
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(32), dp(24), dp(32), dp(24))

            art = ImageView(context).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                clipToOutline = true
                outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
                background = GradientDrawable().apply {
                    setColor(getColor(R.color.button)); cornerRadius = dp(16).toFloat()
                }
            }
            spectrum = SpectrumView(context)
            spectrum.colour = getSharedPreferences("carpibtmusic", MODE_PRIVATE)
                .getInt("graphColour", getColor(R.color.accent))
            addView(android.widget.FrameLayout(context).apply {
                addView(spectrum, android.widget.FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
                addView(art, android.widget.FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
                setOnClickListener { nextView() }
                setOnLongClickListener { pickColour(); true }
            }, LinearLayout.LayoutParams(dp(400), dp(400)))

            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(40), 0, 0, 0)
                title = text("", 34f, bold = true)
                artist = text("", 24f)
                album = text("", 20f, dim = true)
                addView(title)
                addView(artist, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(8) })
                addView(album, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(4) })

                // Progress (Bluetooth can't seek, so it is display only)
                addView(LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    posText = text("0:00", 16f, dim = true)
                    durText = text("", 16f, dim = true)
                    progress = ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
                        max = 1000
                        progressTintList = ColorStateList.valueOf(getColor(R.color.accent))
                    }
                    addView(posText, LinearLayout.LayoutParams(dp(56), WRAP_CONTENT))
                    addView(progress, LinearLayout.LayoutParams(0, dp(12), 1f))
                    addView(durText, LinearLayout.LayoutParams(dp(56), WRAP_CONTENT).apply { marginStart = dp(8) })
                }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(36) })

                // Controls
                addView(LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                    addView(round(R.drawable.ic_previous, 88) { BtMusic.previous() })
                    playButton = round(R.drawable.ic_play, 112, accent = true) { BtMusic.playPause() }
                    addView(playButton, LinearLayout.LayoutParams(dp(112), dp(112)).apply {
                        marginStart = dp(40); marginEnd = dp(40)
                    })
                    addView(round(R.drawable.ic_next, 88) { BtMusic.next() })
                }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(32) })
            }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        }, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
    }

    private fun round(icon: Int, size: Int, accent: Boolean = false, onClick: () -> Unit) = ImageView(this).apply {
        setImageResource(icon)
        imageTintList = ColorStateList.valueOf(Color.WHITE)
        val pad = dp(size / 4)
        setPadding(pad, pad, pad, pad)
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(getColor(if (accent) R.color.accent else R.color.button))
        }
        layoutParams = LinearLayout.LayoutParams(dp(size), dp(size))
        setOnClickListener { onClick() }
    }

    private fun update() {
        val phone = BtMusic.phoneName
        phoneText.text = if (phone != null) "$phone – connected" else "No phone connected"
        linkButton.text = if (phone != null) "Disconnect" else "Connect"
        val t = BtMusic.track
        title.text = t?.title?.ifEmpty { null } ?: if (phone != null) "Nothing playing" else "Connect your phone"
        artist.text = t?.artist ?: ""
        album.text = t?.album ?: ""
        val showArt = viewMode == ART && t?.art != null
        if (showArt) art.setImageBitmap(t!!.art)
        art.visibility = if (showArt) View.VISIBLE else View.GONE
        spectrum.visibility = if (showArt) View.GONE else View.VISIBLE
        spectrum.style = if (viewMode == ART) 0 else viewMode
        playButton.setImageResource(if (BtMusic.playing) R.drawable.ic_pause else R.drawable.ic_play)
        updateProgress()
    }

    /** Tap the analyser: next style; album art joins the cycle when the phone sends some. */
    private fun nextView() {
        val count = if (BtMusic.track?.art != null) ART + 1 else ART
        viewMode = (viewMode + 1) % count
        getSharedPreferences("carpibtmusic", MODE_PRIVATE).edit().putInt("viewMode", viewMode).apply()
        update()
        spectrum.style = if (viewMode == ART) 0 else viewMode   // shows the style name briefly
    }

    /** Long-press the analyser: the same nine colours as CarPi's HW monitor. Tap one and it closes. */
    private fun pickColour() {
        val prefs = getSharedPreferences("carpibtmusic", MODE_PRIVATE)
        var dialog: AlertDialog? = null
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(16), dp(16), dp(8))
            COLOURS.forEach { c ->
                addView(View(context).apply {
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(c)
                        if (c == spectrum.colour) setStroke(dp(4), Color.WHITE)
                    }
                    setOnClickListener {
                        spectrum.colour = c
                        prefs.edit().putInt("graphColour", c).apply()
                        dialog?.dismiss()
                    }
                }, LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginStart = dp(6); marginEnd = dp(6) })
            }
        }
        dialog = AlertDialog.Builder(this)
            .setTitle("Graph colour")
            .setView(row)
            .setNegativeButton("Close", null)
            .show()
    }

    private fun startAnalyser() {
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            spectrum.startCapture()
        } else spectrum.setProblem("Allow the microphone permission")
    }

    private fun updateProgress() {
        val d = BtMusic.track?.durationMs ?: 0
        val p = BtMusic.positionMs()
        posText.text = time(p)
        durText.text = if (d > 0) time(d) else ""
        progress.progress = if (d > 0) (p * 1000 / d).toInt() else 0
    }

    private fun onLinkButton() {
        val dev = BtMusic.phone
        if (dev != null) {
            if (!BtMusic.setConnected(dev, false)) refused()
            return
        }
        val phones = BtMusic.bondedPhones(this)
        if (phones.isEmpty()) { toast("Pair the phone with the Pi in Bluetooth settings first"); return }
        val names = phones.map { try { it.alias ?: it.name ?: it.address } catch (e: SecurityException) { it.address } }
        AlertDialog.Builder(this)
            .setTitle("Connect which phone?")
            .setItems(names.toTypedArray()) { _, i -> if (!BtMusic.setConnected(phones[i], true)) refused() }
            .show()
    }

    private fun refused() = AlertDialog.Builder(this)
        .setTitle("Use the phone for this")
        .setMessage("Android doesn't let this app connect or disconnect Bluetooth music. On the phone: " +
            "Settings → Connected devices → ⚙ next to Raspberry Pi 4 → Media audio.")
        .setPositiveButton("OK", null)
        .show()

    private fun time(ms: Long): String { val s = ms / 1000; return "%d:%02d".format(s / 60, s % 60) }

    private fun text(s: String, size: Float, bold: Boolean = false, dim: Boolean = false) = TextView(this).apply {
        text = s
        setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
        setTextColor(getColor(if (dim) R.color.text_dim else R.color.text))
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    companion object {
        /** The same nine as CarPi's HW monitor bar colours. */
        val COLOURS = listOf(
            0xFFC2185B, 0xFFE53935, 0xFFFB8C00, 0xFFFFB300, 0xFF43A047,
            0xFF00897B, 0xFF1E88E5, 0xFF8E24AA, 0xFFE0E0E0,
        ).map { it.toInt() }
    }

    private fun dp(v: Int) = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics
    ).toInt()
}
