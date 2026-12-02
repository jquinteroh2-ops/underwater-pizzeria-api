# Introducción, problemática, justificación y objetivos

*Autor de la sección: Jose Antonio Quintero Herrera (Scrum Master e integrador).*

## Introducción

La ingeniería de software propone que un producto útil no nace del código sino de la comprensión del problema que se quiere resolver, de una planeación disciplinada y de una verificación constante de lo construido (Sommerville, 2016). Este trabajo colaborativo aplica ese principio a un caso real y cercano: la gestión del inventario y de las ventas de la Pizzería La Bahía, un negocio de barrio de Cartagena de Indias. El grupo Underwater diseñó, construyó, probó y desplegó un servicio web de tipo API REST que expone sus operaciones en formato JSON, implementado en Java 21 con el framework Spring Boot 3.3.5 y con persistencia en PostgreSQL 17, tal como lo exige la guía de la actividad.

El documento sigue la estructura solicitada por la asignatura. Primero se describe la problemática de la empresa, se justifica la solución y se plantean los objetivos. Luego se presenta la descripción detallada de la solución, organizada según las catorce instrucciones de la guía: descripción del proyecto, elicitación y requisitos, gestión con Scrum, casos de uso, modelo entidad-relación, diseño arquitectónico, diagramas de componentes y despliegue, pruebas unitarias con JUnit, principios SOLID y código limpio, despliegue en Docker, pruebas en Postman, repositorio en GitHub, documentación técnica y sustentación. El levantamiento y la especificación de requisitos se apoyaron en las prácticas recomendadas por el estándar IEEE 830 (IEEE, 1998) y por Pressman y Maxim (2020). Al final se discuten los resultados, se presentan las conclusiones y se reúnen las referencias en formato APA 7.

## Descripción de la empresa

La Pizzería La Bahía es un negocio familiar que vende pizzas, bebidas y acompañamientos para consumo en el local y a domicilio. Funciona principalmente en horario de tarde y noche, con una caja, una cocina y una pequeña bodega donde se guardan la harina, los quesos, las salsas, las carnes frías, los vegetales, las cajas de empaque y las bebidas. La propietaria administra las compras y el personal; un cajero recibe los pedidos y cobra, y un cocinero prepara los productos. Como ocurre en muchas microempresas del sector de comidas, el negocio no cuenta con un sistema de información: las compras se anotan a mano en hojas de papel y la existencia de cada insumo se estima a ojo o con un conteo al cierre del día.

## Descripción de la problemática

El problema central de la pizzería no es la falta de ventas sino la falta de control sobre lo que se consume para producirlas. Cada pizza que sale de la cocina gasta una cantidad concreta de harina, queso, salsa y empaque, pero ese consumo no se registra en ningún lado. La hoja de inventario solo refleja las compras, de modo que la dueña no sabe en tiempo real cuánto queso o cuánta harina le queda. El resultado más visible es que el negocio se queda sin un insumo en plena noche de venta y tiene que rechazar pedidos o salir a comprar de urgencia a un precio mayor que el de su proveedor habitual.

El segundo síntoma aparece al cierre. Cuando la dueña compara lo que compró con lo que vendió y con lo que queda en la bodega, las cifras no coinciden, y no existe forma de explicar la diferencia. Un faltante de dos kilos de queso puede deberse a porciones más grandes de lo debido, a un producto dañado, a un error de conteo o a una pérdida, pero sin un historial de movimientos todas esas causas se ven iguales. Además, las hojas de papel presentan problemas propios de la captura manual: el mismo insumo aparece con nombres distintos, hay entradas sin factura, ajustes sin motivo e incluso cantidades negativas imposibles de justificar.

El tercer síntoma es la imposibilidad de planear. Como no se conoce el consumo real por producto, la dueña no puede calcular cuántas pizzas de cada tipo puede preparar con lo que tiene ni anticipar cuándo debe hacer el siguiente pedido al proveedor. Las decisiones de compra se toman por intuición, lo que genera a la vez exceso de algunos insumos perecederos y escasez de otros. En síntesis, la problemática combina tres fallas: ausencia de descuento automático del inventario al vender, ausencia de trazabilidad de los movimientos y ausencia de alertas y de información para decidir las compras.

## Justificación

Un sistema de información que relacione cada venta con la receta de los productos ataca directamente las tres fallas descritas. Si cada producto del menú declara cuánto consume de cada insumo, el registro de una venta puede descontar automáticamente esas cantidades, el inventario se mantiene actualizado sin trabajo adicional del personal y la dueña sabe en cualquier momento qué tiene. Si cada cambio de existencias queda registrado en un kardex con su tipo, cantidad, saldo y motivo, cualquier diferencia se puede explicar y auditar. Y si el sistema compara la cantidad actual con un stock mínimo definido por insumo, puede avisar a tiempo qué hay que comprar y cuántas unidades de cada producto se pueden preparar.

La decisión de construir la solución como una API REST con formato JSON también está justificada. Una API separa la lógica del negocio de la forma en que el usuario la consume: la misma base de reglas puede ser usada hoy desde Postman o Swagger y más adelante desde una caja web, una aplicación móvil para el domiciliario o un tablero de reportes, sin rehacer el sistema (Fielding, 2000). Spring Boot es un framework maduro y ampliamente usado en la industria para este tipo de servicios, ofrece de forma integrada validación, acceso a datos con JPA, documentación OpenAPI y monitoreo de salud, y por ello permite que un equipo pequeño entregue un servicio robusto en poco tiempo (VMware, 2024). PostgreSQL aporta transacciones ACID, indispensables para que una venta descuente todos sus insumos o ninguno. Docker, por su parte, garantiza que el sistema se ejecute igual en el computador de cualquier integrante, en el del docente y, eventualmente, en un servidor del negocio (Docker Inc., 2024).

