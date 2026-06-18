package com.hackathon;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

// 資料流：前端 fetch -> 本 Controller -> Repository(JdbcTemplate) -> SQLite
//                                  └-> DecisionTreeService（決策樹分類）
@RestController
@RequestMapping("/health-logs")
public class HealthLogController {

    private final HealthLogRepository repo;
    private final DecisionTreeService tree;

    public HealthLogController(HealthLogRepository repo, DecisionTreeService tree) {
        this.repo = repo;
        this.tree = tree;
    }

    // GET /health-logs 取得所有健康日誌
    @GetMapping
    public List<HealthLog> findAll() {
        return repo.findAll();
    }

    // POST /health-logs 新增一筆（風險等級由決策樹計算後寫入 DB）
    @PostMapping
    public ResponseEntity<HealthLog> create(@RequestBody HealthLog input) {
        String risk = tree.classify(input.sleepHours(), input.steps(), input.moodScore());
        HealthLog toSave = new HealthLog(null, input.logDate(), input.sleepHours(),
                input.steps(), input.moodScore(), risk);
        HealthLog saved = repo.insert(toSave);
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    // PUT /health-logs/{id} 修改指定日誌（重新計算風險等級）
    @PutMapping("/{id}")
    public ResponseEntity<HealthLog> update(@PathVariable long id, @RequestBody HealthLog input) {
        String risk = tree.classify(input.sleepHours(), input.steps(), input.moodScore());
        HealthLog toSave = new HealthLog(id, input.logDate(), input.sleepHours(),
                input.steps(), input.moodScore(), risk);
        int rows = repo.update(toSave);
        if (rows == 0) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(toSave);
    }

    // DELETE /health-logs/{id} 刪除指定日誌
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable long id) {
        int rows = repo.delete(id);
        if (rows == 0) return ResponseEntity.notFound().build();
        return ResponseEntity.noContent().build();
    }

    // GET /health-logs/risk 依決策樹計算並回傳「目前」（最新一筆）風險等級 + 決策路徑
    @GetMapping("/risk")
    public ResponseEntity<Map<String, Object>> currentRisk() {
        HealthLog latest = repo.findLatest();
        if (latest == null) return ResponseEntity.noContent().build();
        Map<String, Object> result = tree.classifyWithPath(
                latest.sleepHours(), latest.steps(), latest.moodScore());
        result.put("logDate", latest.logDate());
        return ResponseEntity.ok(result);
    }

    // GET /health-logs/info-gain 進階加分：對目前資料計算資訊增益（C4.5 原理）
    @GetMapping("/info-gain")
    public Map<String, Object> infoGain() {
        return tree.infoGain(repo.findAll());
    }
}
