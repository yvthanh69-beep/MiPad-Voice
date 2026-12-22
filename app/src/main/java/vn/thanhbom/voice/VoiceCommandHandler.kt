package vn.thanhbom.voice

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.Settings
import android.view.KeyEvent
import java.text.Normalizer
import java.util.Locale

class VoiceCommandHandler(private val ctx: Context) {

    private var lastOpenedPackage: String? = null
    private var previousPackage: String? = null

    fun handle(rawText: String): String {
        val text = rawText.trim()
        val norm = normalize(text)
        val acc = VoiceAccessibilityService.instance

        // --- 1. Điều khiển màn hình & thao tác thông minh (Việt + Anh) ---
        if (norm.startsWith("bam ") || norm.startsWith("cham ") || norm.startsWith("nhan ") || norm.startsWith("chon ") ||
            norm.startsWith("click ") || norm.startsWith("tap ") || norm.startsWith("press ")
        ) {
            val target = text.replaceFirst(
                Regex("""^(bấm|bam|chạm|cham|nhấn|nhan|chọn|chon|click|tap|press)\s+""", RegexOption.IGNORE_CASE), ""
            ).trim()
            return if (acc != null && acc.clickByText(target)) {
                "Đã bấm \"$target\""
            } else {
                "Không tìm thấy nút \"$target\" trên màn hình (kiểm tra quyền Trợ năng)"
            }
        }

        if (norm.startsWith("nhap ") || norm.startsWith("go ") || norm.startsWith("dien ") ||
            norm.startsWith("type ") || norm.startsWith("input ")
        ) {
            val content = text.replaceFirst(
                Regex("""^(nhập|nhap|gõ|go|điền|dien|type|input)\s+""", RegexOption.IGNORE_CASE), ""
            ).trim()
            return if (acc != null && acc.typeText(content)) {
                "Đã nhập: \"$content\""
            } else {
                "Hãy chạm vào ô nhập chữ trước rồi nói lại"
            }
        }

        if (norm.contains("cuon xuong") || norm.contains("vuot xuong") || norm.contains("keo xuong") ||
            norm.contains("xuong duoi") || norm.contains("scroll down") || norm.contains("swipe down")
        ) {
            return if (acc != null && acc.scrollDown()) "Đã cuộn xuống" else "Cần bật quyền Trợ năng"
        }
        if (norm.contains("cuon len") || norm.contains("vuot len") || norm.contains("keo len") ||
            norm.contains("len tren") || norm.contains("scroll up") || norm.contains("swipe up")
        ) {
            return if (acc != null && acc.scrollUp()) "Đã cuộn lên" else "Cần bật quyền Trợ năng"
        }
        if (norm.contains("vuot trai") || norm.contains("qua phai") || norm.contains("sang phai") ||
            norm.contains("trang tiep") || norm.contains("swipe left") || norm.contains("next page")
        ) {
            return if (acc != null && acc.swipeLeft()) "Đã vuốt sang phải" else "Cần bật quyền Trợ năng"
        }
        if (norm.contains("vuot phai") || norm.contains("qua trai") || norm.contains("sang trai") ||
            norm.contains("swipe right") || norm.contains("previous page")
        ) {
            return if (acc != null && acc.swipeRight()) "Đã vuốt sang trái" else "Cần bật quyền Trợ năng"
        }

        // --- 2. Điều khiển Media (Việt + Anh) ---
        if (norm == "tam dung" || norm == "dung lai" || norm.contains("dung phat") || norm.contains("tat nhac") ||
            norm == "pause" || norm == "stop" || norm == "stop music"
        ) {
            sendMediaKey(KeyEvent.KEYCODE_MEDIA_PAUSE)
            return "Đã tạm dừng / Paused"
        }
        if (norm == "tiep tuc" || norm.contains("phat tiep") || norm.contains("choi tiep") ||
            norm == "play" || norm == "resume" || norm == "continue"
        ) {
            sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY)
            return "Đã phát tiếp / Playing"
        }
        if (norm.contains("bai tiep") || norm.contains("video tiep") || norm.contains("chuyen bai") ||
            norm == "next" || norm.contains("next song") || norm.contains("next video")
        ) {
            sendMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
            return "Đã chuyển bài tiếp theo"
        }
        if (norm.contains("bai truoc") || norm.contains("video truoc") || norm.contains("lui bai") ||
            norm == "previous" || norm.contains("previous song") || norm.contains("last song")
        ) {
            sendMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            return "Đã quay lại bài trước"
        }

