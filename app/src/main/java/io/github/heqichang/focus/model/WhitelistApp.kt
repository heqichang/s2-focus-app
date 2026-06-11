package io.github.heqichang.focus.model

import org.json.JSONObject

data class WhitelistApp(
    val packageName: String,
    val appName: String,
    val isDefault: Boolean
) {
    override fun toString(): String {
        return toJson()
    }

    fun toJson(): String {
        val json = JSONObject()
        json.put("packageName", packageName)
        json.put("appName", appName)
        json.put("isDefault", isDefault)
        return json.toString()
    }

    companion object {
        fun fromJson(jsonString: String): WhitelistApp {
            val json = JSONObject(jsonString)
            return WhitelistApp(
                packageName = json.getString("packageName"),
                appName = json.getString("appName"),
                isDefault = json.getBoolean("isDefault")
            )
        }

        fun toJson(app: WhitelistApp): String {
            return app.toJson()
        }
    }
}
