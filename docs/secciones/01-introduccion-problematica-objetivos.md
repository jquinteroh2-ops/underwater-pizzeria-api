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

Las causas de esta situación son identificables. La primera es tecnológica: el negocio no tiene ninguna herramienta que conecte el registro de una venta con el consumo de ingredientes, de modo que esa relación depende de la memoria del personal. La segunda es organizacional: en las horas de mayor demanda la prioridad es atender pedidos, y la actualización de las hojas queda para después o no se hace. La tercera es de método: no existen reglas escritas sobre cómo registrar una compra, un ajuste o una pérdida, por lo que cada persona anota de forma distinta. Las consecuencias se acumulan: pedidos rechazados por falta de un insumo, compras urgentes a mayor precio, sobrestock de productos perecederos que se dañan y, sobre todo, la imposibilidad de saber si las diferencias de inventario se deben a errores, a mermas o a pérdidas.

Un ejemplo ilustra el problema. Supóngase que la pizzería inicia la noche con 8 kilogramos de queso mozzarella y que cada pizza mediana consume 150 gramos. Tras vender 40 pizzas se han consumido 6 kilogramos, pero como ese consumo no se registra, la hoja sigue mostrando 8. Cuando el cocinero advierte que el queso se acabó, ya hay pedidos tomados que no se pueden preparar. Al día siguiente, la dueña compra según lo que dice la hoja y vuelve a quedarse corta. Este tipo de falla, frecuente en las microempresas que gestionan su inventario de forma manual, es la que el proyecto busca eliminar (Pressman y Maxim, 2020).

## Justificación

Un sistema de información que relacione cada venta con la receta de los productos ataca directamente las tres fallas descritas. Si cada producto del menú declara cuánto consume de cada insumo, el registro de una venta puede descontar automáticamente esas cantidades, el inventario se mantiene actualizado sin trabajo adicional del personal y la dueña sabe en cualquier momento qué tiene. Si cada cambio de existencias queda registrado en un kardex con su tipo, cantidad, saldo y motivo, cualquier diferencia se puede explicar y auditar. Y si el sistema compara la cantidad actual con un stock mínimo definido por insumo, puede avisar a tiempo qué hay que comprar y cuántas unidades de cada producto se pueden preparar.

La decisión de construir la solución como una API REST con formato JSON también está justificada. Una API separa la lógica del negocio de la forma en que el usuario la consume: la misma base de reglas puede ser usada hoy desde Postman o Swagger y más adelante desde una caja web, una aplicación móvil para el domiciliario o un tablero de reportes, sin rehacer el sistema (Fielding, 2000). Spring Boot es un framework maduro y ampliamente usado en la industria para este tipo de servicios, ofrece de forma integrada validación, acceso a datos con JPA, documentación OpenAPI y monitoreo de salud, y por ello permite que un equipo pequeño entregue un servicio robusto en poco tiempo (VMware, 2024). PostgreSQL aporta transacciones ACID, indispensables para que una venta descuente todos sus insumos o ninguno. Docker, por su parte, garantiza que el sistema se ejecute igual en el computador de cualquier integrante, en el del docente y, eventualmente, en un servidor del negocio (Docker Inc., 2024).

La elección de una interfaz REST sobre otras alternativas de servicios web también tiene sustento en la literatura: los servicios REST son más simples de construir y consumir que los basados en SOAP cuando la integración es punto a punto y no se requieren transacciones distribuidas, que es exactamente el caso de este proyecto (Pautasso et al., 2008). Del mismo modo, el uso de Scrum se apoya en la evidencia acumulada sobre los métodos ágiles, que muestran mejores resultados en proyectos de requisitos cambiantes y equipos pequeños (Dingsøyr et al., 2012; Hoda et al., 2018). Finalmente, los atributos de calidad que se persiguen —adecuación funcional, fiabilidad, mantenibilidad y portabilidad— corresponden a las características del modelo de calidad de producto de la norma ISO/IEC 25010 (International Organization for Standardization [ISO], 2011), y el proceso seguido se alinea con las áreas de conocimiento del SWEBOK (IEEE Computer Society, 2014).

