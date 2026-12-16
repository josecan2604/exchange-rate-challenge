# exchange-experience-api — API de Experiencia

API **de cara al cliente** (Postman, frontend) del reto de tipo de cambio. Hace tres cosas:
- autentica con **JWT**;
- valida al usuario en **GoREST**;
- calcula la conversión y la registra a través de la **API de Soporte**, con la auditoría de quién hizo la solicitud.

No accede a la base de datos: todo lo persistente pasa por Soporte.

| | |
|---|---|
| Puerto | `8080` |
| Stack | Java 21 · Spring Boot 3.5 · WebFlux (reactivo) · Spring Security · JWT RS256 · WebClient |
| Seguridad | JWT Bearer (excepto `/auth/**` y Swagger) |
| Swagger | http://localhost:8080/swagger-ui.html |
| Depende de | API de Soporte (`http://localhost:8081`) y GoREST (`https://gorest.co.in`) |

---

## Arquitectura

### Comunicación entre componentes

```mermaid
flowchart LR
    C[Cliente<br/>Postman / Frontend] -- "1. /auth/register<br/>2. /auth/token → JWT<br/>3. /api/exchange + Bearer JWT" --> E[API Experiencia<br/>:8080]
    E -- "GET /public/v2/users/{id}" --> G[GoREST<br/>servicio externo<br/>gorest.co.in]
    E -- "GET /exchange-rates<br/>POST /exchange-operations + X-User" --> S[API Soporte<br/>:8081]
    S -- R2DBC --> H[(H2 en memoria)]

    style E fill:#9fc5e8,stroke:#333
```

| Desde | Hacia | Para qué |
|---|---|---|
| Cliente | Experiencia | Registrarse, obtener el token y hacer la conversión |
| Experiencia | GoREST | Validar que el usuario existe y obtener su **nombre** |
| Experiencia | Soporte `GET /exchange-rates` | Obtener la tasa del par de monedas |
| Experiencia | Soporte `POST /exchange-operations` | Guardar la operación, con `X-User` = usuario del JWT |

### Flujo de una conversión

```mermaid
sequenceDiagram
    autonumber
    actor U as Cliente (Postman)
    participant E as API Experiencia :8080
    participant G as GoREST
    participant S as API Soporte :8081
    participant DB as H2

    U->>E: POST /auth/token {username, password}
    E-->>U: 200 {accessToken}

    U->>E: POST /api/exchange (Bearer JWT) {userId, amount, from, to}
    E->>E: Valida JWT → usuario autenticado (auditoría)
    par En paralelo (Mono.zip)
        E->>G: GET /public/v2/users/{userId}
        G-->>E: {id, name}  (404 → USER_NOT_FOUND)
    and
        E->>S: GET /exchange-rates?from&to
        S->>DB: SELECT
        S-->>E: {rate}  (404 → RATE_NOT_FOUND)
    end
    E->>E: convertedAmount = amount × rate (2 decimales, HALF_UP)
    E->>S: POST /exchange-operations (X-User: usuario del JWT)
    S->>DB: INSERT exchange_operation (nombre, montos, tasa, fecha, created_by)
    S->>DB: INSERT audit_log (EXCHANGE_PERFORMED, performed_by) — misma transacción
    S-->>E: 201 {id, processDate, ...}
    E-->>U: 201 {operationId, userName, amount, convertedAmount, exchangeRate, processDate, requestedBy}
```

Si el usuario **no existe** en GoREST o **no hay tasa** para el par, el flujo se corta, **no se guarda nada** y se responde 404.

### Capas internas

| Paquete | Responsabilidad |
|---|---|
| `controller` | `AuthController` (`/auth/register`, `/auth/token`) y `ExchangeController` (`/api/exchange`), con `@RestController`. |
| `service` | `AuthService` (registro y login con BCrypt) y `ExchangeService` (orquesta GoREST, la tasa, el cálculo y el guardado). |
| `client` | `GoRestClient` y `SupportClient`: `WebClient` reactivo con timeout y traducción de errores. |
| `security` | `JwtService` (emite el JWT) y `JsonAuthenticationEntryPoint` (responde 401 en JSON). |
| `config` | `SecurityConfig` (cadena de filtros, encoder y decoder JWT), `WebClientConfig`, `OpenApiConfig`, propiedades. |
| `repository` | `InMemoryUserRepository`: usuarios de la API en memoria, con la contraseña en hash BCrypt. |
| `exception` | `ApiException` + `GlobalExceptionHandler` (`@RestControllerAdvice`). |

