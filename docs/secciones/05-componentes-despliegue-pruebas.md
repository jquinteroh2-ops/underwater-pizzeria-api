# 5. Componentes, despliegue y pruebas

La calidad de un servicio web no depende solo de que sus endpoints respondan con el código HTTP esperado. También exige una estructura interna comprensible, una topología de despliegue reproducible y una estrategia de pruebas que permita afirmar, con evidencia, que las reglas del negocio se cumplen. Esta sección documenta esos tres aspectos del API REST de Pizzería La Bahía: el diagrama de componentes, el diagrama de despliegue, el empaquetado con Docker y los resultados obtenidos con JUnit, JaCoCo y Postman. El enfoque sigue la idea de que la arquitectura debe describir tanto los elementos que componen el sistema como las relaciones y restricciones que los vinculan (Sommerville, 2016).

## 5.1 Diagrama de componentes

El API se empaqueta en un único artefacto ejecutable, `pizzeria-labahia-api.jar`, y se organiza internamente en capas: controladores, interfaces de servicio, implementaciones, repositorios y dominio. La Figura 6 presenta el diagrama de componentes UML del artefacto. En él se distinguen los componentes de frontera HTTP, las interfaces provistas y requeridas, las implementaciones de servicio, la persistencia y dos componentes transversales: el manejador global de errores y la documentación OpenAPI.

![Diagrama de componentes del API REST](../diagramas/componentes.png)

*Figura 6. Diagrama de componentes del API REST de Pizzería La Bahía. Elaboración propia.*

En la frontera del sistema se encuentran `InsumoController`, `ProductoController` y `VentaController`. Cada controlador expone un conjunto de operaciones REST y, en la notación de bola y socket, **requiere** la interfaz de servicio correspondiente: `InsumoService` e `InventarioService` en el caso de insumos, `ProductoService` en productos y `VentaService` en ventas. Los controladores no conocen las clases de implementación ni los detalles de JPA; solo traducen HTTP a DTO y delegan. Esa separación permite probar cada controlador con `@WebMvcTest` y un doble de prueba, sin levantar la base de datos.

Las interfaces constituyen el contrato estable del sistema. `InsumoServiceImpl` **provee** `InsumoService`; `InventarioServiceImpl` provee `InventarioService` y `MovimientoStockService`; `ProductoServiceImpl` provee `ProductoService`; y `VentaServiceImpl` provee `VentaService`. A su vez, `VentaServiceImpl` **requiere** `MovimientoStockService` para aplicar y revertir movimientos de inventario, además de los repositorios de ventas, productos e insumos. Esta decisión es deliberada: el módulo de ventas no depende de la implementación completa del inventario, sino de un contrato pequeño y estable. Gracias a ello, ventas e inventario pudieron desarrollarse en paralelo y las pruebas unitarias de ventas pudieron usar un `@Mock` de `MovimientoStockService` (Martin, 2017).

La capa de persistencia está formada por `VentaRepository`, `ProductoRepository`, `InsumoRepository` y `MovimientoInventarioRepository`, todos basados en Spring Data JPA. Los repositorios **requieren** el `EntityManager` y la fuente de datos configurada por Spring Boot, y se comunican con PostgreSQL mediante JDBC. El dominio (`Venta`, `DetalleVenta`, `Producto`, `LineaReceta`, `Insumo`, `MovimientoInventario`) concentra las reglas que no dependen de la infraestructura, como el cálculo del total, la validación de stock y el estado de la venta.

`GlobalExceptionHandler` es un componente transversal anotado con `@RestControllerAdvice`. Intercepta las excepciones de dominio y las traduce a un JSON uniforme con los campos `status`, `error`, `mensaje`, `ruta`, `fecha` y `detalles`. También lo son la configuración de springdoc-openapi, que publica la interfaz Swagger UI, y `DatosIniciales`, que carga un catálogo de ejemplo cuando la base está vacía. La corrección de la anulación se apoya en el contrato `MovimientoStockService.revertirVenta(...)`: `VentaServiceImpl.anular()` delega en ese método para que el inventario revierta exactamente los movimientos `VENTA` registrados en el kardex, sin recalcular el consumo con la receta actual del producto.

