# Gestión del proyecto con Scrum

*Autor de la sección: Jose Antonio Quintero Herrera (Scrum Master e integrador).*

## Por qué Scrum

Scrum es un marco de trabajo ligero para resolver problemas complejos mediante entregas incrementales, en ciclos cortos de duración fija llamados sprints, apoyado en tres pilares: transparencia, inspección y adaptación (Schwaber y Sutherland, 2020). Se eligió porque el proyecto tenía un plazo corto, un equipo pequeño que trabaja a distancia y requisitos que se iban precisando a medida que se construía. Un enfoque en cascada habría exigido cerrar todo el análisis antes de programar; con Scrum, en cambio, el equipo pudo entregar primero una base que compilara y se ejecutara en Docker y luego agregar cada módulo como un incremento verificable. Además, el Manifiesto Ágil privilegia el software funcionando y la colaboración por encima de la documentación exhaustiva (Beck et al., 2001), lo que coincide con lo que evalúa la rúbrica: código, pruebas y evidencia del trabajo colaborativo.

## Roles

**Product Owner.** La propietaria de la Pizzería La Bahía, simulada por el equipo a partir de la entrevista de elicitación. Es quien define qué necesita el negocio y en qué orden: primero saber cuánto queda de cada insumo, luego que las ventas descuenten solas el inventario y por último los reportes. Su visión quedó expresada en las historias de usuario y en sus criterios de aceptación.

**Scrum Master.** Jose Antonio Quintero Herrera. Además de facilitar los eventos y retirar los impedimentos del equipo, asumió el papel de integrador técnico: creó el repositorio y la base del proyecto (modelo de dominio, repositorios, manejo de errores, Docker), definió las convenciones comunes, revisó e integró los pull requests y ensambló este documento.

**Equipo de desarrollo.** Los cuatro integrantes. Cada desarrollador fue responsable de un módulo vertical completo, desde los DTO y el servicio hasta el controlador y sus pruebas, y de una sección del documento: Juan Sebastián Díaz González (insumos e inventario), Juan José Puello Valdez (productos y recetas) e Isaac David Vásquez Ramos (ventas y reportes).

## Artefactos

**Product Backlog.** Se registró como *issues* de GitHub. Cada historia de usuario tiene un identificador (HU-01 a HU-10), la etiqueta de su módulo, una estimación en puntos de historia y el sprint al que pertenece; las tareas de documentación se registraron como DOC-01 a DOC-03. La estimación usó la escala de Fibonacci (1, 2, 3, 5, 8), que expresa el esfuerzo relativo y la incertidumbre de cada historia más que horas exactas (Cohn, 2005).

**Sprint Backlog.** Cada sprint se representó como un *milestone* de GitHub con fecha de cierre, y los issues asignados a ese milestone constituyen su Sprint Backlog. El porcentaje de avance que GitHub calcula para cada milestone hizo visible el progreso del sprint para todo el equipo.

**Incremento.** Al final de cada sprint el incremento debía cumplir la *definición de terminado* acordada por el equipo: el código compila, `mvn test` pasa sin fallos, la aplicación arranca con `docker compose up --build`, el cambio llegó a `main` por medio de un pull request revisado y el issue correspondiente quedó cerrado.

{{TAB:backlog|Product Backlog del proyecto (issues de GitHub)}}

| Id | Historia de usuario | Responsable | Puntos | Sprint |
|---|---|---|---:|---:|
| HU-01 | Proyecto base con modelo de datos y Docker | Jose | 5 | 1 |
| HU-02 | Registrar y administrar insumos | Juan Sebastián | 3 | 2 |
| HU-03 | Entradas, ajustes y kardex de inventario | Juan Sebastián | 5 | 2 |
| HU-04 | Alertas de stock bajo | Juan Sebastián | 2 | 2 |
| HU-05 | Productos del menú con receta | Juan José | 5 | 2 |
| HU-06 | Disponibilidad de un producto | Juan José | 3 | 2 |
| HU-07 | Registrar venta con descuento de inventario | Isaac | 8 | 2 |
| HU-08 | Anular venta y devolver inventario | Isaac | 3 | 2 |
| HU-09 | Resumen de ventas del día | Isaac | 3 | 2 |
| HU-10 | Integración, datos iniciales y colección Postman | Jose | 3 | 3 |
| DOC-01 | Secciones del documento por integrante | Todos | — | 3 |
| DOC-02 | Documento final y sustentación | Jose | — | 3 |
| DOC-03 | Video del grupo | Todos | — | 3 |

