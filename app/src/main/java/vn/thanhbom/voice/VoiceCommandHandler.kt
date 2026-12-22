package vn.thanhbom.voice

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import java.text.Normalizer
import java.util.Locale

class VoiceCommandHandler(private val ctx: Context) {

    private var lastOpenedPackage: String? = null
    private var previousPackage: String? = null

    fun handle(rawText: String): String {
        val text = rawText.trim()
        val lower = text.lowercase(Locale.getDefault())
        val norm = normalize(lower)

        // 1. Điều khiển âm lượng
        if (norm.contains("tang am luong") || norm.contains("am luong to") || norm.contains("to len")) {
            adjustVolume(AudioManager.ADJUST_RAISE)
            return "Đã tăng âm lượng"
        }
        if (norm.contains("giam am luong") || norm.contains("am luong nho") || norm.contains("nho xuong")) {
            adjustVolume(AudioManager.ADJUST_LOWER)
            return "Đã giảm âm lượng"
        }
        if (norm.contains("tat tieng") || norm.contains("tat am") || norm.contains("im lang")) {
            muteVolume(true)
            return "Đã tắt tiếng"
        }
        if (norm.contains("bat tieng") || norm.contains("bat am")) {
            muteVolume(false)
            return "Đã bật tiếng"
        }

        // 2. Đóng app / Về màn hình chính / Quay lại / Đổi app
        if (norm.contains("dong app") || norm.contains("dong ung dung") || norm.contains("thoat app") ||
            norm.contains("thoat ung dung") || norm.contains("man hinh chinh") || norm.contains("ve trang chu") ||
            norm.contains("ve home")
        ) {
            val acc = VoiceAccessibilityService.instance
            return if (acc != null) {
                acc.goHome()
                "Đã đóng ứng dụng và về màn hình chính"
            } else {
                val home = Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_HOME)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                ctx.startActivity(home)
                "Đã về màn hình chính (bật Trợ năng để đóng/đổi app mượt hơn)"
            }
        }

        if (norm.contains("quay lai") || norm.contains("back")) {
            val acc = VoiceAccessibilityService.instance
            return if (acc != null) {
                acc.goBack()
                "Đã quay lại"
            } else {
                "Vui lòng bật quyền Trợ năng cho Trợ lý MiPad"
            }
        }

        if (norm.contains("doi app") || norm.contains("chuyen app") || norm.contains("doi ung dung") ||
            norm.contains("chuyen ung dung") || norm.contains("da nhiem") || norm.contains("ung dung gan day")
        ) {
            val prev = previousPackage
            if (norm.contains("truoc") && prev != null && launchPackage(prev)) {
                return "Đã chuyển về ứng dụng trước đó"
            }
            val acc = VoiceAccessibilityService.instance
            return if (acc != null) {
                acc.openRecents()
                "Đã mở danh sách đa nhiệm để đổi ứng dụng"
            } else {
                "Vui lòng bật quyền Trợ năng để mở đa nhiệm / đổi app"
            }
        }

        // 3. Tìm kiếm trên YouTube: "tìm [từ khóa] trên youtube" / "mở bài [tên]"
        val ytQuery = extractYoutubeQuery(text, norm)
        if (ytQuery != null) {
            searchYouTube(ytQuery)
            return "Đang tìm trên YouTube: $ytQuery"
        }

        // 4. Mở thẳng YouTube: "mở youtube"
        if (norm == "mo youtube" || norm.startsWith("mo youtube") || norm.contains("bat youtube")) {
            val ok = launchPackage("com.google.android.youtube")
            return if (ok) "Đã mở YouTube" else "Không tìm thấy ứng dụng YouTube trên máy"
        }

        // 5. Tìm kiếm Google: "tìm google [từ khóa]" / "tìm kiếm [từ khóa]"
        val googleQuery = extractGoogleQuery(text, norm)
        if (googleQuery != null) {
            searchGoogle(googleQuery)
            return "Đang tìm Google: $googleQuery"
        }