Desde el punto de vista académico, el proyecto permite aplicar de forma integrada los contenidos de la asignatura: el levantamiento de requisitos, el modelado con UML y con el modelo entidad-relación, el diseño arquitectónico, los principios SOLID, las pruebas automatizadas, el despliegue con contenedores y la gestión ágil con Scrum. Desde el punto de vista social, la solución responde a una necesidad común de las microempresas de la ciudad, que rara vez tienen acceso a software a la medida, y muestra que una herramienta sencilla y de bajo costo puede mejorar su operación.

## Objetivos

### Objetivo general

Diseñar, desarrollar y desplegar, entre el 1 y el 4 de diciembre de 2026, un servicio web API REST en Java 21 con Spring Boot 3 y PostgreSQL, gestionado con Scrum y desplegado en Docker, que permita a la Pizzería La Bahía controlar sus insumos, las recetas de sus productos y sus ventas, descontando automáticamente el inventario en cada venta y registrando el 100 % de los movimientos de stock en un kardex, verificado con pruebas automatizadas que cubran al menos el 80 % de las líneas de código.

### Objetivos específicos

1. Levantar y documentar, en el primer sprint, al menos 12 requisitos funcionales, 8 requisitos no funcionales y las reglas de negocio del sistema, mediante entrevista, observación y revisión de los registros de la pizzería.
2. Gestionar el proyecto con Scrum durante tres sprints, registrando el 100 % de las historias de usuario como issues con estimación en puntos, cada sprint como milestone y cada entrega mediante pull request revisado en GitHub.
3. Modelar el sistema antes de su implementación con los diagramas de casos de uso, entidad-relación, clases, secuencia, estados, arquitectura en capas, componentes y despliegue, elaborados en draw.io.
4. Implementar en el segundo sprint los módulos de insumos e inventario, productos y recetas, y ventas y reportes, exponiendo al menos 20 endpoints REST y aplicando los principios SOLID, código limpio y refactorización.
5. Verificar el sistema con pruebas unitarias y de integración en JUnit 5 que pasen sin fallos y cubran al menos el 80 % de las líneas, y con colecciones de Postman ejecutadas contra la aplicación desplegada.
6. Desplegar la aplicación y la base de datos con un solo comando de Docker Compose y publicar en GitHub, antes del 4 de diciembre de 2026, el código, los diagramas, el manual de usuario y la documentación técnica.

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

Dingsøyr, T., Nerur, S., Balijepally, V., & Moe, N. B. (2012). A decade of agile methodologies: Towards explaining agile software development. *Journal of Systems and Software, 85*(6), 1213–1221. https://doi.org/10.1016/j.jss.2012.02.033

Hoda, R., Salleh, N., & Grundy, J. (2018). The rise and evolution of agile software development. *IEEE Software, 35*(5), 58–63. https://doi.org/10.1109/MS.2018.290111318

IEEE Computer Society. (2014). *Guide to the software engineering body of knowledge (SWEBOK V3.0)*. IEEE.

International Organization for Standardization. (2011). *ISO/IEC 25010:2011 Systems and software engineering — Systems and software quality requirements and evaluation (SQuaRE) — System and software quality models*. ISO.

Pautasso, C., Zimmermann, O., & Leymann, F. (2008). RESTful web services vs. "big" web services: Making the right architectural decision. En *Proceedings of the 17th International Conference on World Wide Web* (pp. 805–814). ACM. https://doi.org/10.1145/1367497.1367606

Docker Inc. (2024). *Docker documentation*. https://docs.docker.com/

IEEE. (1998). *IEEE Std 830-1998: Recommended practice for software requirements specifications*. IEEE Computer Society.

Pressman, R. S., & Maxim, B. R. (2020). *Software engineering: A practitioner's approach* (9th ed.). McGraw-Hill.

Fielding, R. T. (2000). *Architectural styles and the design of network-based software architectures* [Tesis doctoral, University of California, Irvine]. https://ics.uci.edu/~fielding/pubs/dissertation/top.htm

Sommerville, I. (2016). *Software engineering* (10th ed.). Pearson.

VMware. (2024). *Spring Boot reference documentation*. https://docs.spring.io/spring-boot/
