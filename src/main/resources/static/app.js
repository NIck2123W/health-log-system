// 全部資料以 fetch 串接後端 /health-logs API。無第三方函式庫。
const API = "/health-logs";
const state = { logs: [], editingId: null };

const $ = (id) => document.getElementById(id);

document.addEventListener("DOMContentLoaded", () => {
    $("logDate").value = localToday();
    $("submitBtn").addEventListener("click", submit);
    $("cancelBtn").addEventListener("click", cancelEdit);
    $("igBtn").addEventListener("click", loadInfoGain);
    $("logBody").addEventListener("click", onTableClick);
    loadAll();
    loadRisk();
});

function localToday() {
    const d = new Date();
    return new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0, 10);
}

// ===== 載入與渲染 =====
async function loadAll() {
    try {
        const res = await fetch(API);
        if (!res.ok) throw new Error("HTTP " + res.status);
        state.logs = await res.json();
        renderTable();
        renderChart();
    } catch (e) {
        showMsg("讀取紀錄失敗：" + e.message, "err");
    }
}

async function loadRisk() {
    const badge = $("riskBadge");
    try {
        const res = await fetch(API + "/risk");
        if (res.status === 204) {
            badge.className = "badge badge--empty";
            badge.textContent = "尚無資料";
            $("riskPath").innerHTML = "";
            $("riskDate").textContent = "";
            return;
        }
        if (!res.ok) throw new Error("HTTP " + res.status);
        const data = await res.json();
        badge.className = "badge badge--" + riskKey(data.riskLevel);
        badge.textContent = data.riskLevel + " 風險";
        $("riskDate").textContent = data.logDate ? "（" + data.logDate + "）" : "";
        $("riskPath").innerHTML = (data.path || [])
            .map((step) => `<li>${escapeHtml(step)}</li>`).join("");
    } catch (e) {
        badge.className = "badge badge--empty";
        badge.textContent = "讀取失敗";
    }
}

function renderTable() {
    const body = $("logBody");
    if (state.logs.length === 0) {
        body.innerHTML = `<tr><td colspan="6" class="caption">尚無紀錄，請在上方新增第一筆。</td></tr>`;
        return;
    }
    body.innerHTML = state.logs.map((log) => `
        <tr>
            <td>${escapeHtml(log.logDate)}</td>
            <td class="num">${log.sleepHours}</td>
            <td class="num">${log.steps}</td>
            <td class="num">${log.moodScore}</td>
            <td><span class="pill pill--${riskKey(log.riskLevel)}">${escapeHtml(log.riskLevel || "-")}</span></td>
            <td>
                <div class="row-actions">
                    <button class="link" data-act="edit" data-id="${log.id}">編輯</button>
                    <button class="link link--danger" data-act="del" data-id="${log.id}">刪除</button>
                </div>
            </td>
        </tr>`).join("");
}

// 純 SVG 折線圖：取最近 14 天，三個指標各自正規化後繪製。
function renderChart() {
    const box = $("chart");
    const recent = [...state.logs]
        .sort((a, b) => a.logDate.localeCompare(b.logDate))
        .slice(-14);
    if (recent.length < 2) {
        box.innerHTML = `<p class="caption">資料不足以繪製趨勢（至少需 2 筆）。</p>`;
        return;
    }
    const W = 600, H = 140, padX = 8, padY = 12;
    const x = (i) => padX + i * (W - 2 * padX) / (recent.length - 1);
    const y = (norm) => H - padY - norm * (H - 2 * padY);
    const line = (sel, max, color) => {
        const pts = recent.map((d, i) => `${x(i).toFixed(1)},${y(Math.min(sel(d) / max, 1)).toFixed(1)}`).join(" ");
        return `<polyline fill="none" stroke="${color}" stroke-width="2" stroke-linejoin="round" stroke-linecap="round" points="${pts}"/>`;
    };
    box.innerHTML = `<svg viewBox="0 0 ${W} ${H}" preserveAspectRatio="none" role="img" aria-label="健康指標趨勢">
        ${line((d) => d.sleepHours, 12, "#0E8FA8")}
        ${line((d) => d.steps, 12000, "#7B61FF")}
        ${line((d) => d.moodScore, 10, "#C98A00")}
    </svg>`;
}