        // 6. Mở app bất kỳ: "mở [tên app]"
        if (norm.startsWith("mo ") || norm.startsWith("bat ") || norm.startsWith("chay ")) {
            val appNameRaw = text.replaceFirst(
                Regex("""^(mở|mo|bật|bat|chạy|chay)\s+""", RegexOption.IGNORE_CASE), ""
            ).trim()
            val found = findAndLaunchApp(appNameRaw)
            if (found != null) {
                return "Đã mở $found"
            }
            return "Không tìm thấy ứng dụng: $appNameRaw"
        }

        return "Chưa hiểu lệnh: \"$text\". Hãy thử: Mở YouTube, Tìm nhạc trên YouTube, Tăng âm lượng, Đổi app..."
    }

    private fun extractYoutubeQuery(raw: String, norm: String): String? {
        if (norm.contains("tren youtube") || norm.contains("youtube ")) {
            val q = raw
                .replace(Regex("""^(tìm kiếm|tìm|tim kiem|tim|mở|mo)\s+""", RegexOption.IGNORE_CASE), "")
                .replace(Regex("""\s*(trên youtube|tren youtube|youtube)\s*""", RegexOption.IGNORE_CASE), " ")
                .trim()
            if (q.isNotEmpty()) return q
        }
        if (norm.startsWith("mo bai ") || norm.startsWith("phat bai ") || norm.startsWith("nghe bai ") || norm.startsWith("mo nhac ")) {
            val q = raw.replaceFirst(
                Regex("""^(mở bài|mo bai|phát bài|phat bai|nghe bài|nghe bai|mở nhạc|mo nhac)\s+""", RegexOption.IGNORE_CASE), ""
            ).trim()
            if (q.isNotEmpty()) return q
        }
        return null
    }

    private fun extractGoogleQuery(raw: String, norm: String): String? {
        if (norm.startsWith("tim google ") || norm.startsWith("tim tren google ") || norm.startsWith("google ")) {
            val q = raw.replaceFirst(
                Regex("""^(tìm trên google|tim tren google|tìm google|tim google|google)\s+""", RegexOption.IGNORE_CASE), ""
            ).trim()
            if (q.isNotEmpty()) return q
        }
        if (norm.startsWith("tim kiem ") || norm.startsWith("tim ")) {
            val q = raw.replaceFirst(
                Regex("""^(tìm kiếm|tim kiem|tìm|tim)\s+""", RegexOption.IGNORE_CASE), ""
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
        } catch (e: Exception) {
            val webIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(query))
            ).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            ctx.startActivity(webIntent)
        }
    }

    private fun searchGoogle(query: String) {
        val intent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://www.google.com/search?q=" + Uri.encode(query))
        ).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        ctx.startActivity(intent)
    }

    private fun findAndLaunchApp(rawName: String): String? {
        val target = normalize(rawName)
        if (target.isEmpty()) return null

        val pm = ctx.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(mainIntent, 0)

        var bestMatchPkg: String? = null
        var bestMatchLabel: String? = null

        for (ri in apps) {
            val label = ri.loadLabel(pm).toString()
            val normLabel = normalize(label)
            val pkg = ri.activityInfo.packageName
            if (normLabel == target) {
                bestMatchPkg = pkg
                bestMatchLabel = label
                break
            }
            if (bestMatchPkg == null && (normLabel.contains(target) || target.contains(normLabel))) {
                bestMatchPkg = pkg
                bestMatchLabel = label
            }
        }

        return if (bestMatchPkg != null && launchPackage(bestMatchPkg)) {
            bestMatchLabel
        } else {
            null
        }
    }

    private fun launchPackage(pkg: String): Boolean {
        val intent = ctx.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            ctx.startActivity(intent)
            recordLaunch(pkg)
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun recordLaunch(pkg: String) {
        if (pkg != ctx.packageName && pkg != lastOpenedPackage) {
            previousPackage = lastOpenedPackage
            lastOpenedPackage = pkg
        }
    }

    private fun adjustVolume(direction: Int) {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            direction,
            AudioManager.FLAG_SHOW_UI
        )
    }

    private fun muteVolume(mute: Boolean) {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val flag = if (mute) AudioManager.ADJUST_MUTE else AudioManager.ADJUST_UNMUTE
        am.adjustStreamVolume(AudioManager.STREAM_MUSIC, flag, AudioManager.FLAG_SHOW_UI)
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