        // --- 3. Âm lượng (Việt + Anh) ---
        if (norm.contains("tang am luong") || norm.contains("am luong to") || norm.contains("to len") ||
            norm.contains("volume up") || norm.contains("louder") || norm.contains("turn up")
        ) {
            adjustVolume(AudioManager.ADJUST_RAISE)
            return "Đã tăng âm lượng"
        }
        if (norm.contains("giam am luong") || norm.contains("am luong nho") || norm.contains("nho xuong") ||
            norm.contains("volume down") || norm.contains("quieter") || norm.contains("turn down")
        ) {
            adjustVolume(AudioManager.ADJUST_LOWER)
            return "Đã giảm âm lượng"
        }
        if (norm.contains("tat tieng") || norm.contains("tat am") || norm.contains("im lang") ||
            norm == "mute" || norm.contains("sound off")
        ) {
            muteVolume(true)
            return "Đã tắt tiếng / Muted"
        }
        if (norm.contains("bat tieng") || norm.contains("bat am") ||
            norm == "unmute" || norm.contains("sound on")
        ) {
            muteVolume(false)
            return "Đã bật tiếng / Unmuted"
        }

        // --- 4. Điều hướng & hệ thống (Việt + Anh) ---
        if (norm.contains("dong app") || norm.contains("dong ung dung") || norm.contains("thoat app") ||
            norm.contains("thoat ung dung") || norm.contains("man hinh chinh") || norm.contains("ve trang chu") ||
            norm.contains("ve home") || norm == "home" || norm == "go home" || norm == "close app" || norm == "exit"
        ) {
            return if (acc != null) {
                acc.goHome()
                "Đã về màn hình chính / Home"
            } else {
                ctx.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                "Đã về màn hình chính / Home"
            }
        }
        if (norm.contains("quay lai") || norm == "back" || norm == "go back") {
            return if (acc != null && acc.goBack()) "Đã quay lại / Back" else "Cần bật quyền Trợ năng"
        }
        if (norm.contains("doi app") || norm.contains("chuyen app") || norm.contains("da nhiem") ||
            norm.contains("ung dung gan day") || norm.contains("switch app") || norm == "recents" || norm == "recent apps"
        ) {
            val prev = previousPackage
            if ((norm.contains("truoc") || norm.contains("previous") || norm.contains("last")) && prev != null && launchPackage(prev)) {
                return "Đã quay lại ứng dụng trước"
            }
            return if (acc != null && acc.openRecents()) "Đã mở đa nhiệm" else "Cần bật quyền Trợ năng"
        }
        if (norm.contains("thong bao") || norm.contains("notifications") || norm == "notification") {
            return if (acc != null && acc.openNotifications()) "Đã mở thanh thông báo" else "Cần bật quyền Trợ năng"
        }
        if (norm.contains("cai dat nhanh") || norm.contains("thanh trang thai") || norm.contains("quick settings")) {
            return if (acc != null && acc.openQuickSettings()) "Đã mở cài đặt nhanh" else "Cần bật quyền Trợ năng"
        }
        if (norm.contains("chup man hinh") || norm.contains("screenshot") || norm.contains("screen shot")) {
            return if (acc != null && acc.takeScreenshot()) "Đã chụp màn hình" else "Cần Android 9+ và bật Trợ năng"
        }
        if (norm.contains("khoa man hinh") || norm.contains("tat man hinh") || norm.contains("lock screen") || norm == "lock") {
            return if (acc != null && acc.lockScreen()) "Đã khóa màn hình" else "Cần Android 9+ và bật Trợ năng"
        }

        // --- 5. Tiện ích nhanh (Việt + Anh) ---
        if (norm.contains("cai dat wifi") || norm.contains("mo wifi") || norm.contains("open wifi") || norm == "wifi") {
            ctx.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return "Đã mở cài đặt Wi-Fi"
        }
        if (norm.contains("cai dat bluetooth") || norm.contains("mo bluetooth") || norm.contains("open bluetooth") || norm == "bluetooth") {
            ctx.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return "Đã mở cài đặt Bluetooth"
        }
        if (norm.contains("mo cai dat") || norm == "cai dat" || norm.contains("open settings") || norm == "settings") {
            ctx.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return "Đã mở Cài đặt"
        }
        if (norm.startsWith("hen gio ") || norm.startsWith("set timer ") || norm.startsWith("timer ")) {
            val mins = Regex("""(\d+)""").find(norm)?.groupValues?.get(1)?.toIntOrNull()
            if (mins != null && mins > 0) {
                val i = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                    putExtra(AlarmClock.EXTRA_LENGTH, mins * 60)
                    putExtra(AlarmClock.EXTRA_SKIP_UI, true)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                ctx.startActivity(i)
                return "Đã hẹn giờ $mins phút"
            }
        }

        // --- 6. Tìm kiếm trên YouTube & Google (Việt + Anh) ---
        val ytQuery = extractYoutubeQuery(text, norm)
        if (ytQuery != null) {
            searchYouTube(ytQuery)
            return "Đang tìm YouTube: $ytQuery"
        }
        if (norm == "mo youtube" || norm.startsWith("mo youtube") || norm.contains("bat youtube") ||
            norm == "open youtube" || norm.startsWith("open youtube") || norm == "youtube"
        ) {
            val ok = launchPackage("com.google.android.youtube")
            return if (ok) "Đã mở YouTube" else "Không tìm thấy YouTube"
        }

        val googleQuery = extractGoogleQuery(text, norm)
        if (googleQuery != null) {
            searchGoogle(googleQuery)
            return "Đang tìm Google: $googleQuery"
        }