---

## Endpoints

| # | Método | Endpoint | Seguridad | Descripción |
|---|---|---|---|---|
| 1 | POST | `/auth/register` | Pública | Registra un usuario de la API |
| 2 | POST | `/auth/token` | Pública | Devuelve el JWT |
| 3 | POST | `/api/exchange` | **Bearer JWT** | Realiza el tipo de cambio |

Orden de uso: **1 → 2 → 3**. Primero te registras, luego obtienes el token y con ese token haces la conversión.

### 1. POST `/auth/register` — Registrar usuario

**Headers:** `Content-Type: application/json`

**Body** — `AuthRequest`

| Campo | Tipo | Obligatorio | Regla |
|---|---|---|---|
| `username` | string | Sí | 3 a 50 caracteres |
| `password` | string | Sí | 6 a 100 caracteres. Se guarda en hash BCrypt. |

**Response 201** — `RegisterResponse`

| Campo | Tipo | Descripción |
|---|---|---|
| `username` | string | Usuario registrado |
| `message` | string | Mensaje de confirmación |

**Respuestas:** `201` registrado · `400 VALIDATION_ERROR` · `409 USER_ALREADY_EXISTS`

**Ejecutar**
```bash
curl -X POST http://localhost:8080/auth/register \
  -H "Content-Type: application/json" \
  -d '{"username":"jose","password":"secreto123"}'
```
```json
{"username":"jose","message":"Usuario registrado correctamente"}
```

### 2. POST `/auth/token` — Obtener JWT

**Headers:** `Content-Type: application/json`

**Body** — `AuthRequest`, igual que el endpoint 1.

**Response 200** — `TokenResponse`

| Campo | Tipo | Descripción |
|---|---|---|
| `accessToken` | string | JWT firmado con RS256 (clave privada). Su `sub` es el usuario e incluye `iss`, `iat` y `exp`; el header lleva `kid`. |
| `tokenType` | string | Siempre `Bearer` |
| `expiresIn` | number | Vigencia en segundos (3600 por defecto) |

**Respuestas:** `200` OK · `400 VALIDATION_ERROR` · `401 INVALID_CREDENTIALS` (el usuario no existe o la clave es incorrecta)

**Ejecutar**
```bash
curl -X POST http://localhost:8080/auth/token \
  -H "Content-Type: application/json" \
  -d '{"username":"jose","password":"secreto123"}'
```
```json
{"accessToken":"eyJhbGciOiJIUzI1NiJ9.eyJpc3MiOi...","tokenType":"Bearer","expiresIn":3600}
```

### 3. POST `/api/exchange` — Realizar tipo de cambio

**Headers:** `Content-Type: application/json` · **`Authorization: Bearer <accessToken>`**

**Body** — `ExchangeRequest`

| Campo | Tipo | Obligatorio | Regla |
|---|---|---|---|
| `userId` | number | Sí | > 0. Debe existir en GoREST. |
| `amount` | number | Sí | > 0, máximo 2 decimales. Es el monto a convertir. |
| `fromCurrency` | string | Sí | 3 letras (ISO 4217). Se normaliza a mayúsculas. |
| `toCurrency` | string | Sí | 3 letras (ISO 4217). Debe ser distinta de `fromCurrency`. |

**Response 201** — `ExchangeResponse`

| Campo | Tipo | Descripción |
|---|---|---|
| `operationId` | number | Id de la operación guardada en Soporte |
| `userId` | number | Id del usuario en GoREST |
| `userName` | string | Nombre obtenido de GoREST |
| `amount` | number | Monto inicial |
| `fromCurrency` / `toCurrency` | string | Monedas |
| `exchangeRate` | number | Tasa aplicada (la de Soporte) |
| `convertedAmount` | number | Monto final = `amount × exchangeRate`, redondeado a 2 decimales (HALF_UP) |
| `processDate` | datetime | Fecha del proceso |
| `requestedBy` | string | Quién hizo la solicitud: el usuario del JWT (auditoría) |

