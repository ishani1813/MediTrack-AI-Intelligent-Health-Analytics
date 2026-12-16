package com.meditrack.web;

import com.meditrack.error.ApiException;
import java.util.Map;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/** Calls the Python service's /internal/* endpoints. Python never touches the database. */
@Component
public class MlClient {
    private static final ParameterizedTypeReference<Map<String, Object>> MAP = new ParameterizedTypeReference<>() {};

    private final RestClient http;
    private final String apiKey;

    public MlClient(@Qualifier("mlRestClient") RestClient http, @Value("${app.internal-api-key}") String apiKey) {
        this.http = http;
        this.apiKey = apiKey;
    }

    public Map<String, Object> predict(Map<String, Object> features) {
        return post("/internal/predict", Map.of("features", features));
    }

    public Map<String, Object> triage(Map<String, Object> body) {
        return post("/internal/triage", body);
    }

    private Map<String, Object> post(String path, Object body) {
        try {
            return http.post().uri(path)
                    .header("X-Internal-Key", apiKey)
                    .body(body)
                    .retrieve()
                    .body(MAP);
        } catch (ResourceAccessException e) {          // connection refused or timeout
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "ML service unavailable");
        } catch (RestClientResponseException e) {      // Python answered with an error status
            throw new ApiException(HttpStatus.BAD_GATEWAY, "ML service error (" + e.getStatusCode().value() + ")");
        }
    }
}
