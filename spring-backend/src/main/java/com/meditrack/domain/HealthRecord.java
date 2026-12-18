package com.meditrack.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;
import java.time.LocalDateTime;

@Entity
@Table(name = "health_records")
public class HealthRecord {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    // Plain FK ids instead of @ManyToOne: the API never needs the parent object,
    // so this avoids lazy-loading surprises and N+1 queries.
    @Column(name = "patient_id", nullable = false)
    private Integer patientId;

    @Column(name = "recorded_by")
    private Integer recordedBy;

    @Column(name = "blood_pressure_systolic") private Integer bloodPressureSystolic;
    @Column(name = "blood_pressure_diastolic") private Integer bloodPressureDiastolic;
    @Column(name = "heart_rate") private Integer heartRate;
    @Column(name = "blood_glucose") private Double bloodGlucose;
    private Double bmi;
    @Column(name = "cholesterol_total") private Double cholesterolTotal;
    @Column(name = "cholesterol_hdl") private Double cholesterolHdl;
    @Column(name = "cholesterol_ldl") private Double cholesterolLdl;
    private Double hemoglobin;
    private Double temperature;
    @Column(name = "oxygen_saturation") private Double oxygenSaturation;
    @Column(columnDefinition = "TEXT") private String notes;

    @Generated(event = EventType.INSERT)
    @Column(name = "recorded_at", insertable = false, updatable = false)
    private LocalDateTime recordedAt;

    public Integer getId() { return id; }
    public Integer getPatientId() { return patientId; }
    public void setPatientId(Integer v) { this.patientId = v; }
    public Integer getRecordedBy() { return recordedBy; }
    public void setRecordedBy(Integer v) { this.recordedBy = v; }
    public Integer getBloodPressureSystolic() { return bloodPressureSystolic; }
    public void setBloodPressureSystolic(Integer v) { this.bloodPressureSystolic = v; }
    public Integer getBloodPressureDiastolic() { return bloodPressureDiastolic; }
    public void setBloodPressureDiastolic(Integer v) { this.bloodPressureDiastolic = v; }
    public Integer getHeartRate() { return heartRate; }
    public void setHeartRate(Integer v) { this.heartRate = v; }
    public Double getBloodGlucose() { return bloodGlucose; }
    public void setBloodGlucose(Double v) { this.bloodGlucose = v; }
    public Double getBmi() { return bmi; }
    public void setBmi(Double v) { this.bmi = v; }
    public Double getCholesterolTotal() { return cholesterolTotal; }
    public void setCholesterolTotal(Double v) { this.cholesterolTotal = v; }
    public Double getCholesterolHdl() { return cholesterolHdl; }
    public void setCholesterolHdl(Double v) { this.cholesterolHdl = v; }
    public Double getCholesterolLdl() { return cholesterolLdl; }
    public void setCholesterolLdl(Double v) { this.cholesterolLdl = v; }
    public Double getHemoglobin() { return hemoglobin; }
    public void setHemoglobin(Double v) { this.hemoglobin = v; }
    public Double getTemperature() { return temperature; }
    public void setTemperature(Double v) { this.temperature = v; }
    public Double getOxygenSaturation() { return oxygenSaturation; }
    public void setOxygenSaturation(Double v) { this.oxygenSaturation = v; }
    public String getNotes() { return notes; }
    public void setNotes(String v) { this.notes = v; }
    public LocalDateTime getRecordedAt() { return recordedAt; }
}
