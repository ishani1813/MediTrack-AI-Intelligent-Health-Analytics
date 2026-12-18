package com.meditrack;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.meditrack.error.ApiException;
import com.meditrack.web.MlClient;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * End-to-end API tests against a real MySQL (Flyway baseline) and a real Redis.
 * Only the Python model service is mocked. Needs Docker: run with `mvn verify`.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "app.jwt.secret=integration-test-secret-that-is-long-enough-123456",
                "app.internal-api-key=test-internal-key"})
@Testcontainers
class ApiIT {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0");

    @Container
    @ServiceConnection(name = "redis")
    static GenericContainer<?> redis = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    @MockitoBean
    MlClient ml;

    @Autowired
    TestRestTemplate rest;

    @Autowired
    JdbcTemplate jdbc;

    private static final ParameterizedTypeReference<Map<String, Object>> MAP = new ParameterizedTypeReference<>() {};
    private static final ParameterizedTypeReference<List<Map<String, Object>>> LIST = new ParameterizedTypeReference<>() {};

    // ---- helpers -------------------------------------------------------------------------------------------

    private HttpHeaders headers(String token) {
        HttpHeaders h = new HttpHeaders();
        h.setContentType(MediaType.APPLICATION_JSON);
        if (token != null) h.setBearerAuth(token);
        return h;
    }

    private ResponseEntity<Map<String, Object>> post(String path, Object body, String token) {
        return rest.exchange(path, HttpMethod.POST, new HttpEntity<>(body, headers(token)), MAP);
    }

    private ResponseEntity<Map<String, Object>> getMap(String path, String token) {
        return rest.exchange(path, HttpMethod.GET, new HttpEntity<>(headers(token)), MAP);
    }

    private ResponseEntity<List<Map<String, Object>>> getList(String path, String token) {
        return rest.exchange(path, HttpMethod.GET, new HttpEntity<>(headers(token)), LIST);
    }

    private Map<String, Object> registerUser(String role) {
        String email = role + "-" + UUID.randomUUID() + "@test.com";
        var res = post("/auth/register",
                Map.of("email", email, "full_name", "Test User", "password", "Test@1234", "role", role), null);
        assertEquals(HttpStatus.CREATED, res.getStatusCode());
        return res.getBody();
    }

    /** Status code only: avoids parsing a JSON error object into a List type. */
    private HttpStatus statusOf(String path, String token) {
        return HttpStatus.valueOf(rest.exchange(path, HttpMethod.GET, new HttpEntity<>(headers(token)), String.class)
                .getStatusCode().value());
    }

    private String register(String role) {
        return (String) registerUser(role).get("access_token");
    }

    private int createPatient(String doctorToken) {
        var res = post("/patients/", Map.of("age", 45, "gender", "male", "blood_group", "O+",
                "medical_history", Map.of("conditions", List.of("hypertension"))), doctorToken);
        assertEquals(HttpStatus.CREATED, res.getStatusCode());
        return (Integer) res.getBody().get("id");
    }

    private Map<String, Object> fakeModelResult() {
        return Map.of(
                "risk_score", 0.62, "risk_level", "high", "confidence", 0.8,
                "top_risk_factors", List.of(Map.of("feature", "Systolic BP", "value", 150.0,
                        "shap_value", 0.8, "impact", "increases_risk")),
                "shap_summary", Map.of(), "model_version", "test-1", "recommendation", "See a doctor.");
    }

    // ---- auth ----------------------------------------------------------------------------------------------

    @Test
    void adminSelfRegistrationIsRejected() {
        var res = post("/auth/register", Map.of("email", "a-" + UUID.randomUUID() + "@test.com",
                "full_name", "Evil Admin", "password", "Test@1234", "role", "admin"), null);
        assertEquals(HttpStatus.FORBIDDEN, res.getStatusCode());
        assertEquals("Admin accounts cannot be self-registered", res.getBody().get("detail"));
    }

