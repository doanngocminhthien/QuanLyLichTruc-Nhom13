package com.example.shiftsync

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.graphics.Bitmap
import androidx.core.content.contentValuesOf
import androidx.core.database.sqlite.transaction
import java.time.LocalDate
import java.time.LocalDateTime

internal data class StoredData(val users: List<User>, val work: WorkData, val timetables: Map<String, Bitmap>)

internal class ShiftSyncDatabase(
    private val context: Context,
    private val demoUsers: List<User>,
    private val demoWork: WorkData
) : SQLiteOpenHelper(context, "shiftsync.db", null, 1) {
    private val localData = LocalData(context)

    override fun onConfigure(db: SQLiteDatabase) {
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        // SQLiteOpenHelper wraps schema creation and the legacy import in one transaction.
        val schema = context.assets.open("schema.sql").bufferedReader().use { reader ->
            reader.readLines().filterNot { it.trimStart().startsWith("--") }.joinToString("\n")
        }
        schema.split(';').map(String::trim).filter { statement ->
            statement.isNotEmpty() && !statement.startsWith("PRAGMA ") &&
                statement != "BEGIN TRANSACTION" && statement != "COMMIT"
        }.forEach { db.execSQL(it) }

        val users = LegacyAccounts(context).load().ifEmpty { demoUsers }
        users.forEach { user ->
            val password = if (':' in user.password) user.password else hashPassword(user.password)
            db.insertRow("users", *user.copy(password = password).columns())
            if (localData.hasTimetable(user.id)) {
                db.insertRow("timetable_images", "user_id" to user.id, "photo_path" to localData.timetablePath(user.id))
            }
        }
        writeWork(db, localData.readLegacyWork() ?: demoWork)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        error("Missing database migration from $oldVersion to $newVersion")
    }

    fun load(): StoredData {
        val db = readableDatabase
        val users = db.rows("SELECT id, name, password_hash, role, hourly_rate FROM users ORDER BY rowid") {
            User(getString(0), getString(1), getString(2), Role.valueOf(getString(3)), getInt(4))
        }
        val staffByShift = db.rows("SELECT shift_id, user_id FROM shift_assignments ORDER BY rowid") {
            getInt(0) to getString(1)
        }.groupBy({ it.first }, { it.second })

        val work = WorkData(
            weeklyLimit = db.rows("SELECT weekly_shift_limit FROM app_settings WHERE id = 1") { getInt(0) }.single(),
            busy = db.rows("SELECT user_id, day_of_week, slot_id FROM busy_slots") {
                "${getString(0)}|${getInt(1)}|${getInt(2)}"
            },
            shifts = db.rows("SELECT id, shift_date, slot_id, capacity FROM shifts ORDER BY id") {
                val id = getInt(0)
                Shift(id, LocalDate.parse(getString(1)), getInt(2), getInt(3), staffByShift[id].orEmpty())
            },
            swaps = db.rows("SELECT id, from_user_id, to_user_id, from_shift_id, to_shift_id, status FROM swap_requests ORDER BY id DESC") {
                SwapRequest(getInt(0), getString(1), getString(2), getInt(3), getInt(4), SwapStatus.valueOf(getString(5)))
            },
            notifications = db.rows("SELECT id, user_id, message, created_at, is_read FROM notifications ORDER BY id DESC") {
                AppNotification(getInt(0), getString(1), getString(2), LocalDateTime.parse(getString(3)), getInt(4) == 1)
            },
            attendance = db.rows("SELECT id, user_id, shift_id, is_check_in, photo_path, recorded_at FROM attendance ORDER BY id DESC") {
                Attendance(getInt(0), getString(1), getInt(2), getInt(3) == 1, localData.loadImage(getString(4)), LocalDateTime.parse(getString(5)))
            }
        )
        val timetables = db.rows("SELECT user_id, photo_path FROM timetable_images") {
            getString(0) to localData.loadImage(getString(1))
        }.mapNotNull { (id, image) -> image?.let { id to it } }.toMap()
        return StoredData(users, work, timetables)
    }

    fun addUser(user: User) {
        writableDatabase.insertRow("users", *user.columns())
    }

    fun updateEmployee(user: User) {
        val values = contentValuesOf("role" to user.role.name, "hourly_rate" to user.hourlyRate)
        check(writableDatabase.update("users", values, "id = ?", arrayOf(user.id)) == 1)
    }

    fun saveWork(work: WorkData) {
        writableDatabase.transaction { writeWork(this, work) }
    }

    fun saveTimetable(uid: String, bitmap: Bitmap) {
        val path = localData.timetablePath(uid)
        localData.saveImage(path, bitmap)
        val values = contentValuesOf("user_id" to uid, "photo_path" to path)
        writableDatabase.replaceOrThrow("timetable_images", null, values)
    }

    fun saveAttendancePhoto(id: Int, bitmap: Bitmap) {
        localData.saveImage(localData.attendancePath(id), bitmap)
    }

    private fun writeWork(db: SQLiteDatabase, work: WorkData) {
        // Replace the work snapshot atomically. Account and timetable rows are updated independently.
        listOf("attendance", "swap_requests", "shift_assignments", "shifts", "busy_slots", "notifications").forEach {
            db.delete(it, null, null)
        }
        db.execSQL("UPDATE app_settings SET weekly_shift_limit = ? WHERE id = 1", arrayOf(work.weeklyLimit))
        work.shifts.forEach { shift ->
            db.insertRow("shifts", "id" to shift.id, "shift_date" to shift.date.toString(), "slot_id" to shift.slot, "capacity" to shift.capacity)
            shift.staff.forEach { db.insertRow("shift_assignments", "shift_id" to shift.id, "user_id" to it) }
        }
        work.busy.forEach { key ->
            val (uid, day, slot) = key.split('|')
            db.insertRow("busy_slots", "user_id" to uid, "day_of_week" to day.toInt(), "slot_id" to slot.toInt())
        }
        work.swaps.forEach { swap ->
            db.insertRow("swap_requests", "id" to swap.id, "from_user_id" to swap.fromUser, "to_user_id" to swap.toUser,
                "from_shift_id" to swap.fromShiftId, "to_shift_id" to swap.toShiftId, "status" to swap.status.name)
        }
        work.notifications.forEach { item ->
            db.insertRow("notifications", "id" to item.id, "user_id" to item.userId, "message" to item.text,
                "created_at" to item.time.toString(), "is_read" to item.read)
        }
        work.attendance.forEach { record ->
            db.insertRow("attendance", "id" to record.id, "user_id" to record.userId, "shift_id" to record.shiftId,
                "is_check_in" to record.isCheckIn, "photo_path" to localData.attendancePath(record.id), "recorded_at" to record.time.toString())
        }
    }

    private fun User.columns() = arrayOf("id" to id, "name" to name, "password_hash" to password,
        "role" to role.name, "hourly_rate" to hourlyRate)

    private fun SQLiteDatabase.insertRow(table: String, vararg values: Pair<String, Any>) {
        insertOrThrow(table, null, contentValuesOf(*values))
    }

    private fun <T> SQLiteDatabase.rows(sql: String, read: Cursor.() -> T): List<T> =
        rawQuery(sql, null).use { cursor ->
            buildList { while (cursor.moveToNext()) add(cursor.read()) }
        }
}
