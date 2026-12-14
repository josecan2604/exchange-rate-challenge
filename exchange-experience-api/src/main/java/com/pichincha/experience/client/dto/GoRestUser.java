package com.pichincha.experience.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GoRestUser(Long id, String name, String email, String status) {
}
