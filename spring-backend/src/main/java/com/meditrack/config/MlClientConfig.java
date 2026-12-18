package com.meditrack.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class MlClientConfig {

    /** RestClient for the Python model service, with hard timeouts so a hung LLM cannot hang Spring threads. */
    @Bean
    RestClient mlRestClient(@Value("${app.ml.base-url}") String baseUrl,
                            @Value("${app.ml.connect-timeout-ms}") int connectMs,
                            @Value("${app.ml.read-timeout-ms}") int readMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectMs);
        factory.setReadTimeout(readMs);
        return RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }
}
