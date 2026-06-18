package com.hackathon;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Random;

// 種子資料：刻意安排三種規律分布，讓低/中/高三種風險等級都有足夠案例供決策樹分支判斷。
// 固定亂數種子(42)確保結果可重現；資料寫入後可直接打開資料庫檢查規律是否存在。
@Component
public class DataSeeder implements CommandLineRunner {

    private final HealthLogRepository repo;
    private final DecisionTreeService tree;

    public DataSeeder(HealthLogRepository repo, DecisionTreeService tree) {
        this.repo = repo;
        this.tree = tree;
    }

    @Override
    public void run(String... args) {
        if (repo.count() > 0) return; // 已有資料則不重複種子

        Random rnd = new Random(42);
        LocalDate today = LocalDate.now();
        int dayOffset = 90;

        // ① 高風險組（約 25 天）：睡眠少 4.0~5.5、步數少 1000~3500、心情差 1~4
        for (int i = 0; i < 25; i++) {
            double sleep = round1(4.0 + rnd.nextDouble() * 1.5);
            int steps = 1000 + rnd.nextInt(2501);
            int mood = 1 + rnd.nextInt(4);
            insert(today.minusDays(dayOffset--), sleep, steps, mood);
        }
        // ② 普通混合組（約 40 天）：睡眠 5.5~7.5、步數 3500~7000、心情 4~7
        for (int i = 0; i < 40; i++) {
            double sleep = round1(5.5 + rnd.nextDouble() * 2.0);
            int steps = 3500 + rnd.nextInt(3501);
            int mood = 4 + rnd.nextInt(4);
            insert(today.minusDays(dayOffset--), sleep, steps, mood);
        }
        // ③ 低風險組（約 25 天）：睡眠足 7.0~9.0、步數多 6000~10000、心情好 6~9
        for (int i = 0; i < 25; i++) {
            double sleep = round1(7.0 + rnd.nextDouble() * 2.0);
            int steps = 6000 + rnd.nextInt(4001);
            int mood = 6 + rnd.nextInt(4);
            insert(today.minusDays(dayOffset--), sleep, steps, mood);
        }
    }

    private void insert(LocalDate date, double sleep, int steps, int mood) {
        String risk = tree.classify(sleep, steps, mood); // 風險等級由決策樹計算後寫入
        repo.insert(new HealthLog(null, date.toString(), sleep, steps, mood, risk));
    }

    private double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }
}
