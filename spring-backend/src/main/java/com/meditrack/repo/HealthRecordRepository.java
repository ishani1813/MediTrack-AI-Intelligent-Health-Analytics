package com.meditrack.repo;

import com.meditrack.domain.HealthRecord;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HealthRecordRepository extends JpaRepository<HealthRecord, Integer> {
    List<HealthRecord> findByPatientIdOrderByRecordedAtDesc(Integer patientId, Pageable pageable);
}
