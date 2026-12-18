package com.payflow.config;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class GeminiConfig {

    @Bean
    RestClient geminiRestClient(
            RestClient.Builder builder,
            @Value("${app.gemini.connect-timeout:3s}") Duration connectTimeout,
            @Value("${app.gemini.read-timeout:25s}") Duration readTimeout) {
        return createClient(builder, connectTimeout, readTimeout);
    }

    private RestClient createClient(RestClient.Builder builder, Duration connectTimeout, Duration readTimeout) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(connectTimeout);
        requestFactory.setReadTimeout(readTimeout);
        return builder.clone()
                .baseUrl("https://generativelanguage.googleapis.com/v1")
                .requestFactory(requestFactory)
                .build();
    }
}
