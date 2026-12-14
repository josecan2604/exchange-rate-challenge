package com.pichincha.support.controller;

import com.pichincha.support.dto.ExchangeRateRequest;
import com.pichincha.support.dto.ExchangeRateResponse;
import com.pichincha.support.service.ExchangeRateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/exchange-rates")
@Tag(name = "Tipos de cambio", description = "Registro, actualización y búsqueda de tipos de cambio")
public class ExchangeRateController {

    static final String USER_HEADER = "X-User";
    static final String DEFAULT_USER = "system";

    private final ExchangeRateService service;

    public ExchangeRateController(ExchangeRateService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Registrar un tipo de cambio")
    public Mono<ExchangeRateResponse> create(
            @Valid @RequestBody ExchangeRateRequest request,
            @Parameter(description = "Usuario que realiza la operación (auditoría)")
            @RequestHeader(value = USER_HEADER, defaultValue = DEFAULT_USER) String user) {
        return service.create(request, user);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Actualizar un tipo de cambio")
    public Mono<ExchangeRateResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody ExchangeRateRequest request,
            @Parameter(description = "Usuario que realiza la operación (auditoría)")
            @RequestHeader(value = USER_HEADER, defaultValue = DEFAULT_USER) String user) {
        return service.update(id, request, user);
    }

    @GetMapping
    @Operation(summary = "Buscar el tipo de cambio de un par de monedas")
    public Mono<ExchangeRateResponse> find(
            @Parameter(example = "USD") @RequestParam("from") String from,
            @Parameter(example = "PEN") @RequestParam("to") String to) {
        return service.find(from, to);
    }
}
