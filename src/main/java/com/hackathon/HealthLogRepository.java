package com.hackathon;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

// 資料存取層：直接以 JdbcTemplate 寫 SQL，不繼承 JpaRepository。
@Repository
public class HealthLogRepository {

    private final JdbcTemplate jdbc;

    public HealthLogRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final RowMapper<HealthLog> MAPPER = (rs, rowNum) -> new HealthLog(
            rs.getLong("id"),
            rs.getString("log_date"),
            rs.getDouble("sleep_hours"),
            rs.getInt("steps"),
            rs.getInt("mood_score"),
            rs.getString("risk_level")
    );

    public List<HealthLog> findAll() {
        return jdbc.query(
                "SELECT id, log_date, sleep_hours, steps, mood_score, risk_level " +
                "FROM health_logs ORDER BY log_date DESC, id DESC",
                MAPPER);
    }

    // 取得最新一筆（用於「目前風險等級」徽章）
    public HealthLog findLatest() {
        List<HealthLog> rows = jdbc.query(
                "SELECT id, log_date, sleep_hours, steps, mood_score, risk_level " +
                "FROM health_logs ORDER BY log_date DESC, id DESC LIMIT 1",
                MAPPER);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public long count() {
        Long c = jdbc.queryForObject("SELECT COUNT(*) FROM health_logs", Long.class);
        return c == null ? 0 : c;
    }

    public HealthLog insert(HealthLog log) {
        jdbc.update(
                "INSERT INTO health_logs (log_date, sleep_hours, steps, mood_score, risk_level) " +
                "VALUES (?, ?, ?, ?, ?)",
                log.logDate(), log.sleepHours(), log.steps(), log.moodScore(), log.riskLevel());
        Long id = jdbc.queryForObject("SELECT last_insert_rowid()", Long.class);
        return new HealthLog(id == null ? -1L : id, log.logDate(), log.sleepHours(), log.steps(), log.moodScore(), log.riskLevel());
    }

    public int update(HealthLog log) {
        return jdbc.update(
                "UPDATE health_logs SET log_date = ?, sleep_hours = ?, steps = ?, mood_score = ?, risk_level = ? " +
                "WHERE id = ?",
                log.logDate(), log.sleepHours(), log.steps(), log.moodScore(), log.riskLevel(), log.id());
    }

    public int delete(long id) {
        return jdbc.update("DELETE FROM health_logs WHERE id = ?", id);
    }
}
