package com.example.shiftsync

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime

internal class LocalData(context: Context) {
    private val images = File(context.filesDir, "images").apply { mkdirs() }
    private val snapshot = AtomicFile(File(context.filesDir, "shifts.json"))

    private fun rows(vararg fields: Any) = JSONArray(fields.toList())
    private fun JSONArray.objects() = (0 until length()).map(::getJSONArray)
    private fun JSONArray.strings() = (0 until length()).map(::getString)

    private fun writeImage(name: String, bitmap: Bitmap) {
        val file = AtomicFile(File(images, name))
        val output = file.startWrite()
        try {
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, 90, output))
            file.finishWrite(output)
        } catch (error: Exception) {
            file.failWrite(output)
            throw error
        }
    }

    fun saveTimetable(uid: String, bitmap: Bitmap) = writeImage("tkb-$uid.jpg", bitmap)
    fun savePhoto(id: Int, bitmap: Bitmap) = writeImage("attendance-$id.jpg", bitmap)
    private fun image(name: String) = BitmapFactory.decodeFile(File(images, name).path)

    fun save() = with(AppState) {
        val data = JSONObject()
            .put("limit", weeklyLimit)
            .put("busy", JSONArray(busy.toList()))
            .put("shifts", JSONArray(shifts.map { rows(it.id, it.date.toString(), it.slot, it.capacity, JSONArray(it.staff)) }))
            .put("swaps", JSONArray(swaps.map { rows(it.id, it.fromUser, it.toUser, it.fromShiftId, it.toShiftId, it.status.name) }))
            .put("notifications", JSONArray(notifications.map { rows(it.id, it.userId, it.text, it.time.toString(), it.read) }))
            .put("attendance", JSONArray(attendance.map { rows(it.id, it.userId, it.shiftId, it.isCheckIn, it.time.toString()) }))
        val output = snapshot.startWrite()
        try {
            output.write(data.toString().toByteArray(Charsets.UTF_8))
            snapshot.finishWrite(output)
        } catch (error: Exception) {
            snapshot.failWrite(output)
            throw error
        }
    }

    fun restore() = with(AppState) {
        val data = try {
            JSONObject(snapshot.readFully().toString(Charsets.UTF_8))
        } catch (_: java.io.FileNotFoundException) {
            null
        }
        if (data != null) {
            weeklyLimit = data.getInt("limit")
            busy.replaceWith(data.getJSONArray("busy").strings())
            shifts.replaceWith(data.getJSONArray("shifts").objects().map {
                Shift(it.getInt(0), LocalDate.parse(it.getString(1)), it.getInt(2), it.getInt(3), it.getJSONArray(4).strings())
            })
            swaps.replaceWith(data.getJSONArray("swaps").objects().map {
                SwapRequest(it.getInt(0), it.getString(1), it.getString(2), it.getInt(3), it.getInt(4), SwapStatus.valueOf(it.getString(5)))
            })
            notifications.replaceWith(data.getJSONArray("notifications").objects().map {
                AppNotification(it.getInt(0), it.getString(1), it.getString(2), LocalDateTime.parse(it.getString(3)), it.getBoolean(4))
            })
            attendance.replaceWith(data.getJSONArray("attendance").objects().mapNotNull {
                val id = it.getInt(0)
                val photo = image("attendance-$id.jpg") ?: return@mapNotNull null
                Attendance(id, it.getString(1), it.getInt(2), it.getBoolean(3), photo, LocalDateTime.parse(it.getString(4)))
            })
        }
        users.forEach { user ->
            image("tkb-${user.id}.jpg")?.let { timetableImages[user.id] = it }
        }
    }

    private fun <T> MutableList<T>.replaceWith(values: List<T>) {
        clear()
        addAll(values)
    }
}
