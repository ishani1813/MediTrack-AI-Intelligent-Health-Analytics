package com.meditrack.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.hibernate.annotations.Generated;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.generator.EventType;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "predictions")
public class Prediction {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "patient_id", nullable = false)
    private Integer patientId;

    @Column(name = "health_record_id")
    private Integer healthRecordId;

    @Column(name = "risk_score", nullable = false)
    private Double riskScore;

    @Column(name = "risk_level", nullable = false)
    private String riskLevel;   // ENUM('low','medium','high','critical')

    @Column(name = "model_version", nullable = false)
    private String modelVersion;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "shap_values")
    private Map<String, Object> shapValues;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "top_risk_factors")
    private List<Map<String, Object>> topRiskFactors;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "prediction_metadata")
    private Map<String, Object> predictionMetadata;

    @Generated(event = EventType.INSERT)
    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    public Integer getId() { return id; }
    public Integer getPatientId() { return patientId; }
    public void setPatientId(Integer v) { this.patientId = v; }
    public Integer getHealthRecordId() { return healthRecordId; }
    public void setHealthRecordId(Integer v) { this.healthRecordId = v; }
    public Double getRiskScore() { return riskScore; }
    public void setRiskScore(Double v) { this.riskScore = v; }
    public String getRiskLevel() { return riskLevel; }
    public void setRiskLevel(String v) { this.riskLevel = v; }
    public String getModelVersion() { return modelVersion; }
    public void setModelVersion(String v) { this.modelVersion = v; }
    public Map<String, Object> getShapValues() { return shapValues; }
    public void setShapValues(Map<String, Object> v) { this.shapValues = v; }
    public List<Map<String, Object>> getTopRiskFactors() { return topRiskFactors; }
    public void setTopRiskFactors(List<Map<String, Object>> v) { this.topRiskFactors = v; }
    public Map<String, Object> getPredictionMetadata() { return predictionMetadata; }
    public void setPredictionMetadata(Map<String, Object> v) { this.predictionMetadata = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
