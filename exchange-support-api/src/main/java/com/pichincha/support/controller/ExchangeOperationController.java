package com.pichincha.support.controller;

import com.pichincha.support.dto.ExchangeOperationRequest;
import com.pichincha.support.dto.ExchangeOperationResponse;
import com.pichincha.support.service.ExchangeOperationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import static com.pichincha.support.controller.ExchangeRateController.DEFAULT_USER;
import static com.pichincha.support.controller.ExchangeRateController.USER_HEADER;

@RestController
@RequestMapping("/exchange-operations")
@Tag(name = "Operaciones de cambio", description = "Registro de las operaciones de cambio realizadas")
public class ExchangeOperationController {

    private final ExchangeOperationService service;

    public ExchangeOperationController(ExchangeOperationService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Registrar una operación de cambio (la invoca la API de Experiencia)")
    public Mono<ExchangeOperationResponse> register(
            @Valid @RequestBody ExchangeOperationRequest request,
            @Parameter(description = "Usuario que realizó la solicitud (auditoría)")
            @RequestHeader(value = USER_HEADER, defaultValue = DEFAULT_USER) String user) {
        return service.register(request, user);
    }
}
