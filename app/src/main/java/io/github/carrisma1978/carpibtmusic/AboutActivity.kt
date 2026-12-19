package io.github.carrisma1978.carpibtmusic

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** Who made it, version, what it is designed for, this device, thanks and source code (as CarPi Radio and CarPi). */
class AboutActivity : Activity() {
    private lateinit var deviceText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The night logo's navy, as CarPi's and CarPi Radio's About.
        val navy = android.graphics.Color.rgb(11, 16, 32)
        window.statusBarColor = navy
        window.navigationBarColor = navy
        setContentView(ScrollView(this).apply {
            setBackgroundColor(navy)
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(48), dp(32), dp(48), dp(32))
                fun head(t: String) = addView(text(t, 18f, bold = true).apply { setPadding(0, dp(24), 0, dp(4)) })
                fun body(t: String) = text(t, 16f, dim = true).apply { setLineSpacing(0f, 1.15f) }.also { addView(it) }

                addView(LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    // The night logo, see-through, on the navy page (720 × 240: 330 × 110 dp).
                    addView(ImageView(context).apply { setImageResource(R.drawable.carpi_logo) },
                        LinearLayout.LayoutParams(dp(330), dp(110)))
                    addView(LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(dp(24), 0, 0, 0)
                        addView(text("CarPi BT Music", 28f, bold = true))
                        addView(text("Created by Adam Carr & Claude", 16f))
                        addView(text("Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})  ·  " +
                                "built ${BuildConfig.BUILD_DATE}", 16f, dim = true))
                    })
                })

                head("Designed for")
                body("Raspberry Pi 4 running LineageOS 24 (Android 17), 1024 × 600 touch screen\n" +
                    "Music from a phone over Bluetooth (A2DP sink, with AVRCP for track info and controls)\n" +
                    "Works alongside CarPi (steering-wheel buttons) and CarPi Radio")

                head("This device")
                deviceText = body("")

                head("Thank you")
                body("Material Design icons by Google (Apache-2.0), for the player buttons")

                head("Licence")
                body("CarPi BT Music is free software under the GNU GPL version 3.0. " +
                    "It comes with ABSOLUTELY NO WARRANTY.\n" +
                    "Source code: github.com/CARRisma1978/CarPi-BT-Music")
            }, android.view.ViewGroup.LayoutParams(-1, -2))
        })
    }

    override fun onResume() {
        super.onResume()
        fun granted(p: String) = checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
        deviceText.text = "${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} " +
            "(API ${Build.VERSION.SDK_INT})\n" +
            "Phone: ${BtMusic.phoneName?.let { "$it, connected" } ?: "not connected"}\n" +
            "Nearby devices: ${if (granted(Manifest.permission.BLUETOOTH_CONNECT)) "allowed" else "not allowed"}  ·  " +
            "Spectrum analyser: ${if (granted(Manifest.permission.RECORD_AUDIO)) "allowed" else "not allowed"}"
    }

    private fun text(s: String, size: Float, bold: Boolean = false, dim: Boolean = false) = TextView(this).apply {
        text = s
        setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
        setTextColor(getColor(if (dim) R.color.text_dim else R.color.text))
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun dp(v: Int) = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics
    ).toInt()
}
