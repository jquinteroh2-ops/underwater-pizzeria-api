# Modelo de datos y diseño arquitectónico

## Introducción

El módulo de productos y recetas ocupa un lugar central en la solución porque conecta dos mundos que en la pizzería se administraban por separado: el menú que se ofrece al cliente y los insumos que existen físicamente en la bodega. Cada producto declara una receta, y esa receta es la que permite que una venta descuente automáticamente la harina, el queso, la salsa y el empaque que consumió. Por eso, el modelo de datos no puede limitarse a guardar listas de nombres: debe representar con precisión las relaciones, las cantidades y el histórico de lo ocurrido. Este capítulo presenta el diagrama entidad-relación, el diccionario de datos y el análisis de normalización; después explica la arquitectura en capas, la aplicación de los principios SOLID y las decisiones de código limpio y refactorización que sostienen el módulo.

## 1. Modelo entidad-relación

La persistencia del sistema se organiza en seis tablas: `insumos`, `productos`, `lineas_receta`, `ventas`, `detalles_venta` y `movimientos_inventario`. La Figura 1 muestra sus atributos principales y las cardinalidades que los relacionan.

![Figura 1. Diagrama entidad-relación de la base de datos de Pizzería La Bahía](../diagramas/entidad_relacion.png)

*Figura 1. Diagrama entidad-relación del sistema. Elaboración propia con draw.io.*

La relación entre productos e insumos es de muchos a muchos y se resuelve mediante la tabla intermedia `lineas_receta`. Cada fila de esa tabla representa un insumo dentro de la receta de un producto y lleva el atributo `cantidad_por_unidad`, es decir, cuánto consume una sola unidad vendida. Por ejemplo, una pizza hawaiana puede consumir 250 gramos de harina, 150 gramos de queso, 80 mililitros de salsa y una caja. La restricción única sobre la pareja `(producto_id, insumo_id)` impide que una receta repita el mismo insumo, lo que evita ambigüedades al calcular el consumo y obliga a que cualquier corrección se haga sobre la línea existente. Esta decisión también simplifica la regla de disponibilidad: para cada insumo se divide el stock entre la cantidad por unidad y se toma el mínimo, sin tener que sumar líneas duplicadas.

La relación entre ventas y productos también es de muchos a muchos, y se materializa en `detalles_venta`. Cada detalle guarda el producto vendido, la cantidad, el nombre del producto y el precio unitario del momento. Copiar el nombre y el precio es una decisión deliberada: si mañana la pizzería sube el precio de la pizza hawaiana o cambia su nombre comercial, las facturas y los reportes de ventas anteriores deben seguir mostrando exactamente lo que se cobró ese día. El histórico es un hecho consumado y no una vista calculada con los datos actuales. La llave foránea hacia `productos` se conserva para poder rastrear el origen del detalle y para que los reportes puedan agrupar por producto, mientras que los campos copiados preservan la fidelidad del documento original. Esta es una redundancia controlada, explicada con más detalle en la sección de normalización.

La tercera relación relevante es la de `insumos` con `movimientos_inventario`. Cada entrada, venta, anulación o ajuste genera un movimiento inmutable que registra el tipo, la cantidad firmada (positiva si entra, negativa si sale), el saldo resultante, el motivo y la fecha. El campo `venta_id` es opcional y funciona como una referencia lógica a la venta que originó el movimiento; se guarda como un número y no como llave foránea para que el kardex conserve su valor probatorio incluso si en el futuro se separan los módulos o se archivan ventas antiguas. El índice compuesto sobre `insumo_id` y `fecha` acelera la consulta del historial por insumo, que es la operación más frecuente del kardex.

