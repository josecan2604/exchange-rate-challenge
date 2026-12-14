package com.pichincha.experience.controller;

import com.pichincha.experience.config.OpenApiConfig;
import com.pichincha.experience.dto.ExchangeRequest;
import com.pichincha.experience.dto.ExchangeResponse;
import com.pichincha.experience.service.ExchangeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/exchange")
@Tag(name = "Tipo de cambio", description = "Conversión de montos entre monedas")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
public class ExchangeController {

    private final ExchangeService exchangeService;

    public ExchangeController(ExchangeService exchangeService) {
        this.exchangeService = exchangeService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Realizar un tipo de cambio",
            description = "Valida el usuario en GoREST, obtiene la tasa de la API de Soporte, calcula el monto convertido "
                    + "y registra la operación con el usuario autenticado (auditoría).")
    public Mono<ExchangeResponse> exchange(@Valid @RequestBody ExchangeRequest request,
                                           @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
        // El "quién lo pidió" sale del token, no del body: así no se puede falsificar
        return exchangeService.exchange(request, jwt.getSubject());
    }
}
