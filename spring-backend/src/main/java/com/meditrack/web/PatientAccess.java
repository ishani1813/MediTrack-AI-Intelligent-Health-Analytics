package com.meditrack.web;

import com.meditrack.error.ApiException;
import com.meditrack.repo.PatientRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

/**
 * Per-patient authorization. Role checks (@PreAuthorize) decide which kind of user may call an endpoint;
 * this decides whether they may see THIS patient. Staff (doctor, admin) may access any patient, a
 * 'patient' user only the record linked to them (patients.user_id = their user id).
 */
@Component
public class PatientAccess {
    private final PatientRepository patients;

    public PatientAccess(PatientRepository patients) { this.patients = patients; }

    public void require(Authentication auth, Integer patientId) {
        if (hasRole(auth, "ROLE_DOCTOR") || hasRole(auth, "ROLE_ADMIN")) return;
        boolean owner = hasRole(auth, "ROLE_PATIENT")
                && patients.findById(patientId)
                        .map(p -> p.getUserId() != null && String.valueOf(p.getUserId()).equals(auth.getName()))
                        .orElse(false);
        if (!owner) {
            // Same answer whether the patient exists or not, so ids cannot be probed.
            throw new ApiException(HttpStatus.FORBIDDEN, "Not allowed to access this patient");
        }
    }

    private static boolean hasRole(Authentication auth, String role) {
        return auth.getAuthorities().stream().anyMatch(a -> role.equals(a.getAuthority()));
    }
}