    @Test
    void duplicateEmailIsRejected() {
        String email = "dup-" + UUID.randomUUID() + "@test.com";
        Map<String, Object> body = Map.of("email", email, "full_name", "Dup User", "password", "Test@1234", "role", "doctor");
        assertEquals(HttpStatus.CREATED, post("/auth/register", body, null).getStatusCode());
        var second = post("/auth/register", body, null);
        assertEquals(HttpStatus.BAD_REQUEST, second.getStatusCode());
        assertEquals("Email already registered", second.getBody().get("detail"));
    }

    @Test
    void wrongPasswordReturns401WithDetail() {
        String email = "login-" + UUID.randomUUID() + "@test.com";
        post("/auth/register", Map.of("email", email, "full_name", "Login User", "password", "Test@1234", "role", "doctor"), null);
        var ok = post("/auth/login", Map.of("email", email, "password", "Test@1234"), null);
        assertEquals(HttpStatus.OK, ok.getStatusCode());
        assertNotNull(ok.getBody().get("access_token"));
        var bad = post("/auth/login", Map.of("email", email, "password", "wrong"), null);
        assertEquals(HttpStatus.UNAUTHORIZED, bad.getStatusCode());
        assertEquals("Invalid email or password", bad.getBody().get("detail"));
    }

    @Test
    void protectedEndpointsNeedAToken() {
        assertEquals(HttpStatus.UNAUTHORIZED, getMap("/patients/1", null).getStatusCode());
        assertEquals(HttpStatus.UNAUTHORIZED, getMap("/patients/1", "not-a-real-token").getStatusCode());
    }

    // ---- patients and records ------------------------------------------------------------------------------

    @Test
    void patientRoleCannotListOrCreatePatients() {
        String patientToken = register("patient");
        assertEquals(HttpStatus.FORBIDDEN, getMap("/patients/", patientToken).getStatusCode());
        var create = post("/patients/", Map.of("age", 30, "gender", "female"), patientToken);
        assertEquals(HttpStatus.FORBIDDEN, create.getStatusCode());
    }

    @Test
    void doctorCanCreatePatientAndHealthRecord() {
        String doctor = register("doctor");
        var created = post("/patients/", Map.of("age", 45, "gender", "male", "blood_group", "O+",
                "medical_history", Map.of("conditions", List.of("hypertension"))), doctor);
        assertEquals(HttpStatus.CREATED, created.getStatusCode());
        assertTrue(((String) created.getBody().get("patient_code")).startsWith("PT-"));
        assertNotNull(created.getBody().get("created_at"), "DB-generated timestamp must be returned");
        int id = (Integer) created.getBody().get("id");

        var record = post("/patients/" + id + "/records", Map.of("heart_rate", 80, "bmi", 27.5), doctor);
        assertEquals(HttpStatus.CREATED, record.getStatusCode());
        assertNotNull(record.getBody().get("recorded_at"));

        var records = getList("/patients/" + id + "/records", doctor);
        assertEquals(HttpStatus.OK, records.getStatusCode());
        assertEquals(1, records.getBody().size());
        assertEquals(80, records.getBody().get(0).get("heart_rate"));
    }