## 5.2 Diagrama de despliegue

La Figura 7 muestra la topología de despliegue local. El nodo *Equipo del cliente* representa al usuario que utiliza Postman o un navegador. Ese nodo se comunica por HTTP con el puerto 8080 del nodo *Docker host*. Dentro del host, Docker Compose crea una red interna y dos contenedores: `api` y `db`. El contenedor `api` ejecuta la imagen construida a partir de `eclipse-temurin:21-jre-alpine` y contiene el artefacto `pizzeria-labahia-api.jar`; el contenedor `db` ejecuta `postgres:17-alpine` y persiste los datos en el volumen `pgdata`. La API se conecta a PostgreSQL por JDBC en el puerto 5432 de la red interna, mientras que el puerto 5433 del host se publica para inspección local de la base. El contenedor de base de datos no se expone a Internet y la contraseña se toma de la variable `DB_PASSWORD`, con un valor por defecto solo para desarrollo.

![Diagrama de despliegue con Docker](../diagramas/despliegue.png)

*Figura 7. Diagrama de despliegue del API REST con Docker Compose. Elaboración propia.*

El arranque está ordenado por dependencias: el servicio `api` declara `depends_on` con la condición `service_healthy` sobre `db`. Esto significa que la API no intenta conectarse hasta que PostgreSQL responde al *healthcheck* `pg_isready`. La API también publica su propio *healthcheck* sobre `/actuator/health`, de modo que Docker puede reiniciarla o reportarla como no saludable si deja de responder. En la verificación realizada, `docker compose ps` mostró los contenedores `labahia-api` y `labahia-db` en estado `healthy`, y la consulta a `http://localhost:8080/actuator/health` devolvió `{"status":"UP"}`.

## 5.3 Despliegue con Docker

El `Dockerfile` utiliza una construcción multi-etapa. La primera etapa parte de `maven:3.9-eclipse-temurin-21`, copia el `pom.xml`, descarga las dependencias con `dependency:go-offline` y luego copia el código fuente y ejecuta `mvn package`. Esa etapa compila con Java 21 y corre las pruebas JUnit dentro de la imagen, por lo que un fallo de pruebas impide construir el artefacto. La segunda etapa parte de `eclipse-temurin:21-jre-alpine`, crea un grupo y un usuario sin privilegios (`app`), copia únicamente el `.jar` desde la etapa anterior, lo ejecuta con ese usuario, expone el puerto 8080 y declara un `HEALTHCHECK` que consulta `/actuator/health` cada 15 segundos. El comando final es `java -XX:MaxRAMPercentage=75 -jar app.jar`.

La separación en etapas reduce el tamaño y la superficie de ataque de la imagen final: las herramientas de compilación, el código fuente y el repositorio Maven no se copian a la imagen de ejecución. El usuario no root limita el impacto de una vulnerabilidad en la aplicación. El `compose.yaml` completa el despliegue con dos servicios. `db` usa `postgres:17-alpine`, define `POSTGRES_DB=labahia`, `POSTGRES_USER=labahia` y `POSTGRES_PASSWORD=${DB_PASSWORD:-labahia}`, publica `5433:5432`, monta el volumen `pgdata` y comprueba la disponibilidad con `pg_isready`. `api` se construye desde el directorio actual, espera a que `db` esté saludable, recibe `DB_URL=jdbc:postgresql://db:5432/labahia`, `DB_USER`, `DB_PASSWORD` y `DATOS_INICIALES=true`, y publica `8080:8080`.

Los comandos de operación son:

```bash
docker compose up -d --build
docker compose ps
curl http://localhost:8080/actuator/health
docker compose logs -f api
docker compose down
```

`docker compose down` detiene los contenedores pero conserva el volumen `pgdata`; para borrar también los datos se usa `docker compose down -v`. En un entorno real conviene cambiar la contraseña por un secreto, no publicar el puerto 5433 y programar copias de seguridad del volumen. La documentación de Docker recomienda este tipo de configuración declarativa para reproducir entornos (Docker Inc., 2024), y Spring Boot documenta las propiedades y el *healthcheck* utilizados (VMware, 2024).

