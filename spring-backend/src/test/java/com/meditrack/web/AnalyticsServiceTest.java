package com.meditrack.web;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AnalyticsServiceTest {
    @Test
    void ageBracketsMatchPythonVersion() {
        assertEquals("18-29", AnalyticsService.ageBracket(25));
        assertEquals("30-44", AnalyticsService.ageBracket(30));
        assertEquals("30-44", AnalyticsService.ageBracket(44));
        assertEquals("45-59", AnalyticsService.ageBracket(45));
        assertEquals("60-74", AnalyticsService.ageBracket(74));
        assertEquals("75+", AnalyticsService.ageBracket(75));
    }

    @Test
    void topFactorsAverageAbsoluteShapOverAllPredictions() {
        var p1 = List.<Map<String, Object>>of(
                Map.of("feature", "Systolic BP", "shap_value", 0.8),
                Map.of("feature", "O2", "shap_value", -1.0));
        var p2 = List.<Map<String, Object>>of(Map.of("feature", "Systolic BP", "shap_value", 0.4));
        List<Map<String, Object>> top = AnalyticsService.topFactors(List.of(p1, p2));
        assertEquals("Systolic BP", top.get(0).get("feature"));   // (0.8 + 0.4) / 2 = 0.6
        assertEquals(0.6, (Double) top.get(0).get("avg_shap"), 1e-9);
        assertEquals("O2", top.get(1).get("feature"));             // |-1.0| / 2 = 0.5
        assertEquals(0.5, (Double) top.get(1).get("avg_shap"), 1e-9);
    }

    @Test
    void emptyInputGivesEmptyList() {
        assertTrue(AnalyticsService.topFactors(List.of()).isEmpty());
    }
}
