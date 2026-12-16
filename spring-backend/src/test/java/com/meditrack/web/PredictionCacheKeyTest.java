package com.meditrack.web;

import static org.junit.jupiter.api.Assertions.*;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PredictionCacheKeyTest {
    @Test
    void sameFeaturesInAnyOrderGiveSameKey() {
        Map<String, Object> a = new LinkedHashMap<>();
        a.put("age", 45); a.put("heart_rate", 80);
        Map<String, Object> b = new LinkedHashMap<>();
        b.put("heart_rate", 80); b.put("age", 45);
        assertEquals(PredictionCache.key(1, a), PredictionCache.key(1, b));
    }

    @Test
    void differentPatientOrFeaturesGiveDifferentKeys() {
        Map<String, Object> a = Map.of("age", 45);
        assertNotEquals(PredictionCache.key(1, a), PredictionCache.key(2, a));
        assertNotEquals(PredictionCache.key(1, a), PredictionCache.key(1, Map.of("age", 46)));
    }
}
