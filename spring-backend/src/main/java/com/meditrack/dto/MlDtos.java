package com.meditrack.dto;

import com.meditrack.domain.Prediction;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public final class MlDtos {
    private MlDtos() {}

    /** Same fields as the FastAPI PredictRequest. */
    public record PredictRequest(
            @NotNull Integer patientId,
            Integer healthRecordId,
            Integer age,
            Integer bloodPressureSystolic,
            Integer bloodPressureDiastolic,
            Integer heartRate,
            Double bloodGlucose,
            Double bmi,
            Double cholesterolTotal,
            Double cholesterolHdl,
            Double cholesterolLdl,
            Double hemoglobin,
            Double oxygenSaturation) {}

    /** top_risk_factors and shap_summary are passed through from Python as-is (keys already snake_case). */
    public record PredictResponse(
            Integer predictionId, Integer patientId, Double riskScore, String riskLevel, Double confidence,
            List<Map<String, Object>> topRiskFactors, Map<String, Object> shapSummary,
            String modelVersion, String recommendation, boolean cached) {
        public PredictResponse withCached(boolean value) {
            return new PredictResponse(predictionId, patientId, riskScore, riskLevel, confidence,
                    topRiskFactors, shapSummary, modelVersion, recommendation, value);
        }
    }

    public record PredictionHistoryItem(
            Integer id, Double riskScore, String riskLevel, String modelVersion,
            List<Map<String, Object>> topRiskFactors, LocalDateTime createdAt) {
        public static PredictionHistoryItem from(Prediction p) {
            return new PredictionHistoryItem(p.getId(), p.getRiskScore(), p.getRiskLevel(),
                    p.getModelVersion(), p.getTopRiskFactors(), p.getCreatedAt());
        }
    }

    public record TriageRequest(
            Integer patientId,
            @NotNull @Size(min = 5, max = 2000) String symptoms,
            Integer patientAge,
            String patientGender,
            List<String> medicalHistory) {}

    public record TriageResponse(
            Integer sessionId, String urgencyLevel, String aiAssessment,
            List<String> possibleConditions, List<String> recommendedActions,
            List<Map<String, Object>> retrievedReferences, String disclaimer) {}
}