// ===== 新增 / 編輯 / 刪除 =====
async function submit() {
    const payload = {
        logDate: $("logDate").value,
        sleepHours: parseFloat($("sleep").value),
        steps: parseInt($("steps").value, 10),
        moodScore: parseInt($("mood").value, 10),
    };
    if (!payload.logDate || isNaN(payload.sleepHours) || isNaN(payload.steps) || isNaN(payload.moodScore)) {
        showMsg("請完整填寫日期、睡眠、步數與心情。", "err");
        return;
    }
    const btn = $("submitBtn");
    btn.disabled = true;
    btn.textContent = "處理中…";
    try {
        const editing = state.editingId !== null;
        const res = await fetch(editing ? `${API}/${state.editingId}` : API, {
            method: editing ? "PUT" : "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify(payload),
        });
        if (!res.ok) throw new Error("HTTP " + res.status);
        showMsg(editing ? "已更新。" : "已新增。", "ok");
        cancelEdit();
        clearInputs();
        await loadAll();
        await loadRisk();
    } catch (e) {
        showMsg("送出失敗：" + e.message, "err");
    } finally {
        btn.disabled = false;
        btn.textContent = state.editingId !== null ? "更新紀錄" : "新增紀錄";
    }
}

function onTableClick(ev) {
    const target = ev.target.closest("button[data-act]");
    if (!target) return;
    const id = Number(target.dataset.id);
    if (target.dataset.act === "edit") startEdit(id);
    else if (target.dataset.act === "del") remove(id);
}

function startEdit(id) {
    const log = state.logs.find((l) => l.id === id);
    if (!log) return;
    state.editingId = id;
    $("logDate").value = log.logDate;
    $("sleep").value = log.sleepHours;
    $("steps").value = log.steps;
    $("mood").value = log.moodScore;
    $("submitBtn").textContent = "更新紀錄";
    $("cancelBtn").hidden = false;
    showMsg("編輯中：id " + id, "");
    window.scrollTo({ top: 0, behavior: "smooth" });
}

function cancelEdit() {
    state.editingId = null;
    $("submitBtn").textContent = "新增紀錄";
    $("cancelBtn").hidden = true;
}

async function remove(id) {
    if (!confirm("確定刪除這筆紀錄？")) return;
    try {
        const res = await fetch(`${API}/${id}`, { method: "DELETE" });
        if (!res.ok && res.status !== 204) throw new Error("HTTP " + res.status);
        if (state.editingId === id) cancelEdit();
        showMsg("已刪除。", "ok");
        await loadAll();
        await loadRisk();
    } catch (e) {
        showMsg("刪除失敗：" + e.message, "err");
    }
}

// ===== 進階加分：資訊增益 =====
async function loadInfoGain() {
    const out = $("igResult");
    const btn = $("igBtn");
    btn.disabled = true;
    out.innerHTML = `<p class="caption">計算中…</p>`;
    try {
        const res = await fetch(API + "/info-gain");
        if (!res.ok) throw new Error("HTTP " + res.status);
        const data = await res.json();
        const rows = Object.entries(data.features).map(([name, g]) => {
            const isRoot = name === data.recommendedRoot;
            return `<tr>
                <td>${isRoot ? `<span class="root-tag">${escapeHtml(name)} ★</span>` : escapeHtml(name)}</td>
                <td class="num">${g.bestThreshold}</td>
                <td class="num">${g.infoGain}</td>
            </tr>`;
        }).join("");
        out.innerHTML = `
            <table>
                <thead><tr><th>特徵</th><th class="num">最佳門檻</th><th class="num">資訊增益</th></tr></thead>
                <tbody>${rows}</tbody>
            </table>
            <p class="ig-note">樣本數 ${data.totalSamples}，原始熵 ${data.baseEntropy}。建議根節點：
                <span class="root-tag">${escapeHtml(data.recommendedRoot)}</span>。${escapeHtml(data.note)}</p>`;
    } catch (e) {
        out.innerHTML = `<p class="msg err">計算失敗：${escapeHtml(e.message)}</p>`;
    } finally {
        btn.disabled = false;
    }
}

// ===== 工具 =====
function riskKey(level) {
    if (level === "低") return "low";
    if (level === "中") return "mid";
    if (level === "高") return "high";
    return "empty";
}
function showMsg(text, type) {
    const el = $("formMsg");
    el.textContent = text;
    el.className = "msg " + (type || "");
}
function clearInputs() {
    $("sleep").value = "";
    $("steps").value = "";
    $("mood").value = "";
    $("logDate").value = localToday();
}
function escapeHtml(s) {
    return String(s ?? "").replace(/[&<>"']/g, (c) =>
        ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
}
