package com.meditrack.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.meditrack.dto.AnalyticsDtos.*;
import com.meditrack.repo.PredictionRepository;
import jakarta.persistence.EntityManager;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Port of backend/app/api/routes/analytics.py. Plain aggregation queries; no model calls. */
@Service
@Transactional(readOnly = true)
public class AnalyticsService {
    private static final Logger log = LoggerFactory.getLogger(AnalyticsService.class);
    private static final String DASHBOARD_KEY = "spring:analytics:dashboard";
    private static final Duration DASHBOARD_TTL = Duration.ofSeconds(120);

    private final EntityManager em;
    private final PredictionRepository predictions;
    private final StringRedisTemplate redis;
    private final ObjectMapper mapper;

    public AnalyticsService(EntityManager em, PredictionRepository predictions,
                            StringRedisTemplate redis, ObjectMapper mapper) {
        this.em = em;
        this.predictions = predictions;
        this.redis = redis;
        this.mapper = mapper;
    }

    public DashboardResponse dashboard() {
        try {
            String cached = redis.opsForValue().get(DASHBOARD_KEY);
            if (cached != null) return mapper.readValue(cached, DashboardResponse.class);
        } catch (Exception e) {
            log.warn("Redis GET failed for dashboard: {}", e.getMessage());
        }

        // The database stores UTC timestamps, so compute "today" and "this month" in UTC too.
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        LocalDateTime monthStart = LocalDate.now(ZoneOffset.UTC).withDayOfMonth(1).atStartOfDay();
        LocalDateTime todayStart = LocalDate.now(ZoneOffset.UTC).atStartOfDay();

        int totalPatients = count("select count(p) from Patient p");
        int recordsThisMonth = em.createQuery(
                "select count(r) from HealthRecord r where r.recordedAt >= :since", Long.class)
                .setParameter("since", monthStart).getSingleResult().intValue();
        int highRisk = count("select count(p) from Prediction p where p.riskLevel in ('high','critical')");
        Double avg = em.createQuery("select avg(p.riskScore) from Prediction p", Double.class).getSingleResult();
        int triageToday = em.createQuery(
                "select count(t) from TriageSession t where t.createdAt >= :since", Long.class)
                .setParameter("since", todayStart).getSingleResult().intValue();

        Map<String, Integer> dist = new HashMap<>(Map.of("low", 0, "medium", 0, "high", 0, "critical", 0));
        for (Object[] row : em.createQuery(
                "select p.riskLevel, count(p) from Prediction p group by p.riskLevel", Object[].class).getResultList()) {
            dist.put(String.valueOf(row[0]), ((Number) row[1]).intValue());
        }

        @SuppressWarnings("unchecked")
        List<Object[]> trendRows = em.createNativeQuery(
                "select date(created_at), avg(risk_score) from predictions "
                        + "where created_at >= :since group by date(created_at) order by date(created_at)")
                .setParameter("since", now.minusDays(30)).getResultList();
        List<TrendPoint> trend = new ArrayList<>();
        for (Object[] row : trendRows) {
            trend.add(new TrendPoint(String.valueOf(row[0]), round(((Number) row[1]).doubleValue(), 3), null));
        }

        List<List<Map<String, Object>>> recentFactors = predictions
                .findTop100ByTopRiskFactorsIsNotNullOrderByCreatedAtDesc().stream()
                .map(p -> p.getTopRiskFactors()).toList();

        DashboardResponse response = new DashboardResponse(
                new DashboardStats(totalPatients, recordsThisMonth, highRisk,
                        round(avg == null ? 0.0 : avg, 3), triageToday),
                new RiskDistribution(dist.get("low"), dist.get("medium"), dist.get("high"), dist.get("critical")),
                trend, topFactors(recentFactors), List.of());

        try {
            redis.opsForValue().set(DASHBOARD_KEY, mapper.writeValueAsString(response), DASHBOARD_TTL);
        } catch (Exception e) {
            log.warn("Redis SET failed for dashboard: {}", e.getMessage());
        }
        return response;
    }

    public CohortResponse cohort() {
        Map<String, Map<String, Integer>> cohorts = new TreeMap<>();   // sorted: 18-29, 30-44, ...
        for (Object[] row : em.createQuery(
                "select p.age, pr.riskLevel, count(pr) from Prediction pr, Patient p "
                        + "where pr.patientId = p.id group by p.age, pr.riskLevel", Object[].class).getResultList()) {
            String bracket = ageBracket(((Number) row[0]).intValue());
            Map<String, Integer> levels = cohorts.computeIfAbsent(bracket,
                    k -> new LinkedHashMap<>(Map.of("low", 0, "medium", 0, "high", 0, "critical", 0)));
            levels.merge(String.valueOf(row[1]), ((Number) row[2]).intValue(), Integer::sum);
        }
        return new CohortResponse(cohorts);
    }

    private int count(String jpql) {
        return em.createQuery(jpql, Long.class).getSingleResult().intValue();
    }

    private static double round(double v, int places) {
        double f = Math.pow(10, places);
        return Math.round(v * f) / f;
    }

    static String ageBracket(int age) {
        if (age < 30) return "18-29";
        if (age < 45) return "30-44";
        if (age < 60) return "45-59";
        if (age < 75) return "60-74";
        return "75+";
    }

    /** Sum of |shap_value| per feature divided by the number of predictions, top 8 (as in the Python version). */
    static List<Map<String, Object>> topFactors(List<List<Map<String, Object>>> recent) {
        Map<String, Double> agg = new HashMap<>();
        for (List<Map<String, Object>> factors : recent) {
            if (factors == null) continue;
            for (Map<String, Object> f : factors) {
                Object name = f.get("feature");
                Object shap = f.get("shap_value");
                if (name instanceof String n && !n.isEmpty()) {
                    agg.merge(n, shap instanceof Number num ? Math.abs(num.doubleValue()) : 0.0, Double::sum);
                }
            }
        }
        int denominator = Math.max(recent.size(), 1);
        return agg.entrySet().stream()
                .map(e -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("feature", e.getKey());
                    m.put("avg_shap", round(e.getValue() / denominator, 4));
                    return m;
                })
                .sorted(Comparator.comparingDouble((Map<String, Object> m) -> (Double) m.get("avg_shap")).reversed())
                .limit(8)
                .toList();
    }
}
