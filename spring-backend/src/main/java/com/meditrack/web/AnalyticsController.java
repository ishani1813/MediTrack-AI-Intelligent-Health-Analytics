package com.meditrack.web;

import com.meditrack.dto.AnalyticsDtos.CohortResponse;
import com.meditrack.dto.AnalyticsDtos.DashboardResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/analytics")
@PreAuthorize("hasAnyRole('DOCTOR','ADMIN')")   // same as FastAPI's require_doctor_or_admin
public class AnalyticsController {
    private final AnalyticsService service;

    public AnalyticsController(AnalyticsService service) { this.service = service; }

    @GetMapping("/dashboard")
    public DashboardResponse dashboard() { return service.dashboard(); }

    @GetMapping("/cohort")
    public CohortResponse cohort() { return service.cohort(); }
}