**Respuestas:** `201` OK · `400 VALIDATION_ERROR` / `SAME_CURRENCY` · `401 UNAUTHORIZED` · `404 USER_NOT_FOUND` / `RATE_NOT_FOUND` · `503 EXTERNAL_SERVICE_UNAVAILABLE`

**Ejecutar**

Primero toma un `userId` vigente de GoREST, porque sus usuarios **rotan seguido**:
```bash
curl https://gorest.co.in/public/v2/users        # copia un "id" de la lista
```
Luego llama al endpoint con el token del paso 2:
```bash
curl -X POST http://localhost:8080/api/exchange \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer <accessToken>" \
  -d '{"userId":8735044,"amount":100,"fromCurrency":"USD","toCurrency":"PEN"}'
```
```json
{
  "operationId": 1,
  "userId": 8735044,
  "userName": "Mohan Kumar",
  "amount": 100,
  "fromCurrency": "USD",
  "toCurrency": "PEN",
  "exchangeRate": 3.750000,
  "convertedAmount": 375.00,
  "processDate": "2026-12-14T17:15:38.2289771",
  "requestedBy": "jose"
}
```

Además de la operación, Soporte deja una fila `EXCHANGE_PERFORMED` en su tabla `audit_log`, con `performed_by = jose`.

### Contrato de error (`@RestControllerAdvice`)

```json
{"timestamp":"2026-12-14T17:15:38.81","status":404,"code":"USER_NOT_FOUND","message":"El usuario 1 no existe en GoREST","path":"/api/exchange","details":[]}
```

| HTTP | `code` | Cuándo |
|---|---|---|
| 400 | `VALIDATION_ERROR` | Campos inválidos (monto ≤ 0, moneda que no es ISO de 3 letras, usuario o clave cortos). `details` indica qué campo falló. |
| 400 | `SAME_CURRENCY` | Moneda de origen igual a la de destino |
| 400 | `BAD_REQUEST` | JSON mal formado |
| 401 | `UNAUTHORIZED` | Falta el token, o es inválido o expiró |
| 401 | `INVALID_CREDENTIALS` | Usuario o contraseña incorrectos en `/auth/token` |
| 404 | `USER_NOT_FOUND` | El `userId` no existe en GoREST |
| 404 | `RATE_NOT_FOUND` | No hay tipo de cambio para el par en Soporte |
| 409 | `USER_ALREADY_EXISTS` | `/auth/register` con un usuario ya registrado |
| 503 | `EXTERNAL_SERVICE_UNAVAILABLE` | GoREST o Soporte caídos, con error 5xx o sin responder en el timeout (5 s) |
| 500 | `INTERNAL_ERROR` | Error no controlado |

---

## Configuración (`application.yml`)

| Propiedad | Default | Variable de entorno |
|---|---|---|
| `security.jwt.expiration-minutes` | `60` | — |
| `clients.support.base-url` | `http://localhost:8081` | `SUPPORT_API_URL` |
| `clients.gorest.base-url` | `https://gorest.co.in` | — |
| `clients.gorest.token` | vacío (las lecturas no lo requieren) | `GOREST_TOKEN` |
| `clients.*.timeout-seconds` | `5` | — |

---

## Cómo iniciar

**Requisitos:** Java 21, Maven 3.9 o superior e internet (para GoREST). No hace falta Docker.

1. **Inicia primero la API de Soporte** (puerto 8081):
   ```bash
   cd exchange-support-api
   mvn spring-boot:run
   ```
2. **Inicia esta API** en otra terminal (puerto 8080):
   ```bash
   cd exchange-experience-api
   mvn spring-boot:run
   ```
   O con el jar: `mvn clean package` y luego `java -jar target/exchange-experience-api-1.0.0.jar`.
