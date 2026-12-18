package com.meditrack.web;

import com.meditrack.domain.HealthRecord;
import com.meditrack.domain.Patient;
import com.meditrack.dto.HealthRecordDtos.HealthRecordCreate;
import com.meditrack.dto.PatientDtos.PatientCreate;
import com.meditrack.error.ApiException;
import com.meditrack.repo.HealthRecordRepository;
import com.meditrack.repo.PatientRepository;
import jakarta.persistence.EntityManager;
import java.security.SecureRandom;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class PatientService {
    private static final String CODE_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final PatientRepository patients;
    private final HealthRecordRepository records;
    private final EntityManager em;

    public PatientService(PatientRepository patients, HealthRecordRepository records, EntityManager em) {
        this.patients = patients;
        this.records = records;
        this.em = em;
    }

    private String generateCode() {
        String code;
        do {   // PT-XXXXXXX, retried on the (very unlikely) collision, unlike the Python version
            StringBuilder sb = new StringBuilder("PT-");
            for (int i = 0; i < 7; i++) sb.append(CODE_CHARS.charAt(RANDOM.nextInt(CODE_CHARS.length())));
            code = sb.toString();
        } while (patients.existsByPatientCode(code));
        return code;
    }

    public Patient create(PatientCreate in) {
        Patient p = new Patient();
        apply(p, in);
        p.setPatientCode(generateCode());
        if (p.getMedicalHistory() == null) p.setMedicalHistory(java.util.Map.of());
        return patients.saveAndFlush(p);
    }

    @Transactional(readOnly = true)
    public List<Patient> list(int skip, int limit) {
        // skip/limit semantics match the FastAPI endpoint (offset need not be a multiple of limit)
        return em.createQuery("select p from Patient p order by p.id", Patient.class)
                .setFirstResult(skip).setMaxResults(limit).getResultList();
    }

    @Transactional(readOnly = true)
    public Patient get(Integer id) {
        return patients.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Patient not found"));
    }

    public Patient update(Integer id, PatientCreate in) {
        Patient p = get(id);
        apply(p, in);
        return patients.saveAndFlush(p);
    }

    /** Null fields mean "not sent" and leave the stored value alone (FastAPI's exclude_unset). */
    private void apply(Patient p, PatientCreate in) {
        p.setAge(in.age());
        p.setGender(in.gender());
        if (in.bloodGroup() != null) p.setBloodGroup(in.bloodGroup());
        if (in.contactNumber() != null) p.setContactNumber(in.contactNumber());
        if (in.address() != null) p.setAddress(in.address());
        if (in.medicalHistory() != null) p.setMedicalHistory(in.medicalHistory());
    }

    public HealthRecord addRecord(Integer patientId, HealthRecordCreate in, Integer recordedBy) {
        get(patientId);   // 404 if the patient does not exist
        HealthRecord r = new HealthRecord();
        r.setPatientId(patientId);
        r.setRecordedBy(recordedBy);
        r.setBloodPressureSystolic(in.bloodPressureSystolic());
        r.setBloodPressureDiastolic(in.bloodPressureDiastolic());
        r.setHeartRate(in.heartRate());
        r.setBloodGlucose(in.bloodGlucose());
        r.setBmi(in.bmi());
        r.setCholesterolTotal(in.cholesterolTotal());
        r.setCholesterolHdl(in.cholesterolHdl());
        r.setCholesterolLdl(in.cholesterolLdl());
        r.setHemoglobin(in.hemoglobin());
        r.setTemperature(in.temperature());
        r.setOxygenSaturation(in.oxygenSaturation());
        r.setNotes(in.notes());
        return records.saveAndFlush(r);
    }

    @Transactional(readOnly = true)
    public List<HealthRecord> listRecords(Integer patientId, int limit) {
        return records.findByPatientIdOrderByRecordedAtDesc(patientId, PageRequest.of(0, limit));
    }
}
