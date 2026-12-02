# Resultados, discusión y conclusiones

*Autor de la sección: Jose Antonio Quintero Herrera (Scrum Master e integrador).*

## Repositorio y documentación técnica

El código fuente, los diagramas (en formato editable `.drawio` y `.puml`, y exportados a PNG), las colecciones de Postman, las capturas de las pruebas, las guías de trabajo del equipo y este documento están en el repositorio público `https://github.com/jquinteroh2-ops/underwater-pizzeria-api`. El archivo `README.md` describe el problema, las tecnologías, la arquitectura, los endpoints, la forma de ejecutar el proyecto y lo que hizo cada integrante.

La documentación técnica del proyecto se compone de cuatro piezas complementarias. La primera es la documentación interactiva del API, generada automáticamente a partir del código con springdoc-openapi y publicada en Swagger UI (`/swagger-ui.html`), donde cada endpoint muestra sus parámetros, sus esquemas de entrada y salida, ejemplos y los códigos de respuesta posibles. La segunda es el Javadoc de las interfaces de servicio, que documenta el contrato de cada caso de uso. La tercera son los diagramas de diseño presentados en este documento. La cuarta es el manual de usuario, que explica cómo poner en marcha el sistema y recorrer la operación de un día. La Tabla siguiente resume los endpoints del API.

{{TAB:endpoints|Endpoints del API REST (prefijo /api/v1)}}

| Método | Ruta | Descripción |
|---|---|---|
| POST · GET | `/insumos` | Crear insumo · listar insumos activos |
| GET · PUT · DELETE | `/insumos/{id}` | Consultar · actualizar · desactivar (borrado lógico) |
| POST | `/insumos/{id}/entradas` | Registrar entrada de mercancía |
| POST | `/insumos/{id}/ajustes` | Ajuste por conteo físico |
| GET | `/insumos/{id}/movimientos` | Kardex del insumo |
| GET | `/insumos/alertas` | Insumos con stock bajo |
| POST · GET | `/productos` | Crear producto con receta · listar |
| GET · PUT · DELETE | `/productos/{id}` | Consultar · actualizar · desactivar |
| GET | `/productos/{id}/disponibilidad` | Unidades que se pueden preparar e insumo limitante |
| POST · GET | `/ventas` | Registrar venta · ventas del día (`?fecha=`) |
| GET | `/ventas/{id}` | Consultar venta |
| POST | `/ventas/{id}/anulacion` | Anular venta con motivo |
| GET | `/ventas/resumen` | Resumen del día (`?fecha=`) |

{{FIG:swagger|Documentación interactiva del API en Swagger UI|img_old/p30_0.png}}

## Sustentación

La sustentación se realiza el 5 de diciembre de 2026 con una demostración en vivo del sistema levantado con `docker compose up` y se apoya en un video del grupo de 12 a 16 minutos, en el que cada integrante presenta su parte con el proyecto corriendo en su propio computador.

{{TAB:sustentacion|Orden de la sustentación}}

| Orden | Integrante | Tema |
|---:|---|---|
| 1 | Jose Antonio Quintero Herrera | Presentación del grupo, la empresa y el problema; objetivos; Scrum en GitHub; arquitectura general y repositorio |
| 2 | Juan Sebastián Díaz González | Requisitos, reglas de negocio y casos de uso; demostración del módulo de insumos |
| 3 | Juan José Puello Valdez | Modelo entidad-relación, arquitectura en capas y SOLID; demostración del módulo de productos |
| 4 | Isaac David Vásquez Ramos | Componentes y despliegue en Docker; demostración de ventas y anulación; pruebas JUnit y Postman |
| 5 | Jose Antonio Quintero Herrera | Resultados y conclusiones |

Enlace del video: *pendiente de publicación*.

## Resultados

El resultado principal es un API REST funcional que cubre los doce requisitos funcionales y las nueve reglas de negocio levantadas en la elicitación. La Tabla siguiente resume las métricas verificables del producto al cierre del Sprint 3, obtenidas con JUnit 5 (The JUnit Team, 2024), JaCoCo y Newman, el ejecutor de colecciones de Postman (Postman Inc., 2024).

{{TAB:metricas|Resultados verificables del proyecto}}

