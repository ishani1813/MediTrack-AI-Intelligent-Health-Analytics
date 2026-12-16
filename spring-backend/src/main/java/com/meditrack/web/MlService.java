package com.meditrack.web;

import com.meditrack.domain.HealthRecord;
import com.meditrack.domain.Patient;
import com.meditrack.domain.Prediction;
import com.meditrack.domain.TriageSession;
import com.meditrack.dto.MlDtos.*;
import com.meditrack.error.ApiException;
import com.meditrack.repo.HealthRecordRepository;
import com.meditrack.repo.PatientRepository;
import com.meditrack.repo.PredictionRepository;
import com.meditrack.repo.TriageSessionRepository;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Orchestrates prediction and triage. The slow Python call is deliberately made OUTSIDE any
 * database transaction, so a slow model never holds a DB connection open.
 */
@Service
public class MlService {
    private final PatientRepository patients;
    private final HealthRecordRepository records;
    private final PredictionRepository predictions;
    private final TriageSessionRepository sessions;
    private final MlClient ml;
    private final PredictionCache cache;
    private final TransactionTemplate tx;

    public MlService(PatientRepository patients, HealthRecordRepository records, PredictionRepository predictions,
                     TriageSessionRepository sessions, MlClient ml, PredictionCache cache, TransactionTemplate tx) {
        this.patients = patients;
        this.records = records;
        this.predictions = predictions;
        this.sessions = sessions;
        this.ml = ml;
        this.cache = cache;
        this.tx = tx;
    }

    public PredictResponse predict(PredictRequest req) {
        Patient patient = patients.findById(req.patientId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Patient not found"));

        Map<String, Object> features = new LinkedHashMap<>();
        if (req.healthRecordId() != null) {
            HealthRecord r = records.findById(req.healthRecordId())
                    .filter(found -> found.getPatientId().equals(req.patientId()))   // stricter than FastAPI: record must belong to the patient
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Health record not found"));
            features.put("age", patient.getAge());
            features.put("blood_pressure_systolic", r.getBloodPressureSystolic());
            features.put("blood_pressure_diastolic", r.getBloodPressureDiastolic());
            features.put("heart_rate", r.getHeartRate());
            features.put("blood_glucose", r.getBloodGlucose());
            features.put("bmi", r.getBmi());
            features.put("cholesterol_total", r.getCholesterolTotal());
            features.put("cholesterol_hdl", r.getCholesterolHdl());
            features.put("cholesterol_ldl", r.getCholesterolLdl());
            features.put("hemoglobin", r.getHemoglobin());
            features.put("oxygen_saturation", r.getOxygenSaturation());
        } else {
            features.put("age", req.age() != null ? req.age() : patient.getAge());
            features.put("blood_pressure_systolic", req.bloodPressureSystolic());
            features.put("blood_pressure_diastolic", req.bloodPressureDiastolic());
            features.put("heart_rate", req.heartRate());
            features.put("blood_glucose", req.bloodGlucose());
            features.put("bmi", req.bmi());
            features.put("cholesterol_total", req.cholesterolTotal());
            features.put("cholesterol_hdl", req.cholesterolHdl());
            features.put("cholesterol_ldl", req.cholesterolLdl());
            features.put("hemoglobin", req.hemoglobin());
            features.put("oxygen_saturation", req.oxygenSaturation());
        }

        String cacheKey = PredictionCache.key(req.patientId(), features);
        Optional<PredictResponse> hit = cache.get(cacheKey);
        if (hit.isPresent()) return hit.get().withCached(true);

        Map<String, Object> result = ml.predict(features);   // network call, no DB transaction open

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> factors = (List<Map<String, Object>>) result.get("top_risk_factors");
        Map<String, Object> shapValues = new HashMap<>();
        for (Map<String, Object> f : factors) shapValues.put((String) f.get("feature"), f.get("shap_value"));

        Prediction saved = tx.execute(status -> {
            Prediction p = new Prediction();
            p.setPatientId(req.patientId());
            p.setHealthRecordId(req.healthRecordId());
            p.setRiskScore(((Number) result.get("risk_score")).doubleValue());
            p.setRiskLevel((String) result.get("risk_level"));
            p.setModelVersion((String) result.get("model_version"));
            p.setShapValues(shapValues);
            p.setTopRiskFactors(factors);
            p.setPredictionMetadata(Map.of("confidence", result.get("confidence")));
            return predictions.saveAndFlush(p);
        });

        @SuppressWarnings("unchecked")
        Map<String, Object> shapSummary = (Map<String, Object>) result.get("shap_summary");
        PredictResponse response = new PredictResponse(saved.getId(), req.patientId(),
                saved.getRiskScore(), saved.getRiskLevel(), ((Number) result.get("confidence")).doubleValue(),
                factors, shapSummary, saved.getModelVersion(), (String) result.get("recommendation"), false);
        cache.put(cacheKey, response);
        return response;
    }

    public List<PredictionHistoryItem> history(Integer patientId, int limit) {
        return predictions.findByPatientIdOrderByCreatedAtDesc(patientId, PageRequest.of(0, limit))
                .stream().map(PredictionHistoryItem::from).toList();
    }

    public TriageResponse triage(TriageRequest req) {
        Map<String, Object> body = new HashMap<>();
        body.put("symptoms", req.symptoms());
        body.put("patient_age", req.patientAge());
        body.put("patient_gender", req.patientGender());
        body.put("medical_history", req.medicalHistory() == null ? List.of() : req.medicalHistory());

        Map<String, Object> result = ml.triage(body);   // network call, no DB transaction open

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> refs = (List<Map<String, Object>>) result.getOrDefault("retrieved_references", List.of());
        TriageSession saved = tx.execute(status -> {
            TriageSession s = new TriageSession();
            s.setPatientId(req.patientId());
            s.setSymptoms(req.symptoms());
            s.setRagResponse((String) result.get("ai_assessment"));
            s.setUrgencyLevel((String) result.get("urgency_level"));
            s.setRetrievedDocs(refs);
            Map<String, Object> meta = new HashMap<>();
            meta.put("patient_age", req.patientAge());
            meta.put("patient_gender", req.patientGender());
            s.setSessionMetadata(meta);
            return sessions.saveAndFlush(s);
        });

        @SuppressWarnings("unchecked")
        List<String> conditions = (List<String>) result.get("possible_conditions");
        @SuppressWarnings("unchecked")
        List<String> actions = (List<String>) result.get("recommended_actions");
        return new TriageResponse(saved.getId(), saved.getUrgencyLevel(), (String) result.get("ai_assessment"),
                conditions, actions, refs,
                "This is an AI-assisted triage, not a medical diagnosis. Please consult a qualified physician.");
    }
}