Otras dos decisiones atraviesan el modelo. Primero, las entidades principales usan borrado lógico mediante la columna `activo`: un insumo o un producto que sale del catálogo no se elimina físicamente, porque las ventas y los movimientos históricos lo referencian. Segundo, los estados y tipos se guardan como texto (`VARCHAR`) y no como números, gracias a la anotación `@Enumerated(EnumType.STRING)`, de modo que la base de datos sea legible y resista la incorporación de nuevos valores sin depender de una tabla auxiliar. Estas decisiones priorizan la trazabilidad y la integridad histórica por encima de la mínima ocupación de espacio, un intercambio razonable para el volumen de una pizzería de barrio (Elmasri y Navathe, 2016).

## 2. Diccionario de datos

Las tablas siguientes describen cada columna, su tipo en PostgreSQL, si admite nulos, su papel como clave y su propósito. Los tipos corresponden al mapeo que Hibernate genera a partir de las anotaciones JPA del proyecto; en un despliegue productivo con migraciones versionadas se conservarían exactamente estas definiciones.

### Tabla 1. `insumos`

| Columna | Tipo PostgreSQL | Nulo | Clave | Descripción |
|---|---|---|---|---|
| `id` | `BIGSERIAL` | No | PK | Identificador del insumo. |
| `nombre` | `VARCHAR(80)` | No | UK | Nombre único; se compara sin distinguir mayúsculas. |
| `categoria` | `VARCHAR(40)` | No | — | Agrupación operativa: Secos, Lácteos, Carnes, Empaques, etc. |
| `unidad` | `VARCHAR(12)` | No | — | Unidad base: `GRAMO`, `MILILITRO` o `UNIDAD`. |
| `cantidad_actual` | `NUMERIC(14,3)` | No | — | Existencias disponibles en la unidad base; nunca negativas. |
| `stock_minimo` | `NUMERIC(14,3)` | No | — | Umbral a partir del cual se genera la alerta de stock bajo (RN-04). |
| `activo` | `BOOLEAN` | No | — | Borrado lógico; los inactivos no se listan ni se usan en recetas nuevas. |
| `actualizado_en` | `TIMESTAMPTZ` | No | — | Fecha y hora de la última modificación del insumo. |

### Tabla 2. `productos`

| Columna | Tipo PostgreSQL | Nulo | Clave | Descripción |
|---|---|---|---|---|
| `id` | `BIGSERIAL` | No | PK | Identificador del producto. |
| `nombre` | `VARCHAR(80)` | No | UK | Nombre único del producto del menú. |
| `categoria` | `VARCHAR(40)` | No | — | Categoría comercial: Pizzas, Bebidas, Postres, etc. |
| `precio` | `NUMERIC(12,2)` | No | — | Precio de venta vigente; debe ser mayor que cero. |
| `activo` | `BOOLEAN` | No | — | Borrado lógico; un producto inactivo no se puede vender. |

### Tabla 3. `lineas_receta`

| Columna | Tipo PostgreSQL | Nulo | Clave | Descripción |
|---|---|---|---|---|
| `id` | `BIGSERIAL` | No | PK | Identificador de la línea de receta. |
| `producto_id` | `BIGINT` | No | FK → `productos.id` | Producto al que pertenece la línea. |
| `insumo_id` | `BIGINT` | No | FK → `insumos.id` | Insumo que consume el producto. |
| `cantidad_por_unidad` | `NUMERIC(14,3)` | No | — | Cantidad del insumo que consume una unidad vendida; mayor que cero. |

La pareja `(producto_id, insumo_id)` tiene una restricción única (`UK`) que impide repetir el mismo insumo dentro de una receta.

### Tabla 4. `ventas`

| Columna | Tipo PostgreSQL | Nulo | Clave | Descripción |
|---|---|---|---|---|
| `id` | `BIGSERIAL` | No | PK | Identificador de la venta. |
| `fecha` | `TIMESTAMPTZ` | No | — | Momento en que se registró la venta. |
| `cajero` | `VARCHAR(80)` | No | — | Nombre del cajero responsable. |
| `estado` | `VARCHAR(12)` | No | — | `CONFIRMADA` o `ANULADA`. |
| `total` | `NUMERIC(12,2)` | No | — | Suma de los subtotales de los detalles. |
| `motivo_anulacion` | `VARCHAR(200)` | Sí | — | Motivo obligatorio cuando la venta se anula; al menos cinco caracteres. |
| `anulada_en` | `TIMESTAMPTZ` | Sí | — | Fecha y hora de la anulación, si ocurrió. |