Desde el punto de vista académico, el proyecto permite aplicar de forma integrada los contenidos de la asignatura: el levantamiento de requisitos, el modelado con UML y con el modelo entidad-relación, el diseño arquitectónico, los principios SOLID, las pruebas automatizadas, el despliegue con contenedores y la gestión ágil con Scrum. Desde el punto de vista social, la solución responde a una necesidad común de las microempresas de la ciudad, que rara vez tienen acceso a software a la medida, y muestra que una herramienta sencilla y de bajo costo puede mejorar su operación.

## Objetivos

### Objetivo general

Diseñar y desarrollar un servicio web API REST con Java 21, Spring Boot 3 y PostgreSQL, desplegado en Docker y gestionado con la metodología ágil Scrum, que controle los insumos, las recetas de los productos y las ventas de la Pizzería La Bahía, descontando automáticamente el inventario y conservando la trazabilidad de cada movimiento.

### Objetivos específicos

1. Levantar los requisitos funcionales, los requisitos no funcionales y las reglas de negocio del sistema mediante entrevista, observación y revisión de los registros de la pizzería.
2. Gestionar el proyecto con Scrum, definiendo roles, Product Backlog, sprints y evidencias del trabajo en el tablero, los issues y los pull requests de GitHub.
3. Modelar el sistema con el diagrama de casos de uso, el modelo entidad-relación, el diseño arquitectónico en capas y los diagramas de componentes y de despliegue.
4. Implementar los módulos de insumos e inventario, productos y recetas, y ventas y reportes, aplicando principios SOLID, código limpio y refactorización.
5. Verificar el sistema con pruebas unitarias y de integración en JUnit 5 y con pruebas funcionales del API en Postman.
6. Desplegar la aplicación y la base de datos con Docker Compose y documentar el proyecto en un repositorio público de GitHub, con un manual de usuario y la documentación técnica.

## Descripción del proyecto

El producto es un microservicio llamado *pizzeria-labahia-api*, que expone sus operaciones bajo el prefijo `/api/v1` y se organiza en tres módulos funcionales. El módulo de **insumos e inventario** permite registrar la materia prima con su unidad de medida y su stock mínimo, registrar entradas de mercancía y ajustes por conteo físico, consultar el kardex de cada insumo y listar los insumos en alerta. El módulo de **productos y recetas** permite definir los productos del menú con su precio y su receta, es decir, la cantidad de cada insumo que consume una unidad, y calcular cuántas unidades se pueden preparar con el inventario disponible. El módulo de **ventas y reportes** registra las ventas descontando los insumos en una sola transacción, permite anularlas con un motivo devolviendo exactamente lo consumido y ofrece el resumen de ventas del día.

El alcance del proyecto se limita al servicio de backend. No incluye una interfaz gráfica propia, autenticación de usuarios ni facturación electrónica; estas funciones se proponen como trabajo futuro en la sección de discusión. Las Tablas siguientes resumen el equipo y las tecnologías.

{{TAB:equipo|Integrantes del grupo Underwater, roles y responsabilidades}}

| Integrante | Rol Scrum | Módulo de código | Sección del documento |
|---|---|---|---|
| Jose Antonio Quintero Herrera | Scrum Master e integrador | Base del proyecto (dominio, persistencia, errores, Docker), integración, datos iniciales y colección unificada | Problemática, justificación, objetivos, Scrum, resultados, conclusiones y ensamblado |
| Juan Sebastián Díaz González | Equipo de desarrollo | Insumos e inventario (`/api/v1/insumos`) | Elicitación, requisitos, reglas de negocio y casos de uso |
| Juan José Puello Valdez | Equipo de desarrollo | Productos y recetas (`/api/v1/productos`) | Modelo entidad-relación, diccionario de datos, arquitectura y SOLID |
| Isaac David Vásquez Ramos | Equipo de desarrollo | Ventas y reportes (`/api/v1/ventas`) | Componentes, despliegue, Docker, pruebas y manual de usuario |

{{TAB:tecnologias|Tecnologías utilizadas en el proyecto}}

| Elemento | Tecnología |
|---|---|
| Lenguaje y framework | Java 21 · Spring Boot 3.3.5 (Web, Data JPA, Validation, Actuator) |
| Base de datos | PostgreSQL 17 (H2 en memoria para las pruebas) |
| Documentación del API | OpenAPI 3 con springdoc 2.6 y Swagger UI |
| Pruebas | JUnit 5, Mockito, AssertJ, MockMvc, JaCoCo, Postman y Newman |
| Despliegue | Docker y Docker Compose |
| Gestión y colaboración | GitHub: repositorio, issues, milestones, ramas y pull requests |
| Diagramas | draw.io y PlantUML |

## Referencias usadas

Docker Inc. (2024). *Docker documentation*. https://docs.docker.com/

IEEE. (1998). *IEEE Std 830-1998: Recommended practice for software requirements specifications*. IEEE Computer Society.

Pressman, R. S., & Maxim, B. R. (2020). *Software engineering: A practitioner's approach* (9th ed.). McGraw-Hill.

Fielding, R. T. (2000). *Architectural styles and the design of network-based software architectures* [Tesis doctoral, University of California, Irvine]. https://ics.uci.edu/~fielding/pubs/dissertation/top.htm

Sommerville, I. (2016). *Software engineering* (10th ed.). Pearson.

VMware. (2024). *Spring Boot reference documentation*. https://docs.spring.io/spring-boot/
