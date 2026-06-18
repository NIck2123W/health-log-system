package com.hackathon;

// 一筆健康日誌紀錄。對應 health_logs 資料表。
public record HealthLog(
        Long id,
        String logDate,
        double sleepHours,
        int steps,
        int moodScore,
        String riskLevel
) {}