## 5.4 Estrategia y resultados de las pruebas

La estrategia sigue la pirámide de pruebas: muchas pruebas unitarias rápidas, pruebas de controlador con `MockMvc`, pruebas de integración con Spring y H2, y un conjunto reducido de pruebas funcionales contra el sistema desplegado (Fowler, 2012). Las pruebas unitarias se escribieron con JUnit 5, AssertJ y Mockito; las de controlador con `@WebMvcTest`; la de integración con `@SpringBootTest`, `@AutoConfigureMockMvc` y una base H2 en memoria. Todas se ejecutan con `.\mvnw.cmd -B clean test "-Djacoco.skip=true"` sin necesidad de Docker.

**Tabla 5.1.** Clases de prueba JUnit y resultados (49 pruebas, 0 fallos, 0 errores).

| Clase de prueba | Pruebas | Qué valida |
|---|---:|---|
| `ModeloDominioTest` (`InsumoTests`, `ProductoTests`, `VentaTests`) | 10 | Reglas del dominio: stock no negativo, alerta en el mínimo, producto vendible, anulación y cálculo del total. |
| `InsumoServiceImplTest` | 4 | Creación con movimiento `INICIAL`, nombres duplicados, borrado lógico y conservación del historial. |
| `InventarioServiceImplTest` | 6 | Entradas, ajustes por conteo, contrato con ventas y reversión exacta del kardex. |
| `ProductoServiceImplTest` | 7 | Receta válida, nombres duplicados, insumos repetidos y cálculo de disponibilidad. |
| `VentaServiceImplTest` | 8 | Registro atómico, consumo agrupado, stock insuficiente, producto inválido, anulación y resumen. |
| `InsumoControllerTest` | 3 | Respuestas HTTP y validación de DTO de insumos. |
| `ProductoControllerTest` | 3 | Respuestas HTTP y validación de DTO de productos. |
| `VentaControllerTest` | 3 | `POST` válido (201), `items` vacío (400) y motivo corto (400). |
| `VentaFlujoIntegracionTest` | 5 | Flujo completo insumos → producto → venta → descuento → anulación → devolución, errores 400/404/409 y regresión de receta modificada. |
| **Total** | **49** | **0 fallos, 0 errores** |

La medición de cobertura con JaCoCo, generada en `target/site/jacoco/index.html`, reportó **83,3 % de líneas cubiertas (404 de 485)** y **75,9 % de ramas cubiertas (85 de 112)**. El comando utilizado fue `.\mvnw.cmd -B test`; la construcción terminó con `BUILD SUCCESS`. Cabe señalar que el equipo ejecutó Maven con una versión reciente del JDK que emite una advertencia de JaCoCo sobre la versión del archivo de clase, pero esa advertencia no altera el resultado: el artefacto se compila y se ejecuta con Java 21 tanto en local como dentro de la imagen Docker.

### 5.4.1 Regresión de la anulación

Durante la verificación se identificó un defecto real en la anulación. La implementación original recalculaba el consumo con la receta *actual* del producto. Si la receta cambiaba después de la venta, la devolución no coincidía con lo que había salido del inventario. El caso reproducible es: se venden 2 pizzas con una receta de 100 g (200 g consumidos), se cambia la receta a 50 g y se anula la venta. El código original devolvía 100 g y dejaba el stock en 900 en lugar de 1000.

La corrección introduce `MovimientoStockService.revertirVenta(...)`, que lee los movimientos `VENTA` de la venta, los agrupa por insumo y registra movimientos `ANULACION` con las cantidades exactas del kardex. La prueba `VentaFlujoIntegracionTest#anulacionConRecetaModificada` reproduce el escenario y verifica que el stock vuelve a 1000 y que el kardex registra una `ANULACION` de 200. La prueba falla con el código original (`expected:<1000> but was:<900>`) y pasa con la corrección. Las pruebas unitarias de `InventarioServiceImplTest` cubren además la reversión exacta y el caso de una venta sin movimientos, que se rechaza con `ReglaNegocioException`.

