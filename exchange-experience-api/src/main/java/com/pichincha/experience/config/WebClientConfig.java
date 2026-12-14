package com.pichincha.experience.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.WebClient;

@Configuration
public class WebClientConfig {

    @Bean
    public WebClient goRestWebClient(WebClient.Builder builder, ClientsProperties properties) {
        ClientsProperties.Client goRest = properties.gorest();
        WebClient.Builder clientBuilder = builder.clone()
                .baseUrl(goRest.baseUrl())
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);
        if (goRest.hasToken()) {
            clientBuilder.defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + goRest.token());
        }
        return clientBuilder.build();
    }

    @Bean
    public WebClient supportWebClient(WebClient.Builder builder, ClientsProperties properties) {
        return builder.clone()
                .baseUrl(properties.support().baseUrl())
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .build();
    }
}
