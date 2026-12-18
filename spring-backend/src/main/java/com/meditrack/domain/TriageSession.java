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
@Table(name = "triage_sessions")
public class TriageSession {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "patient_id")
    private Integer patientId;   // nullable: anonymous triage is allowed

    @Column(nullable = false, columnDefinition = "TEXT")
    private String symptoms;

    @Column(name = "rag_response", columnDefinition = "TEXT")
    private String ragResponse;

    @Column(name = "urgency_level", nullable = false)
    private String urgencyLevel;   // ENUM('routine','soon','urgent','emergency')

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "retrieved_docs")
    private List<Map<String, Object>> retrievedDocs;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "session_metadata")
    private Map<String, Object> sessionMetadata;

    @Generated(event = EventType.INSERT)
    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    public Integer getId() { return id; }
    public Integer getPatientId() { return patientId; }
    public void setPatientId(Integer v) { this.patientId = v; }
    public String getSymptoms() { return symptoms; }
    public void setSymptoms(String v) { this.symptoms = v; }
    public String getRagResponse() { return ragResponse; }
    public void setRagResponse(String v) { this.ragResponse = v; }
    public String getUrgencyLevel() { return urgencyLevel; }
    public void setUrgencyLevel(String v) { this.urgencyLevel = v; }
    public List<Map<String, Object>> getRetrievedDocs() { return retrievedDocs; }
    public void setRetrievedDocs(List<Map<String, Object>> v) { this.retrievedDocs = v; }
    public Map<String, Object> getSessionMetadata() { return sessionMetadata; }
    public void setSessionMetadata(Map<String, Object> v) { this.sessionMetadata = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