    @Test
    void invalidPatientIsRejectedWith422() {
        String doctor = register("doctor");
        var res = post("/patients/", Map.of("age", 200, "gender", "male"), doctor);
        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, res.getStatusCode());
        assertNotNull(res.getBody().get("detail"));
    }

    @Test
    void unknownPatientIs404() {
        var res = getMap("/patients/99999999", register("doctor"));
        assertEquals(HttpStatus.NOT_FOUND, res.getStatusCode());
        assertEquals("Patient not found", res.getBody().get("detail"));
    }

    // ---- prediction, cache, failure handling ---------------------------------------------------------------

    @Test
    void secondIdenticalPredictionIsServedFromRedis() {
        String doctor = register("doctor");
        int patientId = createPatient(doctor);
        when(ml.predict(any())).thenReturn(fakeModelResult());
        Map<String, Object> body = Map.of("patient_id", patientId, "age", 55,
                "blood_pressure_systolic", 150, "blood_pressure_diastolic", 95, "heart_rate", 80, "bmi", 30.0);

        var first = post("/predict/risk", body, doctor);
        var second = post("/predict/risk", body, doctor);

        assertEquals(HttpStatus.OK, first.getStatusCode());
        assertEquals(false, first.getBody().get("cached"));
        assertEquals(true, second.getBody().get("cached"));
        assertEquals(first.getBody().get("prediction_id"), second.getBody().get("prediction_id"));
        verify(ml, times(1)).predict(any());   // the model ran once; the second answer came from Redis

        var history = getList("/predict/history/" + patientId, doctor);
        assertEquals(1, history.getBody().size());
        assertEquals("high", history.getBody().get(0).get("risk_level"));
    }

    @Test
    void whenPythonIsDownPredictionReturns503() {
        String doctor = register("doctor");
        int patientId = createPatient(doctor);
        when(ml.predict(any())).thenThrow(new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "ML service unavailable"));
        var res = post("/predict/risk", Map.of("patient_id", patientId, "age", 61, "heart_rate", 99), doctor);
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, res.getStatusCode());
        assertEquals("ML service unavailable", res.getBody().get("detail"));
    }

    // ---- analytics -----------------------------------------------------------------------------------------

    @Test
    void analyticsIsForDoctorsAndAdminsOnly() {
        String doctor = register("doctor");
        createPatient(doctor);
        var dashboard = getMap("/analytics/dashboard", doctor);
        assertEquals(HttpStatus.OK, dashboard.getStatusCode());
        assertNotNull(dashboard.getBody().get("stats"));
        assertNotNull(dashboard.getBody().get("risk_distribution"));
        assertEquals(HttpStatus.OK, getMap("/analytics/cohort", doctor).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, getMap("/analytics/dashboard", register("patient")).getStatusCode());
    }

    // ---- per-patient authorization (no IDOR) ---------------------------------------------------------------

    @Test
    void patientUserCannotReadOtherPatientsDataOrRunPredictions() {
        String doctor = register("doctor");
        int patientId = createPatient(doctor);
        post("/patients/" + patientId + "/records", Map.of("heart_rate", 80), doctor);
        String stranger = register("patient");   // a patient-role user not linked to this patient row

        assertEquals(HttpStatus.FORBIDDEN, getMap("/patients/" + patientId, stranger).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, statusOf("/patients/" + patientId + "/records", stranger));
        assertEquals(HttpStatus.FORBIDDEN, statusOf("/predict/history/" + patientId, stranger));
        var predict = post("/predict/risk", Map.of("patient_id", patientId, "age", 50), stranger);
        assertEquals(HttpStatus.FORBIDDEN, predict.getStatusCode());
        var triage = post("/triage/symptom", Map.of("patient_id", patientId, "symptoms", "headache for two days"), stranger);
        assertEquals(HttpStatus.FORBIDDEN, triage.getStatusCode());
        verifyNoInteractions(ml);   // forbidden requests must never reach the model service
    }

    @Test
    void patientUserCanReadOnlyTheRecordLinkedToThem() {
        String doctor = register("doctor");
        int mine = createPatient(doctor);
        int someoneElses = createPatient(doctor);
        Map<String, Object> user = registerUser("patient");
        String token = (String) user.get("access_token");
        jdbc.update("update patients set user_id = ? where id = ?", user.get("user_id"), mine);

        assertEquals(HttpStatus.OK, getMap("/patients/" + mine, token).getStatusCode());
        assertEquals(HttpStatus.OK, getList("/patients/" + mine + "/records", token).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, getMap("/patients/" + someoneElses, token).getStatusCode());
    }

    @Test
    void healthRecordMustBelongToThePatientBeingPredicted() {
        String doctor = register("doctor");
        int patientA = createPatient(doctor);
        int patientB = createPatient(doctor);
        var record = post("/patients/" + patientA + "/records", Map.of("heart_rate", 70), doctor);
        int recordOfA = (Integer) record.getBody().get("id");

        var res = post("/predict/risk", Map.of("patient_id", patientB, "health_record_id", recordOfA), doctor);
        assertEquals(HttpStatus.NOT_FOUND, res.getStatusCode());
        assertEquals("Health record not found", res.getBody().get("detail"));
    }
}