        // --- 7. Mở app bất kỳ (Việt + Anh) ---
        if (norm.startsWith("mo ") || norm.startsWith("bat ") || norm.startsWith("chay ") ||
            norm.startsWith("open ") || norm.startsWith("launch ") || norm.startsWith("start ")
        ) {
            val appNameRaw = text.replaceFirst(
                Regex("""^(mở|mo|bật|bat|chạy|chay|open|launch|start)\s+""", RegexOption.IGNORE_CASE), ""
            ).trim()
            val found = findAndLaunchApp(appNameRaw)
            if (found != null) return "Đã mở $found"
            return "Không tìm thấy app: $appNameRaw"
        }

        return "Chưa hiểu lệnh: \"$text\""
    }

    private fun extractYoutubeQuery(raw: String, norm: String): String? {
        if (norm.contains("tren youtube") || norm.contains("on youtube") || norm.contains("youtube ")) {
            val q = raw
                .replace(Regex("""^(tìm kiếm|tìm|tim kiem|tim|mở|mo|search|find|play)\s+""", RegexOption.IGNORE_CASE), "")
                .replace(Regex("""\s*(trên youtube|tren youtube|on youtube|youtube)\s*""", RegexOption.IGNORE_CASE), " ")
                .trim()
            if (q.isNotEmpty()) return q
        }
        if (norm.startsWith("mo bai ") || norm.startsWith("phat bai ") || norm.startsWith("nghe bai ") ||
            norm.startsWith("mo nhac ") || norm.startsWith("play ")
        ) {
            val q = raw.replaceFirst(
                Regex("""^(mở bài|mo bai|phát bài|phat bai|nghe bài|nghe bai|mở nhạc|mo nhac|play)\s+""", RegexOption.IGNORE_CASE), ""
            ).trim()
            if (q.isNotEmpty()) return q
        }
        return null
    }

    private fun extractGoogleQuery(raw: String, norm: String): String? {
        if (norm.startsWith("tim google ") || norm.startsWith("tim tren google ") ||
            norm.startsWith("search google ") || norm.startsWith("google ")
        ) {
            val q = raw.replaceFirst(
                Regex("""^(tìm trên google|tim tren google|tìm google|tim google|search google|google)\s+""", RegexOption.IGNORE_CASE), ""
            ).trim()
            if (q.isNotEmpty()) return q
        }
        if (norm.startsWith("tim kiem ") || norm.startsWith("tim ") || norm.startsWith("search ")) {
            val q = raw.replaceFirst(
                Regex("""^(tìm kiếm|tim kiem|tìm|tim|search)\s+""", RegexOption.IGNORE_CASE), ""
            ).trim()
            if (q.isNotEmpty()) return q
        }
        return null
    }

    private fun searchYouTube(query: String) {
        try {
            val intent = Intent(Intent.ACTION_SEARCH).apply {
                setPackage("com.google.android.youtube")
                putExtra("query", query)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            ctx.startActivity(intent)
            recordLaunch("com.google.android.youtube")
        } catch (_: Exception) {
            ctx.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(query)))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    private fun searchGoogle(query: String) {
        ctx.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(query)))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    private fun findAndLaunchApp(rawName: String): String? {
        val target = normalize(rawName)
        if (target.isEmpty()) return null
        val pm = ctx.packageManager
        val apps = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        var bestPkg: String? = null
        var bestLabel: String? = null
        for (ri in apps) {
            val label = ri.loadLabel(pm).toString()
            val normLabel = normalize(label)
            val pkg = ri.activityInfo.packageName
            if (normLabel == target) {
                bestPkg = pkg
                bestLabel = label
                break
            }
            if (bestPkg == null && (normLabel.contains(target) || target.contains(normLabel))) {
                bestPkg = pkg
                bestLabel = label
            }
        }
        return if (bestPkg != null && launchPackage(bestPkg)) bestLabel else null
    }

    private fun launchPackage(pkg: String): Boolean {
        val intent = ctx.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            ctx.startActivity(intent)
            recordLaunch(pkg)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun recordLaunch(pkg: String) {
        if (pkg != ctx.packageName && pkg != lastOpenedPackage) {
            previousPackage = lastOpenedPackage
            lastOpenedPackage = pkg
        }
    }

    private fun sendMediaKey(keyCode: Int) {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }

    private fun adjustVolume(direction: Int) {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
    }

    private fun muteVolume(mute: Boolean) {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            if (mute) AudioManager.ADJUST_MUTE else AudioManager.ADJUST_UNMUTE,
            AudioManager.FLAG_SHOW_UI
        )
    }

    private fun normalize(input: String): String {
        val n = Normalizer.normalize(input.lowercase(Locale.getDefault()), Normalizer.Form.NFD)
        return n.replace(Regex("""\p{InCombiningDiacriticalMarks}+"""), "")
            .replace("đ", "d")
            .replace("Đ", "d")
            .replace(Regex("""[^a-z0-9\s]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }
}
