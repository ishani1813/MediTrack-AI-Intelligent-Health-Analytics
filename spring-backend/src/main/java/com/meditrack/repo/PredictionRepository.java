package com.meditrack.repo;

import com.meditrack.domain.Prediction;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PredictionRepository extends JpaRepository<Prediction, Integer> {
    List<Prediction> findByPatientIdOrderByCreatedAtDesc(Integer patientId, Pageable pageable);

    List<Prediction> findTop100ByTopRiskFactorsIsNotNullOrderByCreatedAtDesc();
}
