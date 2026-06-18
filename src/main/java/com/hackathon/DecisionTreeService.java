package com.hackathon;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

// DM/ML 核心：以「多層決策樹」對健康風險做分類。
// 樹的層次：睡眠時數 -> 步數 -> 心情分數 -> 風險等級（低 / 中 / 高）。
@Service
public class DecisionTreeService {

    // ===== 決策樹門檻值（核心使用；進階做法可由資訊增益重新推導）=====
    private static final double SLEEP_OK = 7.0;   // >= 7 睡眠充足
    private static final double SLEEP_LOW = 6.0;  // <  6 睡眠不足（6~7 視為普通）
    private static final int STEPS_OK = 6000;     // >= 6000 步數充足
    private static final int STEPS_LOW = 4000;    // <  4000 步數偏少（4000~6000 視為普通）
    private static final int MOOD_OK = 6;         // >= 6 心情良好
    private static final int MOOD_LOW = 5;        // <= 4 心情低落（5 視為普通）

    // 多層決策樹分類：先看睡眠，再依結果看步數，再看心情。
    // 注意中間情況的處理，例如「睡眠步數正常但心情差」會被判為中風險而非低風險。
    public String classify(double sleep, int steps, int mood) {
        if (sleep >= SLEEP_OK) {                         // 睡眠充足
            if (steps >= STEPS_OK) {                     //   步數充足
                if (mood >= MOOD_LOW) return "低";        //     心情普通以上 -> 低
                return "中";                              //     步數正常但心情差 -> 中
            } else if (steps >= STEPS_LOW) {             //   步數普通
                if (mood >= MOOD_OK) return "低";
                return "中";
            } else {                                     //   步數偏少
                return "中";
            }
        } else if (sleep >= SLEEP_LOW) {                 // 睡眠普通 (6~7)
            if (steps >= STEPS_OK) {                     //   步數充足
                if (mood >= MOOD_OK) return "低";
                return "中";
            } else if (steps >= STEPS_LOW) {             //   步數普通
                if (mood >= MOOD_LOW) return "中";
                return "高";                              //     普通睡眠+普通步數+差心情 -> 高
            } else {                                     //   步數偏少
                if (mood >= MOOD_LOW) return "中";
                return "高";
            }
        } else {                                         // 睡眠不足 (<6)
            if (steps >= STEPS_OK) {                     //   步數充足
                if (mood >= MOOD_OK) return "中";
                return "高";
            } else if (steps >= STEPS_LOW) {             //   步數普通
                if (mood >= MOOD_OK) return "中";
                return "高";
            } else {                                     //   步數偏少
                if (mood >= MOOD_LOW) return "中";
                return "高";                              //     全部偏差 -> 高
            }
        }
    }

    // 分類 + 逐層決策路徑（給前端徽章與口頭答辯，證明是「多層」判斷）
    public Map<String, Object> classifyWithPath(double sleep, int steps, int mood) {
        List<String> path = new ArrayList<>();

        if (sleep >= SLEEP_OK) path.add("睡眠 " + sleep + " 小時 ≥ 7 → 睡眠充足");
        else if (sleep >= SLEEP_LOW) path.add("睡眠 " + sleep + " 小時介於 6~7 → 睡眠普通");
        else path.add("睡眠 " + sleep + " 小時 < 6 → 睡眠不足");

        if (steps >= STEPS_OK) path.add("步數 " + steps + " ≥ 6000 → 步數充足");
        else if (steps >= STEPS_LOW) path.add("步數 " + steps + " 介於 4000~6000 → 步數普通");
        else path.add("步數 " + steps + " < 4000 → 步數偏少");

        if (mood >= MOOD_OK) path.add("心情 " + mood + " 分 ≥ 6 → 心情良好");
        else if (mood >= MOOD_LOW) path.add("心情 " + mood + " 分 = 5 → 心情普通");
        else path.add("心情 " + mood + " 分 ≤ 4 → 心情低落");

        String risk = classify(sleep, steps, mood);
        path.add("綜合多層判定 → " + risk + " 風險");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("riskLevel", risk);
        result.put("sleepHours", sleep);
        result.put("steps", steps);
        result.put("moodScore", mood);
        result.put("path", path);
        return result;
    }

