-- 資料表 health_logs（欄位對齊題目 A 規格）
CREATE TABLE IF NOT EXISTS health_logs (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    log_date    TEXT    NOT NULL,   -- 紀錄日期 YYYY-MM-DD（SQLite 無原生 DATE，以 TEXT 儲存）
    sleep_hours REAL    NOT NULL,   -- 睡眠時數，例如 7.5
    steps       INTEGER NOT NULL,   -- 當日步數
    mood_score  INTEGER NOT NULL,   -- 心情分數 1~10
    risk_level  TEXT                -- 風險等級（由決策樹計算後寫入，非種子資料）
);