{{FIG:issues|Historias de usuario del Product Backlog registradas como issues en GitHub|../caps/web_issues.png}}

## Sprints

Por el tiempo disponible se trabajaron tres sprints cortos, cada uno con un objetivo claro y una fecha de cierre registrada en su milestone.

{{TAB:sprints|Sprints del proyecto}}

| Sprint | Cierre | Objetivo del sprint | Historias | Puntos |
|---|---|---|---|---:|
| Sprint 1 – Base y análisis | 2 dic. 2026 | Proyecto base que compila y arranca en Docker; modelo de dominio, requisitos y diseño | HU-01 | 5 |
| Sprint 2 – Módulos y pruebas | 3 dic. 2026 | Módulos de insumos, productos y ventas con sus pruebas JUnit y peticiones Postman | HU-02 a HU-09 | 32 |
| Sprint 3 – Integración y entrega | 4 dic. 2026 | Integración, datos iniciales, colección unificada, documento, video y sustentación | HU-10, DOC-01 a DOC-03 | 3 |

En el **Sprint 1** el Scrum Master entregó la base sobre la que todos trabajarían: las seis entidades del dominio con sus reglas (por ejemplo, que el stock nunca sea negativo), los repositorios de Spring Data JPA, las excepciones de negocio, el manejador global de errores, la configuración de OpenAPI, las pruebas del modelo de dominio y el despliegue con Docker y PostgreSQL. También se definió el contrato `MovimientoStockService`, la única interfaz que el módulo de ventas necesita del inventario, para que ventas e inventario pudieran desarrollarse en paralelo sin bloquearse. En paralelo se hizo la elicitación de requisitos y el diseño.

En el **Sprint 2**, que concentró la mayor parte del esfuerzo (32 de los 43 puntos de historias), cada desarrollador construyó su módulo en su propia rama (`feature/insumos`, `feature/productos` y `feature/ventas`) siguiendo un plan de commits pequeños con prefijos convencionales (`feat:`, `test:`, `docs:`, `fix:`, `refactor:`). Los tres módulos se integraron en el orden insumos, productos y ventas, que respeta sus dependencias, y después de cada integración se ejecutó la suite completa de pruebas.

En el **Sprint 3** se integró el trabajo, se cargó un catálogo de datos iniciales para las demostraciones, se unificaron las colecciones de Postman y se ejecutaron contra la aplicación desplegada en Docker. Durante la revisión de este sprint apareció un defecto real: la anulación de una venta recalculaba lo que debía devolver con la receta *actual* del producto, de modo que si la receta había cambiado después de la venta el inventario no volvía a su valor correcto. El equipo lo trató como un nuevo elemento del backlog, Isaac lo corrigió en la rama `fix/ventas-anulacion-kardex` haciendo que la anulación revierta exactamente los movimientos registrados en el kardex, y agregó una prueba de regresión que falla con el código anterior y pasa con el nuevo. Este episodio es un ejemplo concreto de inspección y adaptación: la revisión del incremento produjo una mejora del producto antes de la entrega. En este mismo sprint cada integrante subió su sección del documento, sus capturas y sus colecciones de pruebas.

