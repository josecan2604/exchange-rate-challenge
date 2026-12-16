# exchange-support-api — API de Soporte

API **interna** del reto de tipo de cambio. Es la **única que accede a la base de datos**:
- registra, actualiza y busca tipos de cambio;
- guarda cada operación de cambio;
- deja una **traza de auditoría** de todo lo que modifica datos.

La consume la **API de Experiencia** (`exchange-experience-api`). Los endpoints de mantenimiento (registrar y actualizar tasas) se usan directamente desde Postman.

| | |
|---|---|
| Puerto | `8081` |
| Stack | Java 21 · Spring Boot 3.5 · WebFlux (reactivo) · Spring Data R2DBC · H2 en memoria · Flyway |
| Seguridad | Ninguna (es interna; solo la llama Experiencia) |
| Swagger | http://localhost:8081/swagger-ui.html · OpenAPI JSON: http://localhost:8081/v3/api-docs |

---

## Arquitectura

### Lugar en la solución

```mermaid
flowchart LR
    C[Cliente<br/>Postman / Frontend] -- JWT --> E[API Experiencia<br/>:8080]
    E -- REST --> G[GoREST<br/>servicio externo<br/>gorest.co.in]
    E -- "REST + X-User" --> S[API Soporte<br/>:8081]
    A[Postman<br/>mantenimiento] -- REST --> S
    S -- R2DBC --> H[(H2 en memoria)]

    style S fill:#ffd966,stroke:#333
```

- **Experiencia → Soporte**: `GET /exchange-rates` (obtener la tasa) y `POST /exchange-operations` (guardar la conversión).
- **Postman → Soporte**: `POST /exchange-rates` y `PUT /exchange-rates/{id}` (mantenimiento de tasas).

### Capas internas

```mermaid
flowchart TB
    CT[controller<br/>ExchangeRateController · ExchangeOperationController] --> SV[service<br/>ExchangeRateService · ExchangeOperationService]
    SV --> AU[AuditService]
    SV --> RP[repository<br/>ReactiveCrudRepository R2DBC]
    AU --> RP
    RP --> DB[(H2)]
    EX[exception<br/>GlobalExceptionHandler @RestControllerAdvice] -.atrapa errores de.-> CT
```

| Paquete | Responsabilidad |
|---|---|
| `controller` | Endpoints REST con `@RestController`, que devuelven `Mono`. Validan la entrada con `@Valid`. |
| `service` | Casos de uso: normaliza las monedas a mayúsculas, evita pares duplicados, completa los datos de auditoría y escribe la traza (`AuditService`). |
| `repository` | Acceso reactivo a H2 con Spring Data R2DBC. |
| `model` | Entidades `ExchangeRate`, `ExchangeOperation` y `AuditLog`. |
| `dto` | Contratos de entrada y salida (records). |
| `exception` | `@RestControllerAdvice`, que convierte cada error en un JSON uniforme. |

Todo el flujo es **no bloqueante**: Netty, WebFlux y el driver R2DBC trabajan con `Mono`/`Flux` de principio a fin.

---

## Endpoints

| # | Método | Endpoint | Descripción | Lo llama | ¿Audita? |
|---|---|---|---|---|---|
| 1 | GET | `/exchange-rates?from=&to=` | Busca el tipo de cambio de un par | Experiencia / Postman | No (es lectura) |
| 2 | POST | `/exchange-operations` | Registra una operación de cambio | Experiencia | `EXCHANGE_PERFORMED` |
| 3 | POST | `/exchange-rates` | Registra un tipo de cambio | Postman | `RATE_CREATED` |
| 4 | PUT | `/exchange-rates/{id}` | Actualiza un tipo de cambio | Postman | `RATE_UPDATED` |
| 5 | GET | `/audit-logs` | Consulta la traza de auditoría | Postman | No (es lectura) |

**Header de auditoría:** los endpoints que escriben (2, 3 y 4) reciben **`X-User`** con el usuario que hizo la solicitud. Es opcional; si no viene, se registra `system`.

