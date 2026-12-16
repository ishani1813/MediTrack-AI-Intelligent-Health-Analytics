package com.meditrack.dto;

import com.meditrack.domain.Patient;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.LocalDateTime;
import java.util.Map;

public final class PatientDtos {
    private PatientDtos() {}

    public record PatientCreate(
            @NotNull @Min(0) @Max(150) Integer age,
            @NotNull @Pattern(regexp = "^(male|female|other)$") String gender,
            String bloodGroup,
            String contactNumber,
            String address,
            Map<String, Object> medicalHistory) {}

    public record PatientResponse(
            Integer id, String patientCode, Integer age, String gender, String bloodGroup,
            String contactNumber, String address, Map<String, Object> medicalHistory,
            LocalDateTime createdAt) {
        public static PatientResponse from(Patient p) {
            return new PatientResponse(p.getId(), p.getPatientCode(), p.getAge(), p.getGender(),
                    p.getBloodGroup(), p.getContactNumber(), p.getAddress(), p.getMedicalHistory(),
                    p.getCreatedAt());
        }
    }
}