La evolución del trabajo pendiente se muestra en el gráfico burndown, construido con las fechas reales de cierre de los issues en GitHub. Las diez historias de usuario se cerraron la noche del 1 de diciembre, al integrarse los pull requests de los tres módulos, antes de la fecha planeada para los sprints 2 y 3; por eso la línea real cae a cero antes que la línea ideal. El trabajo restante de los sprints 2 y 3 (correcciones, colecciones de Postman, capturas, documento y video) se registró como tareas de documentación DOC-01 a DOC-03, sin puntos de historia, y como pull requests adicionales (#18 a #21).

{{FIG:burndown|Gráfico burndown del proyecto con datos reales de GitHub (43 puntos de historia)|../caps/burndown.png}}

## Eventos

**Sprint Planning.** Al inicio de cada sprint el equipo acordó por el chat del grupo el objetivo del sprint y qué historias del backlog entraban en él, con base en la guía de trabajo de cada integrante, que detalla los archivos, las verificaciones y los mensajes de commit de su módulo.

**Daily Scrum.** Una reunión diaria breve y asíncrona por el chat del grupo, en la que cada integrante respondía tres preguntas: qué hice, qué voy a hacer y qué me bloquea. Los bloqueos más comunes fueron de entorno (versiones de JDK, Docker Desktop detenido, permisos del repositorio) y el Scrum Master los resolvió el mismo día.

**Sprint Review.** Al cierre de cada sprint se revisó el incremento funcionando: la base arrancando en Docker con `/actuator/health` en estado `UP`, luego cada módulo respondiendo en Swagger y en Postman y, finalmente, el recorrido completo de vender, verificar el descuento, anular y verificar la devolución.

**Sprint Retrospective.** Se registraron dos aprendizajes principales. El primero, que definir antes de programar las firmas de las entidades, los repositorios y el contrato entre módulos permitió que los tres módulos se programaran en paralelo y se integraran el mismo día, en el orden insumos, productos y ventas, sin reescribir la base. El segundo, que las pruebas de integración sobre el flujo completo encuentran defectos que las pruebas unitarias aisladas no ven, como ocurrió con la anulación; por eso se decidió agregar una prueba de regresión por cada defecto corregido.

## Trabajo colaborativo en GitHub

El repositorio público `https://github.com/jquinteroh2-ops/underwater-pizzeria-api` fue la herramienta central de colaboración. Se trabajó con un flujo de ramas por funcionalidad (*feature branch workflow*): la rama `main` contiene siempre una versión que compila y pasa las pruebas, cada integrante trabaja en su propia rama con su propia cuenta de GitHub y entrega su trabajo mediante un pull request que el Scrum Master revisa antes de integrarlo (Chacon y Straub, 2014). Los pull requests referencian el issue que cierran, de modo que el backlog, el código y la revisión quedan enlazados.

{{TAB:prs|Pull requests del proyecto}}

| PR | Rama | Contenido | Autor |
|---:|---|---|---|
| #14 | `feature/insumos` | Módulo de insumos e inventario | Juan Sebastián |
| #15 | `feature/productos` | Módulo de productos y recetas | Juan José |
| #16 | `feature/ventas` | Módulo de ventas y reportes | Isaac |
| #17 | `feature/integracion` | Datos iniciales, colección Postman unificada y README | Jose |
| #18 | `fix/ventas-anulacion-kardex` | Anulación sobre el kardex, pruebas de regresión, Postman y documentación de ventas | Isaac |
| #19 | `feature/insumos` | Requisitos, casos de uso, colección Postman de insumos y documentación | Juan Sebastián |
| #20 | `feature/productos` | Modelo de datos y arquitectura, colección Postman de productos, Javadoc y capturas | Juan José |
| #21 | `feature/capturas-insumos` | Capturas de las pruebas funcionales de insumos | Juan Sebastián |

{{FIG:milestones|Sprints del proyecto representados como milestones en GitHub|../caps/web_milestones.png}}

{{FIG:prs|Pull requests del proyecto en GitHub (8 integrados en la rama main)|../caps/web_prs.png}}

{{FIG:pr20|Revisión y aprobación del pull request #20 de Juan José Puello Valdez antes de integrarlo|../caps/web_pr20.png}}

{{FIG:commits|Historial de commits de la rama main con los aportes de cada integrante|../caps/web_commits.png}}

## Referencias usadas

Beck, K., Beedle, M., van Bennekum, A., Cockburn, A., Cunningham, W., Fowler, M., … Thomas, D. (2001). *Manifiesto por el desarrollo ágil de software*. https://agilemanifesto.org/iso/es/manifesto.html

Chacon, S., & Straub, B. (2014). *Pro Git* (2nd ed.). Apress. https://git-scm.com/book/es/v2

Cohn, M. (2005). *Agile estimating and planning*. Prentice Hall.

Schwaber, K., & Sutherland, J. (2020). *La guía de Scrum*. https://scrumguides.org/
