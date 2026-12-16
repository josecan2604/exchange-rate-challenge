# Reto Backend — Tipo de cambio

Solución con **dos APIs reactivas** (Java 21 · Spring Boot 3.5 · WebFlux) que convierten un monto de una moneda a otra:

| Proyecto | Puerto | Rol |
|---|---|---|
| [`exchange-experience-api`](exchange-experience-api/README.md) | 8080 | **API de Experiencia**: cara al cliente, autenticación JWT, valida el usuario en GoREST y orquesta la conversión |
| [`exchange-support-api`](exchange-support-api/README.md) | 8081 | **API de Soporte**: única con acceso a base de datos (H2 + R2DBC + Flyway); tipos de cambio, operaciones y auditoría |

## Arquitectura

```mermaid
flowchart LR
    C[Cliente<br/>Postman / Frontend] -- "JWT" --> E[API Experiencia<br/>:8080]
    E -- "GET /public/v2/users/{id}" --> G[GoREST<br/>servicio externo<br/>gorest.co.in]
    E -- "GET /exchange-rates<br/>POST /exchange-operations + X-User" --> S[API Soporte<br/>:8081]
    A[Postman<br/>mantenimiento] -- "POST / PUT /exchange-rates" --> S
    S -- R2DBC --> H[(H2 en memoria)]
```

> **Nota:** este diseño cubre el alcance del reto y no incluye un API Gateway ni otros componentes de infraestructura. En un entorno de producción habría que incluir:
> - **API Gateway:** punto de entrada único, con validación del token, límite de peticiones y enrutamiento.
> - **Proveedor de identidad (IdP):** emite los tokens y publica la clave pública (JWKS), en lugar de que lo haga la API de Experiencia.
> - **mTLS y red privada** entre Experiencia y Soporte, para que solo los servicios autorizados puedan llamar a Soporte.
> - **Gestor de secretos (vault):** guarda las claves privadas y las credenciales.
> - **Base de datos persistente** en lugar de H2 en memoria.
> - **Observabilidad:** logs centralizados, métricas y trazas distribuidas.

### Endpoints

| API | Método | Endpoint | Descripción |
|---|---|---|---|
| Experiencia | POST | `/auth/register` | Registrar usuario |
| Experiencia | POST | `/auth/token` | Obtener JWT |
| Experiencia | POST | `/api/exchange` | Realizar tipo de cambio (requiere JWT) |
| Soporte | GET | `/exchange-rates?from=&to=` | Buscar tipo de cambio |
| Soporte | POST | `/exchange-rates` | Registrar tipo de cambio |
| Soporte | PUT | `/exchange-rates/{id}` | Actualizar tipo de cambio |
| Soporte | POST | `/exchange-operations` | Registrar operación (lo llama Experiencia) |
| Soporte | GET | `/audit-logs` | Consultar trazas de auditoría (filtros opcionales) |

El contrato completo de cada endpoint y cómo ejecutarlo está en el README de cada proyecto.

## Cómo iniciar

**Requisitos:** Java 21, Maven 3.9 o superior e internet (para GoREST). No hace falta Docker.

**1. Clona el repositorio**

```bash
git clone https://github.com/josecan2604/exchange-rate-challenge.git
cd exchange-rate-challenge
```

**2. Terminal 1: inicia primero Soporte** (desde la raíz del repositorio)

```bash
cd exchange-support-api
mvn spring-boot:run
```

**3. Terminal 2: luego inicia Experiencia** (desde la raíz del repositorio)

```bash
cd exchange-experience-api
mvn spring-boot:run
```

Para probar:
- **Postman:** importa [`exchange-experience-api/postman/reto-tipo-cambio.postman_collection.json`](exchange-experience-api/postman/reto-tipo-cambio.postman_collection.json) y ejecuta las peticiones en orden.
- **Swagger:**
  - Experiencia: http://localhost:8080/swagger-ui.html
  - Soporte: http://localhost:8081/swagger-ui.html
- **curl:** sigue los pasos del [README de Experiencia](exchange-experience-api/README.md#cómo-iniciar).

> **Windows:** los ejemplos `curl` están escritos para Bash. Ejecútalos en **Git Bash**; en PowerShell fallan por las comillas y los saltos de línea con `\`. También puedes usar Postman o Swagger.

### Tests

Desde la raíz del repositorio:

```bash
mvn -f exchange-support-api/pom.xml test
mvn -f exchange-experience-api/pom.xml test
```

## Evidencias de ejecución

Una llamada exitosa por endpoint, con los dos servicios levantados en local. Las imágenes muestran los requests y responses reales de cada llamada. El token que aparece ya no es válido: las claves se regeneran en cada arranque.

### API de Experiencia

**`POST /auth/register`**

![Registrar usuario](docs/evidencias/01-auth-register.png)

**`POST /auth/token`**

![Obtener token](docs/evidencias/02-auth-token.png)

**`POST /api/exchange`**

![Realizar tipo de cambio](docs/evidencias/03-exchange.png)

### API de Soporte

**`GET /exchange-rates`**

![Buscar tipo de cambio](docs/evidencias/06-buscar-tasa.png)

**`POST /exchange-rates`**

![Registrar tipo de cambio](docs/evidencias/07-registrar-tasa.png)

**`PUT /exchange-rates/{id}`**

![Actualizar tipo de cambio](docs/evidencias/08-actualizar-tasa.png)

**`POST /exchange-operations`**

![Registrar operación](docs/evidencias/09-registrar-operacion.png)

**`GET /audit-logs`**

![Consultar trazas de auditoría](docs/evidencias/10-auditoria.png)
