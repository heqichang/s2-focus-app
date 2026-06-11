package io.github.heqichang.focus.model

import org.json.JSONObject

data class FocusSession(
    val id: Long,
    val startTime: Long,
    val endTime: Long?,
    val durationMinutes: Int,
    val isCompleted: Boolean
) {
    override fun toString(): String {
        return toJson()
    }

    fun toJson(): String {
        val json = JSONObject()
        json.put("id", id)
        json.put("startTime", startTime)
        json.put("endTime", endTime ?: JSONObject.NULL)
        json.put("durationMinutes", durationMinutes)
        json.put("isCompleted", isCompleted)
        return json.toString()
    }

    companion object {
        fun fromJson(jsonString: String): FocusSession {
            val json = JSONObject(jsonString)
            val endTime = if (json.isNull("endTime")) null else json.getLong("endTime")
            return FocusSession(
                id = json.getLong("id"),
                startTime = json.getLong("startTime"),
                endTime = endTime,
                durationMinutes = json.getInt("durationMinutes"),
                isCompleted = json.getBoolean("isCompleted")
            )
        }

        fun toJson(session: FocusSession): String {
            return session.toJson()
        }
    }
}