    // ===== 進階做法（加分）：資訊增益 Information Gain =====
    // 以決策樹判定的風險等級為標籤，對三個特徵實際計算資訊增益，
    // 找出最該優先切分的特徵（= 根節點）與最佳門檻值，即 C4.5 連續屬性二分切割的原理。
    public Map<String, Object> infoGain(List<HealthLog> logs) {
        List<String> labels = new ArrayList<>();
        List<Double> sleepVals = new ArrayList<>();
        List<Double> stepVals = new ArrayList<>();
        List<Double> moodVals = new ArrayList<>();
        for (HealthLog h : logs) {
            labels.add(classify(h.sleepHours(), h.steps(), h.moodScore()));
            sleepVals.add(h.sleepHours());
            stepVals.add((double) h.steps());
            moodVals.add((double) h.moodScore());
        }
        double baseEntropy = entropy(labels);

        Map<String, Object> sleepGain = bestSplit(sleepVals, labels, baseEntropy);
        Map<String, Object> stepsGain = bestSplit(stepVals, labels, baseEntropy);
        Map<String, Object> moodGain = bestSplit(moodVals, labels, baseEntropy);

        String rootFeature = "睡眠時數";
        double best = ((Number) sleepGain.get("infoGain")).doubleValue();
        double stepsG = ((Number) stepsGain.get("infoGain")).doubleValue();
        double moodG = ((Number) moodGain.get("infoGain")).doubleValue();
        if (stepsG > best) { best = stepsG; rootFeature = "步數"; }
        if (moodG > best) { rootFeature = "心情分數"; }

        Map<String, Object> features = new LinkedHashMap<>();
        features.put("睡眠時數", sleepGain);
        features.put("步數", stepsGain);
        features.put("心情分數", moodGain);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("totalSamples", logs.size());
        result.put("baseEntropy", round(baseEntropy));
        result.put("features", features);
        result.put("recommendedRoot", rootFeature);
        result.put("note", "資訊增益最高的特徵最適合作為決策樹的優先切分（根節點），此即 C4.5 選擇分裂屬性的原理。");
        return result;
    }

    // 對單一連續特徵，掃描相鄰值的中點作為候選門檻，回傳資訊增益最大的切點。
    private Map<String, Object> bestSplit(List<Double> values, List<String> labels, double baseEntropy) {
        List<Double> distinct = new ArrayList<>(new TreeSet<>(values));
        double bestGain = 0;
        double bestThreshold = distinct.isEmpty() ? 0 : distinct.get(0);

        for (int i = 0; i < distinct.size() - 1; i++) {
            double threshold = (distinct.get(i) + distinct.get(i + 1)) / 2.0;
            List<String> left = new ArrayList<>();
            List<String> right = new ArrayList<>();
            for (int j = 0; j < values.size(); j++) {
                if (values.get(j) < threshold) left.add(labels.get(j));
                else right.add(labels.get(j));
            }
            double weighted = (left.size() * entropy(left) + right.size() * entropy(right)) / values.size();
            double gain = baseEntropy - weighted;
            if (gain > bestGain) {
                bestGain = gain;
                bestThreshold = threshold;
            }
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("bestThreshold", round(bestThreshold));
        m.put("infoGain", round(bestGain));
        return m;
    }

    // 夏農熵 entropy = -Σ p_i log2(p_i)
    private double entropy(List<String> labels) {
        if (labels.isEmpty()) return 0;
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String l : labels) counts.merge(l, 1, Integer::sum);
        double e = 0;
        for (int c : counts.values()) {
            double p = (double) c / labels.size();
            e -= p * (Math.log(p) / Math.log(2));
        }
        return e;
    }

    private double round(double v) {
        return Math.round(v * 1000.0) / 1000.0;
    }
}
