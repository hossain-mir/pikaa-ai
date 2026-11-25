package com.example.data.local

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class AttachmentItem(
    val id: String = UUID.randomUUID().toString(),
    val uri: String,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long = 0L,
    val isImage: Boolean = false,
    val uploadProgress: Float = 1.0f,
    val isUploading: Boolean = false,
    val uploadError: String? = null
) {
    fun toJson(): JSONObject {
        val obj = JSONObject()
        obj.put("id", id)
        obj.put("uri", uri)
        obj.put("name", name)
        obj.put("mimeType", mimeType)
        obj.put("sizeBytes", sizeBytes)
        obj.put("isImage", isImage)
        return obj
    }

    val formattedSize: String
        get() {
            if (sizeBytes <= 0) return ""
            val kb = sizeBytes / 1024.0
            val mb = kb / 1024.0
            return when {
                mb >= 1.0 -> String.format("%.1f MB", mb)
                kb >= 1.0 -> String.format("%.1f KB", kb)
                else -> "$sizeBytes B"
            }
        }

    val fileExtension: String
        get() {
            val ext = name.substringAfterLast('.', "")
            return if (ext.isNotBlank()) ext.uppercase() else if (isImage) "IMG" else "FILE"
        }

    companion object {
        fun fromJson(json: JSONObject): AttachmentItem {
            return AttachmentItem(
                id = json.optString("id", UUID.randomUUID().toString()),
                uri = json.optString("uri", ""),
                name = json.optString("name", "Attachment"),
                mimeType = json.optString("mimeType", "*/*"),
                sizeBytes = json.optLong("sizeBytes", 0L),
                isImage = json.optBoolean("isImage", false),
                uploadProgress = 1.0f,
                isUploading = false,
                uploadError = null
            )
        }

        fun listToJson(list: List<AttachmentItem>): String {
            val array = JSONArray()
            for (item in list) {
                array.put(item.toJson())
            }
            return array.toString()
        }

        fun listFromJson(jsonStr: String?): List<AttachmentItem> {
            if (jsonStr.isNullOrBlank()) return emptyList()
            val list = mutableListOf<AttachmentItem>()
            try {
                val array = JSONArray(jsonStr)
                for (i in 0 until array.length()) {
                    list.add(fromJson(array.getJSONObject(i)))
                }
            } catch (_: Exception) {}
            return list
        }
    }
}
