-- ShiftSync | SQLite
-- Tạo cơ sở dữ liệu: sqlite3 shiftsync.db ".read ShiftSync/database/schema.sql"
-- Chạy lệnh trên từ thư mục gốc dự án. Bật khóa ngoại trên mỗi kết nối SQLite.
-- Ngày dùng YYYY-MM-DD. Giờ ghi nhận dùng ISO 8601 theo giờ thiết bị.
-- photo_path là đường dẫn tương đối trong thư mục dữ liệu riêng của ứng dụng.
-- Phân quyền, kiểm tra trùng lịch học, sức chứa ca và giới hạn tuần được xử lý ở tầng ứng dụng.

PRAGMA foreign_keys = ON;

BEGIN TRANSACTION;

CREATE TABLE IF NOT EXISTS app_settings (
    id INTEGER PRIMARY KEY CHECK (id = 1),
    weekly_shift_limit INTEGER NOT NULL DEFAULT 4
        CHECK (typeof(weekly_shift_limit) = 'integer' AND weekly_shift_limit BETWEEN 1 AND 21)
);

CREATE TABLE IF NOT EXISTS users (
    id TEXT NOT NULL PRIMARY KEY
        CHECK (length(id) BETWEEN 2 AND 24 AND id NOT GLOB '*[^a-z0-9_]*'),
    name TEXT NOT NULL CHECK (length(trim(name)) BETWEEN 1 AND 80),
    password_hash TEXT NOT NULL CHECK (instr(password_hash, ':') > 1),
    role TEXT NOT NULL DEFAULT 'STAFF' CHECK (role IN ('ADMIN', 'STAFF')),
    hourly_rate INTEGER NOT NULL DEFAULT 25000
        CHECK (typeof(hourly_rate) = 'integer' AND hourly_rate BETWEEN 1 AND 10000000)
);

-- password_hash dùng định dạng Base64(salt):Base64(PBKDF2-HMAC-SHA256) của Accounts.kt.
-- Mã nhân viên có thể dài 2 ký tự để giữ tương thích với tài khoản demo 'an'.

CREATE TABLE IF NOT EXISTS shift_slots (
    id INTEGER PRIMARY KEY CHECK (id BETWEEN 0 AND 2),
    label TEXT NOT NULL,
    start_time TEXT NOT NULL,
    end_time TEXT NOT NULL,
    duration_minutes INTEGER NOT NULL CHECK (duration_minutes > 0)
);

CREATE TABLE IF NOT EXISTS shifts (
    id INTEGER PRIMARY KEY,
    shift_date TEXT NOT NULL CHECK (
        length(shift_date) = 10 AND date(shift_date, '+0 days') IS shift_date
    ),
    slot_id INTEGER NOT NULL REFERENCES shift_slots(id),
    capacity INTEGER NOT NULL DEFAULT 2
        CHECK (typeof(capacity) = 'integer' AND capacity >= 1),
    UNIQUE (shift_date, slot_id)
);

CREATE TABLE IF NOT EXISTS shift_assignments (
    shift_id INTEGER NOT NULL REFERENCES shifts(id),
    user_id TEXT NOT NULL REFERENCES users(id),
    PRIMARY KEY (shift_id, user_id)
);

CREATE INDEX IF NOT EXISTS shift_assignments_by_user ON shift_assignments (user_id, shift_id);

CREATE TABLE IF NOT EXISTS busy_slots (
    user_id TEXT NOT NULL REFERENCES users(id),
    -- ISO: 1 là thứ Hai, 7 là Chủ nhật.
    day_of_week INTEGER NOT NULL
        CHECK (typeof(day_of_week) = 'integer' AND day_of_week BETWEEN 1 AND 7),
    slot_id INTEGER NOT NULL REFERENCES shift_slots(id),
    PRIMARY KEY (user_id, day_of_week, slot_id)
);

CREATE TABLE IF NOT EXISTS timetable_images (
    user_id TEXT NOT NULL PRIMARY KEY REFERENCES users(id),
    photo_path TEXT NOT NULL CHECK (length(trim(photo_path)) > 0)
);

CREATE TABLE IF NOT EXISTS swap_requests (
    id INTEGER PRIMARY KEY,
    from_user_id TEXT NOT NULL REFERENCES users(id),
    to_user_id TEXT NOT NULL REFERENCES users(id),
    from_shift_id INTEGER NOT NULL REFERENCES shifts(id),
    to_shift_id INTEGER NOT NULL REFERENCES shifts(id),
    status TEXT NOT NULL DEFAULT 'WAIT_PEER' CHECK (
        status IN ('WAIT_PEER', 'WAIT_ADMIN', 'APPROVED', 'REJECTED_PEER', 'REJECTED_ADMIN')
    ),
    CHECK (from_user_id <> to_user_id AND from_shift_id <> to_shift_id)
);

CREATE TABLE IF NOT EXISTS notifications (
    id INTEGER PRIMARY KEY,
    user_id TEXT NOT NULL REFERENCES users(id),
    message TEXT NOT NULL CHECK (length(trim(message)) > 0),
    created_at TEXT NOT NULL,
    is_read INTEGER NOT NULL DEFAULT 0 CHECK (is_read IN (0, 1))
);

CREATE INDEX IF NOT EXISTS notifications_by_user ON notifications (user_id, created_at DESC);

-- Bản ghi chấm công tham chiếu tài khoản và ca để giữ lịch sử khi gỡ phân công.
CREATE TABLE IF NOT EXISTS attendance (
    id INTEGER PRIMARY KEY,
    user_id TEXT NOT NULL REFERENCES users(id),
    shift_id INTEGER NOT NULL REFERENCES shifts(id),
    is_check_in INTEGER NOT NULL CHECK (is_check_in IN (0, 1)),
    photo_path TEXT NOT NULL CHECK (length(trim(photo_path)) > 0),
    recorded_at TEXT NOT NULL,
    UNIQUE (user_id, shift_id, is_check_in)
);

CREATE INDEX IF NOT EXISTS attendance_by_shift ON attendance (shift_id, user_id);

INSERT OR IGNORE INTO app_settings (id, weekly_shift_limit) VALUES (1, 4);

INSERT OR IGNORE INTO shift_slots (id, label, start_time, end_time, duration_minutes) VALUES
    (0, 'Sáng', '07:00', '12:00', 300),
    (1, 'Chiều', '13:00', '17:00', 240),
    (2, 'Tối', '17:30', '22:00', 270);

COMMIT;
