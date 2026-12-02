# API REST Pizzería La Bahía — Inventario y ventas (Spring Boot)

Trabajo colaborativo contextualizado · **Ingeniería de Software** · Universidad de Cartagena (CTEV) · Grupo **Underwater**

| Integrante | Rol | Módulo |
|---|---|---|
| Jose Antonio Quintero Herrera | Scrum Master · líder | Base del proyecto, integración, Docker |
| Juan Sebastián Díaz González | Developer | Insumos e inventario |
| Juan José Puello Valdez | Developer | Productos y recetas |
| Isaac David Vásquez Ramos | Developer | Ventas y reportes |

**Empresa:** Pizzería La Bahía, pizzería de barrio en Cartagena. Lleva el inventario en hojas de papel: no sabe cuánto
queso o harina le queda, se queda sin insumos en plena venta y no puede explicar las diferencias al cerrar.
**Solución:** un microservicio REST (JSON) que controla los insumos, las recetas de cada producto y las ventas.
Cada venta descuenta los insumos según la receta y cada anulación los devuelve, con historial (kardex).

| | |
|---|---|
| Lenguaje / framework | Java 21 · Spring Boot 3.3.5 (Web, Data JPA, Validation, Actuator) |
| Base de datos | PostgreSQL 17 (H2 en memoria solo para pruebas) |
| Documentación | OpenAPI/Swagger en http://localhost:8080/swagger-ui.html |
| Pruebas | JUnit 5, Mockito, MockMvc, AssertJ, JaCoCo — **49 pruebas** |
| Pruebas funcionales | Postman — colección unificada (31 peticiones, 41 aserciones) y colección del módulo de ventas `postman/ventas.postman_collection.json` (13 peticiones, 38 aserciones) |
| Despliegue | Docker (Dockerfile multi-etapa + docker compose) |
| Metodología | Scrum (tablero en *Projects*, sprints como *Milestones*) |

## Guía de trabajo del equipo

Antes de empezar, cada integrante lee [`docs/equipo/00-LEEME-PRIMERO-EQUIPO.md`](docs/equipo/00-LEEME-PRIMERO-EQUIPO.md) y su archivo:

- [Jose — base, Scrum e integración](docs/equipo/01-JOSE-base-integracion-scrum.md)
- [Juan Sebastián — insumos e inventario](docs/equipo/02-JUAN-SEBASTIAN-insumos-inventario.md)
- [Juan José — productos y recetas](docs/equipo/03-JUAN-JOSE-productos-recetas.md)
- [Isaac — ventas y reportes](docs/equipo/04-ISAAC-ventas-reportes.md)

## Ejecutar

```bash
mvn test                    # o ./mvnw test  ·  mvnw.cmd test en Windows
docker compose up --build   # PostgreSQL (5433) + API (8080)
```
Salud: http://localhost:8080/actuator/health · Swagger: http://localhost:8080/swagger-ui.html

Al iniciar con la base vacía se carga un catálogo de ejemplo (10 insumos y 4 productos).

## Endpoints (`/api/v1`)

| Método | Ruta | Descripción |
|---|---|---|
| POST · GET | `/insumos` | Crear insumo · listar activos |
| GET · PUT · DELETE | `/insumos/{id}` | Consultar · actualizar · desactivar |
| POST | `/insumos/{id}/entradas` | Entrada de mercancía |
| POST | `/insumos/{id}/ajustes` | Ajuste por conteo físico |
| GET | `/insumos/{id}/movimientos` | Kardex |
| GET | `/insumos/alertas` | Insumos con stock bajo |
| POST · GET | `/productos` | Crear producto con receta · listar |
| GET · PUT · DELETE | `/productos/{id}` | Consultar · actualizar · desactivar |
| GET | `/productos/{id}/disponibilidad` | Unidades que se pueden preparar |
| POST · GET | `/ventas` (`?fecha=`) | Registrar venta · ventas del día |
| GET | `/ventas/{id}` | Consultar venta |
| POST | `/ventas/{id}/anulacion` | Anular venta |
| GET | `/ventas/resumen` (`?fecha=`) | Resumen del día |

Errores: `{"status","error","mensaje","ruta","fecha","detalles"}` (400 validación · 404 no existe · 409 duplicado o sin stock · 422 regla de negocio).

## Arquitectura en capas

```
controller  →  service (interfaces)  →  service/impl  →  repository (Spring Data)  →  PostgreSQL
   ↑ DTO (records) + mapper                 ↓ reglas de negocio en domain/model (entidades)
config: GlobalExceptionHandler (errores JSON), OpenApiConfig
```