### Tabla 5. `detalles_venta`

| Columna | Tipo PostgreSQL | Nulo | Clave | Descripción |
|---|---|---|---|---|
| `id` | `BIGSERIAL` | No | PK | Identificador del detalle. |
| `venta_id` | `BIGINT` | No | FK → `ventas.id` | Venta a la que pertenece la línea. |
| `producto_id` | `BIGINT` | No | FK → `productos.id` | Producto vendido; permite agrupar reportes por producto. |
| `nombre_producto` | `VARCHAR(80)` | No | — | Copia del nombre del producto en el momento de la venta. |
| `cantidad` | `INTEGER` | No | — | Unidades vendidas; mayor que cero. |
| `precio_unitario` | `NUMERIC(12,2)` | No | — | Copia del precio cobrado en el momento de la venta. |

El subtotal no se almacena porque es un valor derivado de `cantidad × precio_unitario`; calcularlo en el dominio evita inconsistencias y cumple con la primera forma normal.

### Tabla 6. `movimientos_inventario`

| Columna | Tipo PostgreSQL | Nulo | Clave | Descripción |
|---|---|---|---|---|
| `id` | `BIGSERIAL` | No | PK | Identificador del movimiento. |
| `insumo_id` | `BIGINT` | No | FK → `insumos.id` | Insumo afectado. |
| `tipo` | `VARCHAR(12)` | No | — | `INICIAL`, `ENTRADA`, `VENTA`, `ANULACION` o `AJUSTE`. |
| `cantidad` | `NUMERIC(14,3)` | No | — | Cantidad firmada: positiva si entra, negativa si sale. |
| `saldo` | `NUMERIC(14,3)` | No | — | Existencias resultantes después del movimiento. |
| `motivo` | `VARCHAR(200)` | No | — | Explicación legible del cambio. |
| `venta_id` | `BIGINT` | Sí | — | Referencia lógica a la venta relacionada, si aplica. |
| `fecha` | `TIMESTAMPTZ` | No | — | Momento exacto del movimiento. |

La tabla tiene un índice sobre `(insumo_id, fecha)` para resolver con rapidez el kardex de un insumo.

Los tipos elegidos no son accidentales. `BIGSERIAL` permite que la base genere identificadores sin coordinación entre procesos; `NUMERIC(14,3)` admite gramos y mililitros con tres decimales sin los errores de redondeo de los tipos de punto flotante; `NUMERIC(12,2)` es el formato natural para pesos colombianos con centavos, aunque el negocio trabaje habitualmente con valores enteros; y `TIMESTAMPTZ` conserva el instante absoluto con zona horaria, lo que evita ambigüedades cuando el servidor se ejecuta en UTC y los usuarios están en `America/Bogota` (PostgreSQL Global Development Group, 2024).

## 3. Normalización

El modelo cumple la primera forma normal porque todos los atributos son atómicos y no existen grupos repetidos. Una tentación frecuente en sistemas de inventario es guardar la receta como una lista de texto dentro de `productos`, por ejemplo una columna con "harina:250; queso:150". Esa solución habría violado la 1FN y habría hecho imposibles las consultas de disponibilidad. En su lugar, cada insumo de la receta es una fila independiente en `lineas_receta`, y cada producto vendido es una fila en `detalles_venta`.

