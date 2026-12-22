package vn.thanhbom.voice

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var bgBtn: Button
    private lateinit var statusTv: TextView
    private lateinit var accBtn: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val d = resources.displayMetrics.density
        val scroll = ScrollView(this).apply { setBackgroundColor(Color.parseColor("#0F172A")) }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding((24 * d).toInt(), (36 * d).toInt(), (24 * d).toInt(), (28 * d).toInt())
        }

        val title = TextView(this).apply {
            text = "Trợ lý giọng nói MiPad 4 Plus"
            textSize = 24f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }

        val subtitle = TextView(this).apply {
            text = "Chế độ chạy nền liên tục · Điều khiển thông minh mọi ứng dụng"
            textSize = 13f
            setTextColor(Color.parseColor("#94A3B8"))
            gravity = Gravity.CENTER
            setPadding(0, (6 * d).toInt(), 0, (24 * d).toInt())
        }

        bgBtn = Button(this).apply {
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#2563EB"))
                setStroke((3 * d).toInt(), Color.parseColor("#60A5FA"))
            }
            val size = (164 * d).toInt()
            layoutParams = LinearLayout.LayoutParams(size, size).apply { bottomMargin = (20 * d).toInt() }
            setOnClickListener { toggleBackgroundService() }
        }

        statusTv = TextView(this).apply {
            text = VoiceForegroundService.lastStatus
            textSize = 14f
            setTextColor(Color.parseColor("#E2E8F0"))
            gravity = Gravity.CENTER
            setPadding((16 * d).toInt(), (14 * d).toInt(), (16 * d).toInt(), (14 * d).toInt())
            background = GradientDrawable().apply {
                cornerRadius = 14 * d
                setColor(Color.parseColor("#1E293B"))
            }
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = (16 * d).toInt() }
        }

        accBtn = Button(this).apply {
            isAllCaps = false
            textSize = 14f
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                cornerRadius = 10 * d
                setColor(Color.parseColor("#334155"))
            }
            layoutParams = LinearLayout.LayoutParams(-1, (46 * d).toInt()).apply { bottomMargin = (18 * d).toInt() }
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }

        val guideTv = TextView(this).apply {
            text = "DANH SÁCH CÂU LỆNH (CHẠY NỀN TRÊN MỌI APP):\n\n" +
                    "1. Điều khiển thông minh mọi ứng dụng:\n" +
                    "• \"Bấm [tên nút/chữ]\" (vd: Bấm Đăng ký, Bấm Bỏ qua)\n" +
                    "• \"Nhập [nội dung]\" (gõ vào ô đang chọn)\n" +
                    "• \"Cuộn xuống\" / \"Cuộn lên\" / \"Vuốt trái\" / \"Vuốt phải\"\n\n" +
                    "2. Mở ứng dụng & tìm kiếm:\n" +
                    "• \"Mở YouTube\" / \"Mở [tên app bất kỳ]\"\n" +
                    "• \"Tìm [từ khóa] trên YouTube\" / \"Mở bài [tên]\"\n" +
                    "• \"Tìm Google [từ khóa]\"\n\n" +
                    "3. Media & âm lượng:\n" +
                    "• \"Tạm dừng\" / \"Tiếp tục\" / \"Bài tiếp\" / \"Bài trước\"\n" +
                    "• \"Tăng âm lượng\" / \"Giảm âm lượng\" / \"Tắt tiếng\" / \"Bật tiếng\"\n\n" +
                    "4. Điều hướng & hệ thống:\n" +
                    "• \"Đóng app\" / \"Về màn hình chính\" / \"Quay lại\"\n" +
                    "• \"Đổi app\" / \"Đổi app trước\" / \"Đa nhiệm\"\n" +
                    "• \"Mở thông báo\" / \"Cài đặt nhanh\"\n" +
                    "• \"Chụp màn hình\" / \"Khóa màn hình\"\n\n" +
                    "5. Tiện ích nhanh:\n" +
                    "• \"Mở Wi-Fi\" / \"Mở Bluetooth\" / \"Mở Cài đặt\"\n" +
                    "• \"Hẹn giờ [số] phút\""
            textSize = 13f
            setTextColor(Color.parseColor("#CBD5E1"))
            setPadding((16 * d).toInt(), (14 * d).toInt(), (16 * d).toInt(), (14 * d).toInt())
            background = GradientDrawable().apply {
                cornerRadius = 14 * d
                setColor(Color.parseColor("#1E293B"))
            }
            setLineSpacing(5f, 1.15f)
            layoutParams = LinearLayout.LayoutParams(-1, -2)
        }

        root.addView(title)
        root.addView(subtitle)
        root.addView(bgBtn)
        root.addView(statusTv)
        root.addView(accBtn)
        root.addView(guideTv)
        scroll.addView(root)
        setContentView(scroll)

        VoiceForegroundService.onStatusUpdate = { statusTv.text = it }
    }

    override fun onResume() {
        super.onResume()
        refreshUi()
    }

    private fun refreshUi() {
        val running = VoiceForegroundService.isRunning
        bgBtn.text = if (running) "ĐANG CHẠY NỀN\n(Bấm để tắt)" else "BẬT\nCHẠY NỀN"
        (bgBtn.background as? GradientDrawable)?.setColor(
            Color.parseColor(if (running) "#DC2626" else "#2563EB")
        )
        val enabled = VoiceAccessibilityService.isEnabled()
        accBtn.text = if (enabled) "✓ Đã bật quyền Trợ năng (Đóng / Đổi app sẵn sàng)" else "Bật quyền Trợ năng (Đóng / Đổi app)"
        (accBtn.background as? GradientDrawable)?.setColor(
            Color.parseColor(if (enabled) "#166534" else "#334155")
        )
        statusTv.text = VoiceForegroundService.lastStatus
    }

    private fun toggleBackgroundService() {
        val perms = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        val missing = perms.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, missing.toTypedArray(), 100)
            return
        }

        val svc = Intent(this, VoiceForegroundService::class.java)
        if (VoiceForegroundService.isRunning) {
            stopService(svc)
        } else {
            ContextCompat.startForegroundService(this, svc)
        }
        bgBtn.postDelayed({ refreshUi() }, 200)
    }

    override fun onDestroy() {
        VoiceForegroundService.onStatusUpdate = null
        super.onDestroy()
    }
}
