package com.taem.carbrowser

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

/** Phone-side screen: grants location (speed fallback) and explains how to enable the app in Android Auto. */
class MainActivity : AppCompatActivity() {

    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (16 * resources.displayMetrics.density).toInt()
        status = TextView(this).apply { textSize = 16f }
        val button = Button(this).apply {
            text = "อนุญาตตำแหน่ง (ใช้ตรวจความเร็วรถ)"
            setOnClickListener {
                ActivityCompat.requestPermissions(
                    this@MainActivity,
                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                    1
                )
            }
        }
        val help = TextView(this).apply {
            textSize = 15f
            text = """
                วิธีเปิดใช้บนจอรถ
                1. เปิดการตั้งค่า Android Auto บนมือถือ
                2. แตะ "เวอร์ชัน" (Version) 10 ครั้ง เพื่อเปิดโหมดนักพัฒนา
                3. เมนู ⋮ มุมขวาบน > Developer settings > เปิด "Unknown sources"
                4. ในการตั้งค่า Android Auto > Customize launcher > เปิด CarBrowser
                5. เสียบสาย/เชื่อมต่อรถ แล้วเปิด CarBrowser จากหน้าแอปบนจอรถ

                ความปลอดภัย: วิดีโอและเว็บจะถูกล็อกและหยุดเล่นอัตโนมัติเมื่อรถเคลื่อนที่
            """.trimIndent()
        }
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            addView(status)
            addView(button)
            addView(help)
        }
        setContentView(ScrollView(this).apply { addView(layout) })
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        refresh()
    }

    private fun refresh() {
        val ok = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        status.text = if (ok) "✅ อนุญาตตำแหน่งแล้ว\n" else "⚠️ ยังไม่ได้อนุญาตตำแหน่ง\n"
    }
}