La segunda forma normal se satisface porque las tablas tienen llaves primarias simples y subrogadas, y los atributos descriptivos dependen de la llave completa. En `lineas_receta`, la cantidad por unidad depende de la pareja producto-insumo, no de uno solo de ellos; en `detalles_venta`, la cantidad y el precio dependen de la venta y del producto. No hay dependencias parciales porque no se usan llaves primarias compuestas: la restricción única de la pareja actúa como llave de negocio, mientras que el `id` subrogado simplifica las referencias y el mapeo JPA.

La tercera forma normal se cumple en las entidades operativas: el precio del producto vive únicamente en `productos`, el nombre del insumo únicamente en `insumos` y el total de la venta se deriva de sus detalles. No hay atributos que dependan de otro atributo no clave. La excepción deliberada es la copia de `nombre_producto` y `precio_unitario` en `detalles_venta`. Desde una lectura estricta sería redundancia, pero no es una violación de la 3FN: esos valores no pretenden describir al producto actual, sino documentar un hecho histórico. Si se consultaran siempre desde `productos`, una actualización de precio reescribiría el pasado y los reportes dejarían de cuadrar con el dinero realmente recaudado. La redundancia es, entonces, controlada y justificada por el requisito de auditabilidad, un patrón habitual en sistemas de facturación (Elmasri y Navathe, 2016).

## 4. Diseño arquitectónico

La aplicación sigue una arquitectura en capas con dependencias dirigidas hacia el dominio. La Figura 2 resume el flujo: el controlador recibe la petición HTTP, el servicio de aplicación ejecuta el caso de uso, las entidades protegen las invariantes, el repositorio accede a PostgreSQL y el mapeador convierte el resultado en un DTO de respuesta.

![Figura 2. Arquitectura en capas del microservicio](../diagramas/arquitectura_capas.png)

*Figura 2. Arquitectura en capas del microservicio. Elaboración propia con draw.io.*

La capa de controladores es deliberadamente delgada. `ProductoController` solo declara las rutas, valida el cuerpo con `@Valid`, delega en la interfaz `ProductoService` y decide el código HTTP: 201 con cabecera `Location` al crear, 200 al consultar o actualizar, y 204 al desactivar. No contiene reglas de negocio ni acceso a repositorios. Esa separación permite probar la capa web con `@WebMvcTest` y un servicio simulado, sin levantar la base de datos.

Los DTO son `record` inmutables y expresan el contrato público de la API, mientras que las entidades JPA modelan el estado persistente. El `ProductoMapper` traduce entre ambos y evita filtrar detalles de persistencia al JSON. Esta separación es importante porque el contrato de la API y el esquema de la base evolucionan por motivos distintos: un cambio en la forma de almacenar la receta no debería obligar a cambiar a los clientes que consumen `/api/v1/productos`.

La capa de servicio se divide en interfaces e implementaciones. La interfaz `ProductoService` define las operaciones del menú y las recetas; `ProductoServiceImpl` las ejecuta dentro de transacciones y coordina los repositorios. Las reglas que protegen el estado no viven en el servicio, sino en las entidades: `Producto.definirReceta` rechaza insumos repetidos, `Producto.verificarVendible` impide vender productos inactivos o sin receta, `LineaReceta` valida que la cantidad sea positiva y `Insumo.descontar` impide que el stock quede negativo. Esta distribución convierte a las entidades en un dominio rico y deja al servicio la responsabilidad de orquestar, no de revalidar todas las invariantes en cada método.

La capa de repositorios usa Spring Data JPA. Los métodos derivados cubren las consultas habituales y las anotaciones permiten operaciones específicas, como `findByIdParaActualizar` con bloqueo pesimista para las operaciones de stock y `findByActivoTrueOrderByNombre` para los listados del catálogo. PostgreSQL aporta las garantías ACID que necesita una venta: si un insumo no alcanza, la transacción completa se revierte y no queda una venta a medias ni un kardex inconsistente.

