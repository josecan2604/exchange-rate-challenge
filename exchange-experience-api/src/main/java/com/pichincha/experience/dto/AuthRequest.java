package com.pichincha.experience.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AuthRequest(
        @Schema(example = "jose")
        @NotBlank @Size(min = 3, max = 50)
        String username,

        @Schema(example = "secreto123")
        @NotBlank @Size(min = 6, max = 100)
        String password) {
}
