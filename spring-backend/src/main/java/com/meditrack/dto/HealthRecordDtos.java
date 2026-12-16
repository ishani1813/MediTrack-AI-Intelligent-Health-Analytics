package com.meditrack.dto;

import com.meditrack.domain.HealthRecord;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.LocalDateTime;

public final class HealthRecordDtos {
    private HealthRecordDtos() {}

    // Ranges copied from backend/app/schemas/schemas.py (HealthRecordCreate)
    public record HealthRecordCreate(
            Integer patientId,   // the path variable wins; accepted so the existing frontend payload still works
            @Min(60) @Max(250) Integer bloodPressureSystolic,
            @Min(40) @Max(150) Integer bloodPressureDiastolic,
            @Min(30) @Max(220) Integer heartRate,
            @DecimalMin("0") @DecimalMax("600") Double bloodGlucose,
            @DecimalMin("10") @DecimalMax("70") Double bmi,
            Double cholesterolTotal,
            Double cholesterolHdl,
            Double cholesterolLdl,
            Double hemoglobin,
            @DecimalMin("32") @DecimalMax("43") Double temperature,
            @DecimalMin("50") @DecimalMax("100") Double oxygenSaturation,
            String notes) {}

    public record HealthRecordResponse(
            Integer id, Integer patientId, Integer bloodPressureSystolic, Integer bloodPressureDiastolic,
            Integer heartRate, Double bloodGlucose, Double bmi, Double cholesterolTotal,
            Double cholesterolHdl, Double cholesterolLdl, Double hemoglobin, Double temperature,
            Double oxygenSaturation, String notes, LocalDateTime recordedAt) {
        public static HealthRecordResponse from(HealthRecord r) {
            return new HealthRecordResponse(r.getId(), r.getPatientId(), r.getBloodPressureSystolic(),
                    r.getBloodPressureDiastolic(), r.getHeartRate(), r.getBloodGlucose(), r.getBmi(),
                    r.getCholesterolTotal(), r.getCholesterolHdl(), r.getCholesterolLdl(), r.getHemoglobin(),
                    r.getTemperature(), r.getOxygenSaturation(), r.getNotes(), r.getRecordedAt());
        }
    }
}