El manejo de errores es transversal. `GlobalExceptionHandler` traduce las excepciones de dominio a un JSON uniforme con `status`, `error`, `mensaje`, `ruta`, `fecha` y `detalles`, y asigna 404, 409, 422 o 400 según el tipo. Así, los controladores y servicios no repiten bloques `try/catch` ni construyen respuestas de error a mano. `OpenApiConfig` y las anotaciones de springdoc completan la documentación interactiva, y `DatosIniciales` carga un catálogo de ejemplo cuando la base está vacía para facilitar las demostraciones.

La elección de capas frente a otros estilos responde al contexto del proyecto. Una arquitectura hexagonal (Cockburn, 2005) también separaría el dominio de los adaptadores y sería valiosa si el mismo núcleo debiera exponerse por REST, mensajería y una interfaz de escritorio; aquí solo existe un adaptador HTTP y el equipo es pequeño, de modo que añadir puertos y adaptadores explícitos introduciría ceremonia sin beneficio proporcional. Una arquitectura de microservicios (Newman, 2021) permitiría escalar ventas e inventario por separado, pero exigiría transacciones distribuidas o patrones de compensación para mantener la regla de que una venta descuenta todos los insumos o no descuenta ninguno; para una pizzería de barrio y una entrega académica de pocos días, un monolito modular desplegable en un solo contenedor es la alternativa más simple y defendible. Las capas, en cambio, ofrecen separación de responsabilidades, pruebas aisladas y un costo de complejidad bajo, en línea con la idea de que la arquitectura debe postergar las decisiones costosas hasta que exista evidencia para tomarlas (Martin, 2017).

## 5. Principios SOLID

El módulo aplica los cinco principios con decisiones verificables en el código.

**Responsabilidad única (S).** El catálogo de insumos y los cambios de stock se separaron en dos interfaces: `InsumoService` gestiona altas, consultas, actualizaciones y desactivación; `InventarioService` gestiona entradas, ajustes, kardex y alertas. `ProductoService` se ocupa exclusivamente del menú y las recetas. Cada controlador depende de la interfaz que corresponde a su responsabilidad, y ninguna clase concentra lectura, escritura, cálculo de disponibilidad y reportes al mismo tiempo.

**Abierto/cerrado (O).** Los controladores dependen de contratos estables y no de detalles de implementación, por lo que incorporar una nueva regla de negocio o un nuevo cálculo no obliga a modificar la capa web. Por ejemplo, el cálculo de disponibilidad se añadió como un método del servicio y una ruta nueva sin alterar los métodos de creación o listado; los nuevos tipos de movimiento se incorporan al enumerado `TipoMovimiento` y al kardex sin reescribir las consultas existentes. La extensión ocurre en el dominio y en las implementaciones, no mediante condicionales dispersos en los controladores.

**Sustitución de Liskov (L).** Cualquier implementación de `ProductoService` que respete el contrato puede reemplazar a `ProductoServiceImpl` sin que `ProductoController` cambie. Las pruebas lo demuestran: el controlador se prueba con un doble de Mockito y el servicio con repositorios simulados, y en ambos casos el comportamiento observable coincide con el contrato. Lo mismo ocurre con `MovimientoStockService`, implementado por `InventarioServiceImpl` y sustituido por un mock en las pruebas de ventas.

**Segregación de interfaces (I).** `MovimientoStockService` declara una sola operación, `aplicarMovimiento`, que es todo lo que el módulo de ventas necesita del inventario. `VentaServiceImpl` no depende de `InventarioService` ni de `InsumoService`; así se evita que un cambio en el catálogo obligue a recompilar o reconfigurar el módulo de ventas. La segregación también se refleja en la separación entre `InsumoService` e `InventarioService`.

**Inversión de dependencias (D).** Las clases de alto nivel dependen de abstracciones inyectadas por constructor. `ProductoController` recibe un `ProductoService`, `ProductoServiceImpl` recibe `ProductoRepository` e `InsumoRepository`, y `VentaServiceImpl` recibe `MovimientoStockService`. No hay `new` de colaboradores ni `@Autowired` sobre atributos. Esto facilita las pruebas unitarias y permite cambiar la implementación de persistencia o el mecanismo de movimientos sin tocar las capas superiores (Martin, 2017).

