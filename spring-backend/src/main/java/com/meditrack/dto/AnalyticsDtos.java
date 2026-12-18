package com.meditrack.dto;

import java.util.List;
import java.util.Map;

public final class AnalyticsDtos {
    private AnalyticsDtos() {}

    public record DashboardStats(int totalPatients, int recordsThisMonth, int highRiskCount,
                                 double avgRiskScore, int triageSessionsToday) {}

    public record RiskDistribution(int low, int medium, int high, int critical) {}

    public record TrendPoint(String date, double value, String label) {}

    /** Same shape as FastAPI's DashboardResponse. */
    public record DashboardResponse(DashboardStats stats, RiskDistribution riskDistribution,
                                    List<TrendPoint> riskTrend,
                                    List<Map<String, Object>> topRiskFactorsGlobal,
                                    List<Object> recentPredictions) {}

    public record CohortResponse(Map<String, Map<String, Integer>> cohorts) {}
}