> **Windows:** los ejemplos `curl` están escritos para Bash. Ejecútalos en **Git Bash**; en PowerShell fallan por las comillas y los saltos de línea con `\`. También puedes usar Postman o Swagger.

### 1. GET `/exchange-rates` — Buscar tipo de cambio

**Query params**

| Parámetro | Tipo | Obligatorio | Regla |
|---|---|---|---|
| `from` | string | Sí | Moneda de origen. Se normaliza a mayúsculas (`usd` → `USD`). |
| `to` | string | Sí | Moneda de destino. Se normaliza a mayúsculas. |

**Response 200** — `ExchangeRateResponse`

| Campo | Tipo | Descripción |
|---|---|---|
| `id` | number | Id del tipo de cambio |
| `fromCurrency` | string | Moneda de origen |
| `toCurrency` | string | Moneda de destino |
| `rate` | number | Tasa (6 decimales) |
| `createdBy` / `createdAt` | string / datetime | Quién y cuándo la registró |
| `updatedBy` / `updatedAt` | string / datetime | Quién y cuándo la actualizó por última vez (`null` si nunca) |

**Respuestas:** `200` encontrado · `400 BAD_REQUEST` (falta `from` o `to`) · `404 RATE_NOT_FOUND`

**Ejecutar**
```bash
curl "http://localhost:8081/exchange-rates?from=USD&to=PEN"
```
```json
{"id":1,"fromCurrency":"USD","toCurrency":"PEN","rate":3.750000,"createdBy":"system","createdAt":"2026-12-14T17:15:23.727821","updatedBy":null,"updatedAt":null}
```

### 2. POST `/exchange-operations` — Registrar operación de cambio

Lo llama la API de Experiencia después de calcular la conversión.

**Headers:** `Content-Type: application/json` · `X-User` (opcional)

**Body** — `ExchangeOperationRequest`

| Campo | Tipo | Obligatorio | Regla |
|---|---|---|---|
| `userId` | number | Sí | > 0. Id del usuario en GoREST. |
| `userName` | string | Sí | No vacío. Nombre obtenido de GoREST. |
| `amount` | number | Sí | > 0. Monto inicial. |
| `fromCurrency` | string | Sí | 3 letras (ISO 4217) |
| `toCurrency` | string | Sí | 3 letras (ISO 4217) |
| `exchangeRate` | number | Sí | > 0. Tasa aplicada. |
| `convertedAmount` | number | Sí | > 0. Monto final. |

**Response 201** — `ExchangeOperationResponse`: los mismos campos, más:
- `id`;
- `processDate`, que es la fecha del proceso y la pone el servidor;
- `createdBy`, que viene de `X-User`.

**Respuestas:** `201` creado · `400 VALIDATION_ERROR`

**Ejecutar**
```bash
curl -X POST http://localhost:8081/exchange-operations \
  -H "Content-Type: application/json" -H "X-User: jose" \
  -d '{"userId":8735044,"userName":"Mohan Kumar","amount":100,"fromCurrency":"USD","toCurrency":"PEN","exchangeRate":3.75,"convertedAmount":375.00}'
```
```json
{"id":1,"userId":8735044,"userName":"Mohan Kumar","amount":100,"fromCurrency":"USD","toCurrency":"PEN","exchangeRate":3.75,"convertedAmount":375.00,"processDate":"2026-12-14T17:15:38.21","createdBy":"jose"}
```

### 3. POST `/exchange-rates` — Registrar tipo de cambio

**Headers:** `Content-Type: application/json` · `X-User` (opcional)

**Body** — `ExchangeRateRequest`

| Campo | Tipo | Obligatorio | Regla |
|---|---|---|---|
| `fromCurrency` | string | Sí | 3 letras (ISO 4217) |
| `toCurrency` | string | Sí | 3 letras (ISO 4217) |
| `rate` | number | Sí | > 0 |

**Response 201** — `ExchangeRateResponse`, igual que el endpoint 1.

**Respuestas:** `201` creado · `400 VALIDATION_ERROR` · `409 RATE_ALREADY_EXISTS` (el par ya existe; para cambiarlo se usa el `PUT`)

**Ejecutar**
```bash
curl -X POST http://localhost:8081/exchange-rates \
  -H "Content-Type: application/json" -H "X-User: admin" \
  -d '{"fromCurrency":"GBP","toCurrency":"PEN","rate":4.80}'
