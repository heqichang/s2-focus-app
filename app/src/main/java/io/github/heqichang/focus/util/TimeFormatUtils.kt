package io.github.heqichang.focus.util

import android.content.res.Resources
import io.github.heqichang.focus.FocusApp
import io.github.heqichang.focus.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object TimeFormatUtils {

    private val resources: Resources
        get() = FocusApp.appContext.resources

    fun formatMinutes(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return String.format("%02d:%02d:00", h, m)
    }

    fun formatMs(ms: Long): String {
        val totalSeconds = ms / 1000
        val h = totalSeconds / 3600
        val m = (totalSeconds % 3600) / 60
        val s = totalSeconds % 60
        return if (h > 0) {
            String.format("%02d:%02d:%02d", h, m, s)
        } else {
            String.format("%02d:%02d", m, s)
        }
    }

    fun formatDateTime(timestampMs: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        return sdf.format(Date(timestampMs))
    }

    fun formatDurationMinutes(minutes: Int): String {
        return resources.getString(R.string.duration_format_m, minutes)
    }

    fun formatDateTimeChinese(timestampMs: Long): String {
        val sdf = SimpleDateFormat("yyyy年M月d日 HH:mm", Locale.getDefault())
        return sdf.format(Date(timestampMs))
    }

    fun formatDurationHoursMinutes(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return if (h > 0) {
            if (m > 0) resources.getString(R.string.duration_format_hm, h, m)
            else resources.getString(R.string.duration_format_h, h)
        } else {
            resources.getString(R.string.duration_format_m, m)
        }
    }

    fun formatDurationHHMM(ms: Long): String {
        val totalSeconds = ms / 1000
        val h = totalSeconds / 3600
        val m = (totalSeconds % 3600) / 60
        return String.format("%02d:%02d", h, m)
    }
}
