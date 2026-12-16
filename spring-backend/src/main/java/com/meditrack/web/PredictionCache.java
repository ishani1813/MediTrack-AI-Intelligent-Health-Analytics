package com.meditrack.web;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.meditrack.dto.MlDtos.PredictResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/** Redis cache for prediction responses. Redis being down must never break a request. */
@Component
public class PredictionCache {
    private static final Logger log = LoggerFactory.getLogger(PredictionCache.class);

    private final StringRedisTemplate redis;
    private final ObjectMapper mapper;
    private final Duration ttl;

    public PredictionCache(StringRedisTemplate redis, ObjectMapper mapper,
                           @Value("${app.cache-ttl-seconds}") long ttlSeconds) {
        this.redis = redis;
        this.mapper = mapper;
        this.ttl = Duration.ofSeconds(ttlSeconds);
    }

    /** Deterministic key: same patient + same features (in any order) gives the same key. */
    public static String key(Integer patientId, Map<String, Object> features) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(new ObjectMapper().writeValueAsString(new TreeMap<>(features)).getBytes(StandardCharsets.UTF_8));
            return "spring:predict:p" + patientId + ":" + HexFormat.of().formatHex(digest, 0, 6);
        } catch (NoSuchAlgorithmException | JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    public Optional<PredictResponse> get(String key) {
        try {
            String json = redis.opsForValue().get(key);
            return json == null ? Optional.empty() : Optional.of(mapper.readValue(json, PredictResponse.class));
        } catch (Exception e) {
            log.warn("Redis GET failed for {}: {}", key, e.getMessage());
            return Optional.empty();
        }
    }

    public void put(String key, PredictResponse value) {
        try {
            redis.opsForValue().set(key, mapper.writeValueAsString(value), ttl);
        } catch (Exception e) {
            log.warn("Redis SET failed for {}: {}", key, e.getMessage());
        }
    }
}
