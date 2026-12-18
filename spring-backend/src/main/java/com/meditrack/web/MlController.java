package com.meditrack.web;

import com.meditrack.dto.MlDtos.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/** /predict/* and /triage/*: any authenticated user, same as the FastAPI routes. */
@Validated
@RestController
public class MlController {
    private final MlService service;
    private final PatientAccess access;

    public MlController(MlService service, PatientAccess access) {
        this.service = service;
        this.access = access;
    }

    @PostMapping("/predict/risk")
    public PredictResponse risk(@Valid @RequestBody PredictRequest body, Authentication auth) {
        access.require(auth, body.patientId());
        return service.predict(body);
    }

    // Staff may read any patient's history; a 'patient' user only their own.
    @GetMapping("/predict/history/{patientId}")
    public List<PredictionHistoryItem> history(@PathVariable Integer patientId,
                                               @RequestParam(defaultValue = "10") @Min(1) @Max(100) int limit,
                                               Authentication auth) {
        access.require(auth, patientId);
        return service.history(patientId, limit);
    }

    @PostMapping("/triage/symptom")
    public TriageResponse triage(@Valid @RequestBody TriageRequest body, Authentication auth) {
        if (body.patientId() != null) access.require(auth, body.patientId());
        return service.triage(body);
    }
}
