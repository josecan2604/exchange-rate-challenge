package com.pichincha.experience.controller;

import com.pichincha.experience.dto.AuthRequest;
import com.pichincha.experience.dto.RegisterResponse;
import com.pichincha.experience.dto.TokenResponse;
import com.pichincha.experience.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/auth")
@Tag(name = "Autenticación", description = "Registro de usuarios y emisión de JWT")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Registrar un usuario de la API")
    public Mono<RegisterResponse> register(@Valid @RequestBody AuthRequest request) {
        return authService.register(request);
    }

    @PostMapping("/token")
    @Operation(summary = "Obtener un JWT con usuario y contraseña")
    public Mono<TokenResponse> token(@Valid @RequestBody AuthRequest request) {
        return authService.token(request);
    }
}
