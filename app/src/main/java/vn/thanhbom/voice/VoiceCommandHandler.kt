package vn.thanhbom.voice

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat

class VoiceForegroundService : Service() {

    companion object {
        const val CHANNEL_ID = "mipad_voice_bg"
        const val NOTIF_ID = 101
        const val ACTION_STOP = "vn.thanhbom.voice.STOP"

        var isRunning = false
            private set
        var lastStatus: String = "Đang chờ..."
        var onStatusUpdate: ((String) -> Unit)? = null
    }

    private var speechRecognizer: SpeechRecognizer? = null
    private lateinit var handler: VoiceCommandHandler
    private val mainHandler = Handler(Looper.getMainLooper())
    private var lastPartialExecuted = ""
    private var lastPartialTime = 0L

    private val restartRunnable = Runnable {
        if (isRunning) startListeningInternal()
    }

    override fun onCreate() {
        super.onCreate()
        handler = VoiceCommandHandler(this)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        isRunning = true
        startForeground(NOTIF_ID, buildNotification("Đang lắng nghe lệnh Việt / Anh..."))
        initRecognizer()
        startListeningInternal()
        updateStatus("Đang chạy nền — sẵn sàng nghe lệnh")
        return START_STICKY
    }

    private fun initRecognizer() {
        mainHandler.post {
            speechRecognizer?.destroy()
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        updateStatus("Đang nghe nền...")
                    }

                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {}

                    override fun onError(error: Int) {
                        // Tự động khởi động lại lắng nghe nhanh để luôn sẵn sàng
                        scheduleRestart(if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) 600L else 250L)
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val partial = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()?.trim().orEmpty()
                        if (partial.isEmpty()) return

                        // Thực thi tức thì các lệnh ngắn/cố định (Việt + Anh) để giảm độ trễ
                        val now = System.currentTimeMillis()
                        if (partial != lastPartialExecuted && now - lastPartialTime > 1200L) {
                            val quick = tryQuickCommand(partial)
                            if (quick != null) {
                                lastPartialExecuted = partial
                                lastPartialTime = now
                                updateStatus("Nhanh: \"$partial\" → $quick")
                                speechRecognizer?.cancel()
                                scheduleRestart(350L)
                            }
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        val best = results
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()?.trim().orEmpty()
                        if (best.isNotEmpty() && best != lastPartialExecuted) {
                            val reply = handler.handle(best)
                            updateStatus("Bạn nói: \"$best\" → $reply")
                        }
                        lastPartialExecuted = ""
                        scheduleRestart(200L)
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }
        }
    }

    private fun tryQuickCommand(raw: String): String? {
        val lower = raw.lowercase()
        val quickKeywords = listOf(
            // Tiếng Việt
            "mở youtube", "mo youtube",
            "tăng âm lượng", "tang am luong",
            "giảm âm lượng", "giam am luong",
            "tắt tiếng", "tat tieng",
            "bật tiếng", "bat tieng",
            "đóng app", "dong app",
            "đổi app", "doi app",
            "quay lại", "quay lai",
            "về màn hình chính", "ve man hinh chinh",
            "tạm dừng", "tam dung",
            "tiếp tục", "tiep tuc",
            "bài tiếp", "bai tiep",
            "bài trước", "bai truoc",
            "cuộn xuống", "cuon xuong",
            "cuộn lên", "cuon len",
            // Tiếng Anh
            "open youtube",
            "volume up", "volume down",
            "mute", "unmute",
            "close app", "home", "go home",
            "switch app", "recents",
            "back", "go back",
            "pause", "play", "next", "previous",
            "scroll down", "scroll up"
        )
        return if (quickKeywords.any { lower == it }) {
            handler.handle(raw)
        } else null
    }

    private fun startListeningInternal() {
        mainHandler.post {
            try {
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN")
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                    // Rút ngắn thời gian chờ im lặng để phản hồi nhanh hơn
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 800L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 600L)
                }
                speechRecognizer?.startListening(intent)
            } catch (_: Exception) {
                scheduleRestart(500L)
            }
        }
    }

    private fun scheduleRestart(delayMs: Long) {
        mainHandler.removeCallbacks(restartRunnable)
        if (isRunning) mainHandler.postDelayed(restartRunnable, delayMs)
    }

    private fun updateStatus(text: String) {
        lastStatus = text
        mainHandler.post { onStatusUpdate?.invoke(text) }
        val nm = getSystemService(NotificationManager::class.java)
        nm?.notify(NOTIF_ID, buildNotification(text))
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "Trợ lý MiPad chạy nền",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(ch)
        }
    }

    private fun buildNotification(text: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this, 1, Intent(this, VoiceForegroundService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Trợ lý MiPad (Đang nghe nền)")
            .setContentText(text)
            .setContentIntent(openIntent)
            .addAction(0, "Tắt", stopIntent)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        isRunning = false
        mainHandler.removeCallbacks(restartRunnable)
        speechRecognizer?.destroy()
        speechRecognizer = null
        onStatusUpdate?.invoke("Đã dừng chạy nền")
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