## 6. Código limpio y refactorización

Los nombres expresan intención y el tamaño de los métodos se mantiene controlado. Métodos como `construirReceta`, `verificarVendible`, `alcanzaPara`, `enAlerta` o `registrarEntrada` describen qué hacen sin necesidad de comentarios adicionales. Las clases de utilidad, como `ProductoMapper`, son `final`, tienen constructor privado y no mantienen estado. Los DTO son inmutables, y las excepciones de dominio tienen nombres que explican la regla incumplida.

La primera refactorización concreta fue la extracción del método `construirReceta` en `ProductoServiceImpl`. Antes, la lógica que busca cada insumo, valida que exista y que esté activo, y crea la `LineaReceta` aparecía duplicada en `crear` y en `actualizar`. Al extraerla, ambos casos de uso comparten una sola implementación y una sola política de error; si mañana se agrega una validación, se cambia en un único lugar. Esta es la refactorización *Extract Method* descrita por Fowler (2018).

La segunda refactorización consistió en mover validaciones desde los servicios hacia las entidades. `Producto` valida el precio en su constructor y en `actualizarDatos`; `LineaReceta` exige una cantidad positiva; `Producto.definirReceta` rechaza insumos repetidos; e `Insumo.descontar` verifica la disponibilidad antes de restar. El servicio deja de ser un guardián de datos y pasa a coordinar casos de uso, mientras las entidades garantizan que ningún camino de código pueda construir un estado inválido. Este enfoque se conoce como *Tell, don't ask* y reduce la duplicación de comprobaciones.

Una tercera mejora técnica fue reescribir `definirReceta` para actualizar en su lugar las líneas que permanecen en la receta, en vez de borrar todas y volver a insertarlas. El motivo es práctico: la restricción única `(producto_id, insumo_id)` puede violarse si JPA ejecuta las inserciones antes de los borrados dentro de la misma transacción. La versión actual conserva las líneas existentes, actualiza su cantidad y solo elimina las que ya no pertenecen a la receta, lo que hace la operación predecible y evita errores intermitentes.

El manejo de errores también se centralizó. Los servicios lanzan excepciones de dominio y `GlobalExceptionHandler` decide el código HTTP y el formato del JSON; ningún controlador repite esa traducción. Las pruebas unitarias con Mockito y las pruebas de controlador con MockMvc actúan como red de seguridad: verifican la creación con receta, el rechazo de nombres duplicados, el insumo inexistente, la receta repetida, la disponibilidad con insumo limitante, el caso de stock cero, la desactivación, el 201 de creación, el 400 de receta vacía y el 200 de disponibilidad. Esa combinación de código pequeño, nombres claros y pruebas legibles es la aplicación práctica de los principios de código limpio (Martin, 2008).

## Referencias usadas

Cockburn, A. (2005). *Hexagonal architecture*. Alistair Cockburn. https://alistair.cockburn.us/hexagonal-architecture/

Elmasri, R., & Navathe, S. B. (2016). *Fundamentals of database systems* (7th ed.). Pearson.

Fowler, M. (2018). *Refactoring: Improving the design of existing code* (2nd ed.). Addison-Wesley.

Martin, R. C. (2008). *Clean code: A handbook of agile software craftsmanship*. Prentice Hall.

Martin, R. C. (2017). *Clean architecture: A craftsman's guide to software structure and design*. Prentice Hall.

Newman, S. (2021). *Building microservices: Designing fine-grained systems* (2nd ed.). O'Reilly Media.

PostgreSQL Global Development Group. (2024). *PostgreSQL 17 documentation*. https://www.postgresql.org/docs/17/

Spring. (2024). *Spring Boot reference documentation* (Version 3.3.5). https://docs.spring.io/spring-boot/docs/3.3.5/reference/html/