3. **Prueba el flujo.**
   - **Con Postman:** importa `postman/reto-tipo-cambio.postman_collection.json` y ejecuta las peticiones en orden. La colección guarda el token y un `userId` vigente de GoREST en variables.
   - **Con Swagger:** abre http://localhost:8080/swagger-ui.html, llama a `/auth/register` y luego a `/auth/token`, pulsa **Authorize**, pega el `accessToken` y ejecuta `/api/exchange`.
   - **Con curl:**
     ```bash
     curl -X POST localhost:8080/auth/register -H "Content-Type: application/json" -d '{"username":"jose","password":"secreto123"}'
     curl -X POST localhost:8080/auth/token    -H "Content-Type: application/json" -d '{"username":"jose","password":"secreto123"}'
     curl -X POST localhost:8080/api/exchange  -H "Content-Type: application/json" -H "Authorization: Bearer <TOKEN>" \
          -d '{"userId":<ID_GOREST>,"amount":100,"fromCurrency":"USD","toCurrency":"PEN"}'
     ```

> **Windows:** los ejemplos `curl` están escritos para Bash. Ejecútalos en **Git Bash**; en PowerShell fallan por las comillas y los saltos de línea con `\`. También puedes usar Postman o Swagger.

### Tests

```bash
mvn test
```

- **`ExchangeServiceTest`** (unitario, con Mockito y StepVerifier):
  - conversión correcta con auditoría;
  - usuario inexistente;
  - tasa inexistente;
  - misma moneda en origen y destino.

  En los casos de error verifica que **no se guarda nada**.
- **`ExperienceApiIntegrationTest`** (`WebTestClient`, con GoREST y Soporte simulados):
  - sin token o con token inválido (401);
  - el token emitido usa RS256 y lleva `kid`;
  - token firmado con otra clave (401) y token con otro issuer (401);
  - flujo completo: registro, token y cambio (201);
  - usuario inexistente (404);
  - validación (400);
  - registro duplicado (409);
  - contraseña incorrecta (401).

---

## Decisiones de diseño

- **Solo esta API tiene autenticación**, como pide el enunciado. Soporte es interna.
- **JWT asimétrico (RS256) con Spring Security OAuth2 Resource Server** (Nimbus). No se escribieron filtros JWT a mano: el filtro estándar de Spring valida la firma, la expiración y el `iss`.
  - Al arrancar se genera un par de claves RSA 2048 en memoria, por lo que no hay ningún secreto en el repositorio ni en la configuración.
  - La **clave privada solo firma** (`JwtEncoder`, en `/auth/token`) y la **clave pública solo valida** (`NimbusReactiveJwtDecoder.withPublicKey`). Aunque la clave pública se filtrara, nadie podría crear tokens con ella.
  - Como las claves viven en memoria, al reiniciar la app los tokens emitidos dejan de ser válidos (igual que los usuarios registrados).
  - En producción, la clave privada se cargaría desde un keystore o vault. Si hubiera un gateway o un IdP, la validación pasaría a la clave pública publicada (JWKS); el resto del código no cambia.
- **El usuario auditado sale del token** (`sub`), no del body: así no se puede falsificar. Se propaga a Soporte en el header `X-User`, y Soporte lo guarda en la operación y en su traza `audit_log`. Experiencia no tiene base de datos ni tabla de auditoría.
- **Usuarios de la API en memoria, con hash BCrypt.** Esto respeta la regla de que Experiencia no toca la base de datos. BCrypt se ejecuta en `boundedElastic` para no bloquear el event loop.
- **GoREST y la tasa se consultan en paralelo** con `Mono.zip`. Si cualquiera falla, no se guarda nada.
- **Montos con `BigDecimal`**, redondeo `HALF_UP` a 2 decimales y tasa con 6 decimales.
- **Errores de terceros traducidos.** Un 404 de GoREST se convierte en `USER_NOT_FOUND`. Una caída, un 5xx o un timeout se convierten en 503 `EXTERNAL_SERVICE_UNAVAILABLE`, así el cliente nunca ve errores crudos de otro servicio.
