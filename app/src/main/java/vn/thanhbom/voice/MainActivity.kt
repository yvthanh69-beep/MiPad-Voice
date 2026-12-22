package vn.thanhbom.voice

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private var speechRecognizer: SpeechRecognizer? = null
    private lateinit var handler: VoiceCommandHandler
    private lateinit var statusTv: TextView
    private lateinit var heardTv: TextView
    private lateinit var accBtn: Button
    private lateinit var micBtn: Button
    private var isListening = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handler = VoiceCommandHandler(this)

        val d = resources.displayMetrics.density
        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#0F172A"))
        }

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
            text = "Siêu nhẹ · Không cần Root · Nhận diện tiếng Việt"
            textSize = 13f
            setTextColor(Color.parseColor("#94A3B8"))
            gravity = Gravity.CENTER
            setPadding(0, (6 * d).toInt(), 0, (24 * d).toInt())
        }

        micBtn = Button(this).apply {
            text = "BẤM ĐỂ NÓI"
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#2563EB"))
                setStroke((3 * d).toInt(), Color.parseColor("#60A5FA"))
            }
            val size = (156 * d).toInt()
            layoutParams = LinearLayout.LayoutParams(size, size).apply {
                bottomMargin = (20 * d).toInt()
            }
            setOnClickListener { toggleListening() }
        }

        statusTv = TextView(this).apply {
            text = "Sẵn sàng lắng nghe"
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#38BDF8"))
            gravity = Gravity.CENTER
        }

        heardTv = TextView(this).apply {
            text = "Chưa có câu lệnh nào"
            textSize = 14f
            setTextColor(Color.parseColor("#E2E8F0"))
            gravity = Gravity.CENTER
            setPadding((16 * d).toInt(), (14 * d).toInt(), (16 * d).toInt(), (14 * d).toInt())
            background = GradientDrawable().apply {
                cornerRadius = 14 * d
                setColor(Color.parseColor("#1E293B"))
            }
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = (14 * d).toInt()
                bottomMargin = (16 * d).toInt()
            }
        }

        accBtn = Button(this).apply {
            text = "Bật quyền Trợ năng (Đóng / Đổi app)"
            isAllCaps = false
            textSize = 14f
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                cornerRadius = 10 * d
                setColor(Color.parseColor("#334155"))
            }
            layoutParams = LinearLayout.LayoutParams(-1, (46 * d).toInt()).apply {
                bottomMargin = (18 * d).toInt()
            }
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }

        val guideTv = TextView(this).apply {
            text = "CÁC CÂU LỆNH HỖ TRỢ:\n" +
                    "• \"Mở YouTube\"\n" +
                    "• \"Tìm [từ khóa] trên YouTube\" / \"Mở bài [tên]\"\n" +
                    "• \"Mở [tên app bất kỳ]\" (Chrome, Cài đặt, Maps...)\n" +
                    "• \"Tăng âm lượng\" / \"Giảm âm lượng\" / \"Tắt tiếng\"\n" +
                    "• \"Tìm Google [từ khóa]\"\n" +
                    "• \"Đóng app\" / \"Về màn hình chính\" / \"Quay lại\"\n" +
                    "• \"Đổi app\" / \"Mở đa nhiệm\""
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
        root.addView(micBtn)
        root.addView(statusTv)
        root.addView(heardTv)
        root.addView(accBtn)
        root.addView(guideTv)
        scroll.addView(root)
        setContentView(scroll)

        initRecognizer()
    }

    override fun onResume() {
        super.onResume()
        val enabled = VoiceAccessibilityService.isEnabled()
        accBtn.text = if (enabled) "✓ Đã bật quyền Trợ năng (Đóng / Đổi app sẵn sàng)" else "Bật quyền Trợ năng (Đóng / Đổi app)"
        (accBtn.background as? GradientDrawable)?.setColor(
            Color.parseColor(if (enabled) "#166534" else "#334155")
        )
    }

    private fun initRecognizer() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            statusTv.text = "Thiết bị chưa có dịch vụ nhận diện giọng nói (Google)"
            return
        }
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isListening = true
                    statusTv.text = "Đang nghe..."
                    micBtn.text = "ĐANG NGHE..."
                    (micBtn.background as? GradientDrawable)?.setColor(Color.parseColor("#DC2626"))
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    isListening = false
                    statusTv.text = "Đang xử lý..."
                    micBtn.text = "BẤM ĐỂ NÓI"
                    (micBtn.background as? GradientDrawable)?.setColor(Color.parseColor("#2563EB"))
                }

                override fun onError(error: Int) {
                    isListening = false
                    micBtn.text = "BẤM ĐỂ NÓI"
                    (micBtn.background as? GradientDrawable)?.setColor(Color.parseColor("#2563EB"))
                    statusTv.text = "Không nghe rõ, hãy bấm thử lại (mã $error)"
                }

                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val best = matches?.firstOrNull().orEmpty()
                    if (best.isNotEmpty()) {
                        val reply = handler.handle(best)
                        heardTv.text = "Bạn nói: \"$best\"\n→ $reply"
                        statusTv.text = "Sẵn sàng lắng nghe"
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (!partial.isNullOrEmpty()) {
                        heardTv.text = "Đang nghe: $partial"
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }
    }

    private fun toggleListening() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 100)
            return
        }
        if (isListening) {
            speechRecognizer?.stopListening()
            isListening = false
            micBtn.text = "BẤM ĐỂ NÓI"
            (micBtn.background as? GradientDrawable)?.setColor(Color.parseColor("#2563EB"))
            return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        speechRecognizer?.startListening(intent)
    }

    override fun onDestroy() {
        super.onDestroy()
        speechRecognizer?.destroy()
    }
}
