package com.example.shiftsync

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.time.LocalDateTime

internal data class WorkData(
    val weeklyLimit: Int,
    val busy: List<String>,
    val shifts: List<Shift>,
    val swaps: List<SwapRequest>,
    val notifications: List<AppNotification>,
    val attendance: List<Attendance>
)

internal class LocalData(context: Context) {
    private val files = context.filesDir
    private val legacySnapshot = AtomicFile(File(files, "shifts.json"))

    fun timetablePath(uid: String) = "images/tkb-$uid.jpg"
    fun attendancePath(id: Int) = "images/attendance-$id.jpg"

    fun saveImage(path: String, bitmap: Bitmap) {
        val target = File(files, path)
        target.parentFile?.mkdirs()
        val file = AtomicFile(target)
        val output = file.startWrite()
        try {
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 90, output)) {
                throw IOException("Cannot encode JPEG")
            }
            file.finishWrite(output)
        } catch (error: Exception) {
            file.failWrite(output)
            throw error
        }
    }

    fun loadImage(path: String): Bitmap? = BitmapFactory.decodeFile(File(files, path).path)

    fun hasTimetable(uid: String): Boolean = File(files, timetablePath(uid)).isFile

    fun readLegacyWork(): WorkData? {
        val data = try {
            JSONObject(legacySnapshot.readFully().toString(Charsets.UTF_8))
        } catch (_: java.io.FileNotFoundException) {
            return null
        }
        return WorkData(
            weeklyLimit = data.getInt("limit"),
            busy = data.getJSONArray("busy").strings(),
            shifts = data.getJSONArray("shifts").rows { row ->
                Shift(row.getInt(0), LocalDate.parse(row.getString(1)), row.getInt(2), row.getInt(3), row.getJSONArray(4).strings())
            },
            swaps = data.getJSONArray("swaps").rows { row ->
                SwapRequest(row.getInt(0), row.getString(1), row.getString(2), row.getInt(3), row.getInt(4), SwapStatus.valueOf(row.getString(5)))
            },
            notifications = data.getJSONArray("notifications").rows { row ->
                AppNotification(row.getInt(0), row.getString(1), row.getString(2), LocalDateTime.parse(row.getString(3)), row.getBoolean(4))
            },
            attendance = data.getJSONArray("attendance").rows { row ->
                Attendance(row.getInt(0), row.getString(1), row.getInt(2), row.getBoolean(3), null, LocalDateTime.parse(row.getString(4)))
            }
        )
    }

    private fun JSONArray.strings() = List(length(), ::getString)

    private fun <T> JSONArray.rows(parse: (JSONArray) -> T) = List(length()) { parse(getJSONArray(it)) }
}
