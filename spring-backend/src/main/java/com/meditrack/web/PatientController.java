package com.meditrack.web;

import com.meditrack.dto.HealthRecordDtos.HealthRecordCreate;
import com.meditrack.dto.HealthRecordDtos.HealthRecordResponse;
import com.meditrack.dto.PatientDtos.PatientCreate;
import com.meditrack.dto.PatientDtos.PatientResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * Paths keep FastAPI's trailing slash ("/patients/") because the React client calls them that way;
 * Spring 6 no longer matches "/patients" and "/patients/" interchangeably.
 * Role rules mirror the FastAPI dependencies exactly.
 */
@Validated
@RestController
@RequestMapping("/patients")
public class PatientController {
    private final PatientService service;
    private final PatientAccess access;

    public PatientController(PatientService service, PatientAccess access) {
        this.service = service;
        this.access = access;
    }

    @PostMapping("/")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('DOCTOR','ADMIN')")
    public PatientResponse create(@Valid @RequestBody PatientCreate body) {
        return PatientResponse.from(service.create(body));
    }

    @GetMapping("/")
    @PreAuthorize("hasAnyRole('DOCTOR','ADMIN')")
    public List<PatientResponse> list(@RequestParam(defaultValue = "0") @Min(0) int skip,
                                      @RequestParam(defaultValue = "50") @Max(200) int limit) {
        return service.list(skip, limit).stream().map(PatientResponse::from).toList();
    }

    // Staff may read any patient; a 'patient' user only their own linked record.
    @GetMapping("/{id}")
    public PatientResponse get(@PathVariable Integer id, Authentication auth) {
        access.require(auth, id);
        return PatientResponse.from(service.get(id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('DOCTOR','ADMIN')")
    public PatientResponse update(@PathVariable Integer id, @Valid @RequestBody PatientCreate body) {
        return PatientResponse.from(service.update(id, body));
    }

    @PostMapping("/{id}/records")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('DOCTOR','ADMIN')")
    public HealthRecordResponse addRecord(@PathVariable Integer id,
                                          @Valid @RequestBody HealthRecordCreate body,
                                          Authentication auth) {
        return HealthRecordResponse.from(service.addRecord(id, body, Integer.valueOf(auth.getName())));
    }

    @GetMapping("/{id}/records")
    public List<HealthRecordResponse> records(@PathVariable Integer id,
                                              @RequestParam(defaultValue = "20") @Max(100) int limit,
                                              Authentication auth) {
        access.require(auth, id);
        return service.listRecords(id, limit).stream().map(HealthRecordResponse::from).toList();
    }
}
