package com.meditrack.repo;

import com.meditrack.domain.Patient;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PatientRepository extends JpaRepository<Patient, Integer> {
    boolean existsByPatientCode(String patientCode);
}