### 5.4.2 Pruebas funcionales con Postman y Newman

Las pruebas funcionales se ejecutaron con Newman contra la API levantada con Docker Compose y PostgreSQL real. La colección unificada del equipo, `postman/Pizzeria-LaBahia-API.postman_collection.json`, contiene 31 peticiones y 41 aserciones, distribuidas en estado, insumos, productos, ventas y errores; todas finalizaron correctamente. La colección específica del módulo, `postman/ventas.postman_collection.json`, es autocontenida y contiene 13 peticiones y 38 aserciones, incluido el escenario de regresión de la receta modificada.

**Tabla 5.2.** Peticiones de la colección del módulo de ventas y resultado obtenido.

| # | Petición | Resultado esperado | Obtenido |
|---:|---|---|---|
| 1 | `POST /api/v1/insumos` | 201; insumo con 1000 g | 201; `cantidadActual: 1000` |
| 2 | `POST /api/v1/productos` | 201; receta de 100 g | 201; `cantidadPorUnidad: 100` |
| 3 | `GET /productos/{id}/disponibilidad` | 200; 10 unidades posibles | 200; `unidadesPosibles: 10` |
| 4 | `POST /api/v1/ventas` (2 pizzas) | 201; total 40000 | 201; `estado: CONFIRMADA`, `total: 40000` |
| 5 | `GET /insumos/{id}` | 200; quedan 800 g | 200; `cantidadActual: 800` |
| 6 | `GET /ventas/{id}` | 200; venta confirmada | 200; `id` y `detalle` correctos |
| 7 | `GET /ventas` | 200; la venta aparece en el día | 200; venta incluida |
| 8 | `GET /ventas/resumen` | 200; al menos 1 confirmada | 200; total y productos reportados |
| 9 | `PUT /productos/{id}` (receta 50 g) | 200; receta actualizada | 200; `cantidadPorUnidad: 50` |
| 10 | `POST /ventas/{id}/anulacion` | 200; estado `ANULADA` | 200; `estado: ANULADA` |
| 11 | `GET /insumos/{id}` | 200; regresa a 1000 g | 200; `cantidadActual: 1000` |
| 12 | `GET /insumos/{id}/movimientos` | 200; última `ANULACION` de 200 | 200; `cantidad: 200`, `saldo: 1000` |
| 13 | `POST /ventas/{id}/anulacion` (repetida) | 422; regla de negocio | 422; mensaje de venta ya anulada |

Los comandos de ejecución y sus resúmenes reales fueron:

```bash
npx newman run postman/ventas.postman_collection.json
# 13 requests, 38 assertions, 0 failed

npx newman run postman/Pizzeria-LaBahia-API.postman_collection.json
# 31 requests, 41 assertions, 0 failed
```

La combinación de pruebas unitarias, de integración y funcionales permite afirmar que el módulo de ventas no solo compila, sino que conserva las reglas del negocio en escenarios normales y en el caso límite que motivó la corrección. La colección específica queda como evidencia reproducible para el docente y para el equipo.

## 5.5 Referencias

Docker Inc. (2024). *Docker documentation*. https://docs.docker.com/

Fowler, M. (2012). *TestPyramid*. https://martinfowler.com/bliki/TestPyramid.html

Martin, R. C. (2017). *Clean architecture: A craftsman's guide to software structure and design*. Prentice Hall.

Postman Inc. (2024). *Postman documentation*. https://learning.postman.com/docs/

Pressman, R. S., & Maxim, B. R. (2020). *Software engineering: A practitioner's approach* (9th ed.). McGraw-Hill.

Sommerville, I. (2016). *Software engineering* (10th ed.). Pearson.

The JUnit Team. (2024). *JUnit 5 user guide*. https://junit.org/junit5/docs/current/user-guide/

VMware. (2024). *Spring Boot reference documentation* (3.3). https://docs.spring.io/spring-boot/
