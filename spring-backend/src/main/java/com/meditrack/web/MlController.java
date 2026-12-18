package com.meditrack.web;

import com.meditrack.dto.MlDtos.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/** /predict/* and /triage/*: any authenticated user, same as the FastAPI routes. */
@Validated
@RestController
public class MlController {
    private final MlService service;

    public MlController(MlService service) { this.service = service; }

    @PostMapping("/predict/risk")
    public PredictResponse risk(@Valid @RequestBody PredictRequest body) {
        return service.predict(body);
    }

    // Parity with FastAPI: no ownership check. See README "Known issues" (IDOR).
    @GetMapping("/predict/history/{patientId}")
    public List<PredictionHistoryItem> history(@PathVariable Integer patientId,
                                               @RequestParam(defaultValue = "10") @Min(1) @Max(100) int limit) {
        return service.history(patientId, limit);
    }

    @PostMapping("/triage/symptom")
    public TriageResponse triage(@Valid @RequestBody TriageRequest body) {
        return service.triage(body);
    }
}