| Indicador | Resultado |
|---|---|
| Historias de usuario completadas | 10 de 10 (43 puntos de historia) |
| Endpoints REST | 20 operaciones en 3 recursos (`insumos`, `productos`, `ventas`) |
| Pruebas JUnit (unitarias, de controlador y de integración) | 49 pruebas, 0 fallos, 0 errores (`BUILD SUCCESS`) |
| Cobertura de código (JaCoCo) | 83,3 % de líneas (404 de 485) y 75,9 % de ramas (85 de 112) |
| Pruebas funcionales en Postman/Newman | Colección unificada: 31 peticiones y 41 aserciones; ventas: 13 y 38; productos: 10 y 20; todas sin fallos |
| Despliegue | 2 contenedores (`labahia-api` y `labahia-db`) en estado `healthy` con un solo comando |
| Trabajo colaborativo | 8 pull requests de 4 integrantes, 13 issues y 3 milestones en GitHub |

{{CODE:junit|Ejecución de la suite de pruebas JUnit con Maven (resumen de la salida real)}}

```text
[INFO] Tests run: 3, Failures: 0, Errors: 0 -- in ...controller.InsumoControllerTest
[INFO] Tests run: 5, Failures: 0, Errors: 0 -- in ...controller.VentaFlujoIntegracionTest
[INFO] Tests run: 3, Failures: 0, Errors: 0 -- in ...controller.VentaControllerTest
[INFO] Tests run: 3, Failures: 0, Errors: 0 -- in ...controller.ProductoControllerTest
[INFO] Tests run: 4, Failures: 0, Errors: 0 -- in ...service.InsumoServiceImplTest
[INFO] Tests run: 7, Failures: 0, Errors: 0 -- in ...service.ProductoServiceImplTest
[INFO] Tests run: 6, Failures: 0, Errors: 0 -- in ...service.InventarioServiceImplTest
[INFO] Tests run: 8, Failures: 0, Errors: 0 -- in ...service.VentaServiceImplTest
[INFO] Tests run: 3, Failures: 0, Errors: 0 -- in ...domain.ModeloDominioTest$VentaTests
[INFO] Tests run: 3, Failures: 0, Errors: 0 -- in ...domain.ModeloDominioTest$ProductoTests
[INFO] Tests run: 4, Failures: 0, Errors: 0 -- in ...domain.ModeloDominioTest$InsumoTests
[INFO] Tests run: 49, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

Más allá de las cifras, el sistema resuelve las tres fallas que dieron origen al proyecto. Primero, el inventario se descuenta solo: al registrar una venta, el servicio multiplica la receta de cada producto por la cantidad vendida, agrupa el consumo por insumo, verifica que todo alcance y descuenta en una única transacción; si un insumo no alcanza, la venta completa se rechaza con un mensaje que indica cuánto hay y cuánto se necesita. Segundo, cada cambio de existencias queda en el kardex con su tipo, cantidad, saldo y motivo, de modo que la dueña puede explicar cualquier diferencia, incluso las anulaciones, que devuelven exactamente lo consumido. Tercero, el sistema informa qué insumos están en alerta y cuántas unidades de cada producto se pueden preparar, lo que convierte la compra a proveedores en una decisión basada en datos.

## Discusión

La arquitectura en capas con un dominio rico resultó adecuada para el tamaño del problema. Poner las reglas críticas dentro de las entidades, como que el stock nunca quede negativo o que una venta solo se anule una vez, hizo que esas reglas se cumplieran sin importar qué servicio las usara, y permitió probarlas en milisegundos sin Spring ni base de datos. La segregación de interfaces fue decisiva para el trabajo colaborativo: como el módulo de ventas dependía solo del contrato `MovimientoStockService` y no de toda la implementación del inventario, Isaac pudo desarrollar y probar ventas con un doble de Mockito mientras Juan Sebastián terminaba inventario. Este resultado coincide con lo que plantea Martin (2017): los límites arquitectónicos bien trazados son, ante todo, una herramienta para que varios equipos trabajen sin estorbarse.

El defecto de la anulación merece una reflexión aparte. Las pruebas unitarias de ventas pasaban, porque cada una verificaba su caso de manera aislada; el error solo aparecía al combinar dos operaciones válidas (vender y luego modificar la receta) antes de anular. Esto confirma el valor de la pirámide de pruebas (Fowler, 2012): las pruebas unitarias son la base, pero se necesitan pruebas de integración sobre los flujos completos del negocio. La corrección también mejoró el diseño, porque el kardex pasó de ser un simple registro histórico a ser la fuente de verdad para revertir operaciones.

El proyecto tiene limitaciones que el equipo reconoce. El API no incluye autenticación ni autorización, de modo que cualquier cliente con acceso a la red puede registrar o anular ventas; en un despliegue real sería indispensable agregar Spring Security con tokens JWT y roles para administradora, cajero y cocinero. La base de datos se crea con `ddl-auto: update`, lo que es práctico en desarrollo pero no ofrece el control de versiones del esquema que darían herramientas como Flyway o Liquibase. No existe una interfaz gráfica propia; el personal de la pizzería no usaría Postman, por lo que el siguiente paso natural es una aplicación web de caja que consuma este API. Tampoco se hicieron pruebas de carga para verificar formalmente el requisito de rendimiento, aunque el volumen de una pizzería de barrio está muy por debajo de lo que soporta la combinación de Spring Boot y PostgreSQL. Finalmente, la elicitación se hizo con un Product Owner simulado por el equipo a partir del caso; una validación con la usuaria real permitiría ajustar las recetas, las unidades y los mínimos.

Como trabajo futuro se proponen: (1) seguridad con JWT y roles; (2) migraciones versionadas del esquema; (3) una interfaz web o móvil para caja y cocina; (4) reportes de consumo teórico frente a consumo real, para detectar mermas; (5) órdenes de compra a proveedores generadas a partir de las alertas; y (6) integración continua con GitHub Actions para ejecutar las pruebas en cada pull request.

## Conclusiones

El API REST desarrollado resuelve el problema central de la Pizzería La Bahía: cada venta descuenta automáticamente los insumos según la receta, el sistema avisa cuándo comprar y cuántas unidades de cada producto se pueden preparar, y el kardex permite explicar cualquier diferencia de inventario. Con ello se cumple el objetivo general de diseñar y desarrollar un servicio web con Java, Spring Boot y PostgreSQL, desplegado en Docker y gestionado con Scrum.

Los objetivos específicos también se alcanzaron. Los requisitos y las reglas de negocio se levantaron con tres técnicas de elicitación y se trazaron hasta las pruebas que los verifican. El sistema se modeló con casos de uso, un modelo entidad-relación en tercera forma normal, una arquitectura en capas y diagramas de componentes y despliegue. Los tres módulos se implementaron aplicando SOLID, código limpio y refactorizaciones concretas. La calidad se verificó con 49 pruebas JUnit, una cobertura superior al 80 % de las líneas y colecciones de Postman ejecutadas contra el sistema desplegado.

Separar el sistema en capas y en módulos con contratos claros permitió que cuatro personas trabajaran en paralelo sobre el mismo repositorio, y las pruebas automatizadas dieron la confianza necesaria para integrar el trabajo de todos. Docker hizo que cualquier integrante, y el docente, puedan levantar la aplicación completa con un solo comando, y la gestión con Scrum apoyada en issues, milestones, ramas y pull requests dejó evidencia verificable del aporte de cada integrante.

Finalmente, el proyecto mostró que la ingeniería de software no es solo programar: el defecto de la anulación se encontró gracias a la revisión del incremento y a las pruebas de integración, se corrigió con un cambio de diseño y quedó protegido con una prueba de regresión. Ese ciclo de inspección y adaptación es, en pequeña escala, el que la asignatura propone para cualquier producto de software.

## Referencias usadas

Postman Inc. (2024). *Postman documentation*. https://learning.postman.com/docs/

The JUnit Team. (2024). *JUnit 5 user guide*. https://junit.org/junit5/docs/current/user-guide/


Fowler, M. (2012). *TestPyramid*. https://martinfowler.com/bliki/TestPyramid.html

Martin, R. C. (2017). *Clean architecture: A craftsman's guide to software structure and design*. Prentice Hall.