```
```json
{"id":7,"fromCurrency":"GBP","toCurrency":"PEN","rate":4.80,"createdBy":"admin","createdAt":"2026-12-14T17:20:01.12","updatedBy":null,"updatedAt":null}
```

### 4. PUT `/exchange-rates/{id}` — Actualizar tipo de cambio

**Path param:** `id`, el id del tipo de cambio (sale de la búsqueda o del alta).

**Headers:** `Content-Type: application/json` · `X-User` (opcional)

**Body** — `ExchangeRateRequest`, igual que el endpoint 3.

**Response 200** — `ExchangeRateResponse`, con `updatedBy` y `updatedAt` completos.

**Respuestas:** `200` actualizado · `400 VALIDATION_ERROR` · `404 RATE_NOT_FOUND` · `409 DATA_INTEGRITY` (el nuevo par choca con otro existente)

**Ejecutar**
```bash
curl -X PUT http://localhost:8081/exchange-rates/1 \
  -H "Content-Type: application/json" -H "X-User: admin" \
  -d '{"fromCurrency":"USD","toCurrency":"PEN","rate":3.80}'
```
```json
{"id":1,"fromCurrency":"USD","toCurrency":"PEN","rate":3.80,"createdBy":"system","createdAt":"2026-12-14T17:15:23.72","updatedBy":"admin","updatedAt":"2026-12-14T17:21:10.06"}
```

### 5. GET `/audit-logs` — Consultar trazas de auditoría

**Query params**: todos son opcionales y se combinan. Sin filtros, devuelve todas las trazas.

| Parámetro | Tipo | Regla |
|---|---|---|
| `entity` | string | `EXCHANGE_RATE` o `EXCHANGE_OPERATION` (no distingue mayúsculas) |
| `entityId` | number | Id del registro auditado |
| `action` | string | `RATE_CREATED`, `RATE_UPDATED` o `EXCHANGE_PERFORMED` (no distingue mayúsculas) |
| `performedBy` | string | Usuario que hizo la acción |

**Response 200**: es una lista ordenada de la traza más reciente a la más antigua. Si nada coincide, devuelve `[]`.

| Campo | Tipo | Descripción |
|---|---|---|
| `id` | number | Id de la traza |
| `entity` | string | Tipo de registro auditado |
| `entityId` | number | Id del registro auditado |
| `action` | string | Acción realizada |
| `performedBy` | string | Quién la hizo |
| `performedAt` | datetime | Cuándo |
| `detail` | string | Detalle de la acción (en las actualizaciones: valor anterior y nuevo) |

**Respuestas:** `200` OK · `400 BAD_REQUEST` (`entityId` no numérico)

**Ejecutar**
```bash
# Todas las trazas
curl "http://localhost:8081/audit-logs"

# Las conversiones que pidió "jose"
curl "http://localhost:8081/audit-logs?action=EXCHANGE_PERFORMED&performedBy=jose"

