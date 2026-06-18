# 智慧健康日誌與風險評估系統

3 小時黑客松作品（題目 A）：**Java 後端 × SQLite × 網頁前端 × 決策樹分類**。
使用者每天記錄睡眠、步數、心情，系統以**多層決策樹**逐層判定健康風險等級（低 / 中 / 高）。

---

## 架構與資料流

```
        瀏覽器 (index.html / app.js / style.css)
                    │  fetch  /health-logs/*
                    ▼
        Spring Boot 後端  (HealthLogController)
            │                          │
            │ JdbcTemplate             │ 決策樹分類
            ▼                          ▼
        SQLite (health_logs 表)   DecisionTreeService
                                  （睡眠→步數→心情→風險）
```

- **前端**：`static/` 純 HTML/CSS/JS，由 Spring Boot 一併提供，無 CORS。以 `fetch + async/await` 呼叫 API，按鈕有 Loading 狀態、錯誤直接顯示在畫面。
- **後端**：`HealthLogController` 提供 REST API；業務邏輯（分類）放在 `DecisionTreeService`，資料存取放在 `HealthLogRepository`，分層清楚。
- **資料庫**：SQLite，啟動時依 `schema.sql` 自動建表；`DataSeeder` 在資料為空時種入 90 天規律資料。
- **DM/ML**：`DecisionTreeService` 的多層決策樹；`risk_level` 由決策樹計算後寫入，非種子資料。

---

## 決策樹結構（多層判斷）

```
睡眠時數
├─ ≥7 充足 ── 步數 ≥6000 ── 心情≥5 → 低 / 心情≤4 → 中
│             步數 4000~6000 ── 心情≥6 → 低 / 否 → 中
│             步數 <4000 → 中
├─ 6~7 普通 ── 步數 ≥6000 ── 心情≥6 → 低 / 否 → 中
│             步數 4000~6000 ── 心情≥5 → 中 / 否 → 高
│             步數 <4000 ── 心情≥5 → 中 / 否 → 高
└─ <6 不足 ── 步數 ≥6000 ── 心情≥6 → 中 / 否 → 高
              步數 <6000 ── 心情≥5 → 中 / 否 → 高
```

關鍵：這是**多層**判斷（先睡眠、再步數、再心情），而非單一 if。能正確處理「步數正常但心情差」這類中間情況（→ 中風險）。
`GET /health-logs/risk` 會回傳完整決策路徑，前端在風險徽章下方逐層顯示。

---

## API

| 方法 | 路徑 | 用途 |
|------|------|------|
| GET | `/health-logs` | 取得所有健康日誌 |
| POST | `/health-logs` | 新增一筆（自動計算 risk_level） |
| PUT | `/health-logs/{id}` | 修改指定日誌（重算 risk_level） |
| DELETE | `/health-logs/{id}` | 刪除指定日誌 |
| GET | `/health-logs/risk` | 回傳最新一筆的風險等級 + 決策路徑 |
| GET | `/health-logs/info-gain` | 進階加分：對目前資料計算資訊增益 |

請求/回應範例（POST）：

```json
// 請求
{ "logDate": "2026-06-18", "sleepHours": 5.2, "steps": 2800, "moodScore": 3 }
// 回應
{ "id": 91, "logDate": "2026-06-18", "sleepHours": 5.2, "steps": 2800, "moodScore": 3, "riskLevel": "高" }
```

---

## 進階加分：資訊增益（Information Gain / C4.5）

`GET /health-logs/info-gain` 以決策樹判定的風險為標籤，對三個特徵實際計算**資訊增益**：

1. 計算原始資料的夏農熵 `entropy = -Σ p_i·log2(p_i)`。
2. 對每個連續特徵掃描相鄰值的中點作為候選門檻（C4.5 連續屬性二分切割）。
3. 取資訊增益最大的門檻，並把**資訊增益最高的特徵當作根節點**。

這比直接套用預設門檻更貼近課堂教過的 C4.5 原理，前端「進階分析」面板可一鍵展示。

---

## DM/ML 速記（口頭答辯）

- **DM ⊂ ML ⊂ AI**：AI 模擬人類智慧，ML 從資料學規則，DM 從資料挖模式。
- **決策樹（ID3 / C4.5）**：內部節點測屬性、葉節點是類別，用**資訊增益 / entropy** 選分裂屬性；C4.5 比 ID3 多了連續值處理、缺值處理與剪枝；可轉成 IF-THEN 規則。
- **為何用決策樹而非單一規則**：決策樹是「先判斷一個特徵，再依結果判斷下一個」的多層結構，能處理特徵間的交互（如步數正常但心情差），這是它與單純規則最大的差別。
- **評估指標**：分類常用 Accuracy / Precision / Recall / F1；本題以資訊增益驗證特徵切分的有效性。

---

## 本機執行

```bash
mvn spring-boot:run
# 開啟 http://localhost:8080
```

需求：JDK 17+、Maven。首次啟動會自動建表並種入 90 天資料。

## 部署（Railway）

1. 推上 GitHub（Public）。
2. Railway → New Project → Deploy from GitHub repo，選此 repo。
3. Railway 偵測 `Dockerfile` 自動建置；`server.port=${PORT:8080}` 已對應平台注入的 PORT。
4. Settings → Networking → Generate Domain，取得 Live Demo URL。

> SQLite 在每次重新部署會清空（正常）；Demo 現場新增幾筆即可，或直接用啟動時種入的 90 天資料。

---

## 繳交前資料品質自我檢查

- 打開資料庫（或 `GET /health-logs`）確認**規律確實存在**：高風險組睡眠/步數/心情明顯偏低。
- 確認**三種風險等級都有足夠案例**（高約 25、中約 40、低約 25）讓每個分支都有資料。
- 由於本題無外鍵，無需檢查 FK；單表結構對應 `health_logs` 規格。