# El historial del tipo de cambio 1
curl "http://localhost:8081/audit-logs?entity=EXCHANGE_RATE&entityId=1"
```
```json
[
  {"id":3,"entity":"EXCHANGE_RATE","entityId":1,"action":"RATE_UPDATED","performedBy":"admin","performedAt":"2026-12-14T17:25:43.75","detail":"antes: USD->PEN rate=3.750000 | después: USD->PEN rate=3.80"}
]
```

### Contrato de error (`@RestControllerAdvice`)

Todos los errores tienen el mismo formato:

```json
{"timestamp":"2026-12-14T17:22:00","status":400,"code":"VALIDATION_ERROR","message":"Datos de entrada inválidos","path":"/exchange-rates","details":["fromCurrency: debe ser un código ISO de 3 letras","rate: must be greater than 0"]}
```

| HTTP | `code` | Cuándo |
|---|---|---|
| 400 | `VALIDATION_ERROR` | Campos inválidos. `details` indica qué campo falló. |
| 400 | `BAD_REQUEST` | JSON mal formado o parámetro faltante |
| 404 | `RATE_NOT_FOUND` | No existe el par de monedas o el id |
| 409 | `RATE_ALREADY_EXISTS` / `DATA_INTEGRITY` | Par de monedas duplicado |
| 500 | `INTERNAL_ERROR` | Error no controlado |

---

## Auditoría (traza)

Cada caso de uso que **modifica datos** escribe una fila en `audit_log`, **en la misma transacción** que la operación. Si falla la auditoría, la operación se revierte. La tabla **solo se escribe desde los casos de uso**: no hay endpoint para crear, modificar ni borrar trazas. Solo se consultan con `GET /audit-logs`.

| Caso de uso | `action` | `entity` | `detail` (ejemplo) |
|---|---|---|---|
| Registrar operación de cambio | `EXCHANGE_PERFORMED` | `EXCHANGE_OPERATION` | `usuario=Mohan Kumar (8735044) 100 USD -> 375.00 PEN rate=3.75` |
| Registrar tipo de cambio | `RATE_CREATED` | `EXCHANGE_RATE` | `GBP->PEN rate=4.80` |
| Actualizar tipo de cambio | `RATE_UPDATED` | `EXCHANGE_RATE` | `antes: USD->PEN rate=3.75 \| después: USD->PEN rate=3.80` |

`performed_by` es el usuario de `X-User`, es decir, el usuario autenticado en Experiencia. `performed_at` es la fecha y hora. A diferencia de `updated_by`, que solo guarda el último cambio, la traza **conserva todo el historial**.

---

## Modelo de datos (H2)

```mermaid
erDiagram
    EXCHANGE_RATE {
        BIGINT id PK
        VARCHAR from_currency
        VARCHAR to_currency
        DECIMAL rate
        VARCHAR created_by
        TIMESTAMP created_at
        VARCHAR updated_by
        TIMESTAMP updated_at
    }
    EXCHANGE_OPERATION {
        BIGINT id PK
        BIGINT user_id
        VARCHAR user_name
        DECIMAL amount
        VARCHAR from_currency
        VARCHAR to_currency
        DECIMAL exchange_rate
        DECIMAL converted_amount
        TIMESTAMP process_date
        VARCHAR created_by
    }
    AUDIT_LOG {
        BIGINT id PK
        VARCHAR entity
        BIGINT entity_id
        VARCHAR action
        VARCHAR performed_by
        TIMESTAMP performed_at
        VARCHAR detail
    }
    EXCHANGE_RATE ||--o{ AUDIT_LOG : "entity=EXCHANGE_RATE"
    EXCHANGE_OPERATION ||--o{ AUDIT_LOG : "entity=EXCHANGE_OPERATION"
```

- `exchange_operation` guarda lo que pide el reto: **nombre de usuario, monto inicial, monto final, tipo de cambio y fecha del proceso**, más `created_by`.
- `exchange_rate` tiene el par `(from_currency, to_currency)` como **único**.
- `audit_log` es la traza de auditoría. Se relaciona de forma lógica por `entity` + `entity_id`, sin FK.
- La base es **en memoria**: se borra al detener la aplicación.

Las tablas y los datos iniciales se crean al arrancar con **Flyway** (`src/main/resources/db/migration`).

---

## Cómo iniciar

**Requisitos:** Java 21 y Maven 3.9 o superior. No hace falta Docker ni instalar una base de datos.

```bash
cd exchange-support-api
mvn spring-boot:run
```

O generando el jar:

```bash
mvn clean package
java -jar target/exchange-support-api-1.0.0.jar
```

Para verificar que arrancó, abre http://localhost:8081/swagger-ui.html o ejecuta el `curl` del endpoint 1.

> **Orden de arranque:** inicia **primero esta API (8081)** y después la de Experiencia (8080), porque Experiencia la llama.

### Tests

```bash
mvn test
```

Son tests de integración con `WebTestClient` sobre H2 real. Cubren:
- búsqueda de tasa;
- tasa inexistente (404);
- alta y actualización, verificando **las dos filas de auditoría**;
- actualización de un id inexistente (404);
- par duplicado (409);
- validaciones (400);
- registro de operación, verificando su **fila de auditoría**;
- consulta de trazas con filtros (`GET /audit-logs`).

---

## Decisiones de diseño

- **Sin seguridad.** El enunciado solo exige autenticación en la API de Experiencia, y esta API es interna. En producción iría en una red privada, o validaría el mismo JWT.
- **El usuario auditado llega en el header `X-User`.** Experiencia saca el usuario del JWT y lo propaga, así Soporte no necesita conocer la seguridad.
- **Hay auditoría en dos niveles:**
  - columnas en cada tabla (`created_by`, `updated_by`) para consultar rápido el estado actual;
  - tabla `audit_log` para la **traza histórica** completa.
- **La auditoría es transaccional** (`@Transactional` reactivo con R2DBC): no puede existir una operación sin su traza.
- **La fecha del proceso la pone Soporte**, con la hora del servidor al guardar.
- **R2DBC y no JPA**: JPA bloquea el hilo y rompería el modelo reactivo.