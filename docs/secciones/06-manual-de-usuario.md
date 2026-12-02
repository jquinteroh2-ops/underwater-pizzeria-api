# 6. Manual de usuario

Este manual está dirigido al personal de caja, al administrador de la pizzería y a los desarrolladores que necesiten operar o evaluar el API REST. Explica cómo poner en marcha el sistema con Docker, cómo acceder a la documentación interactiva, cómo importar la colección de Postman y cómo ejecutar el recorrido completo de un día de operación: revisar inventario, reponer mercancía, crear un producto con receta, consultar la disponibilidad, vender, revisar alertas, anular una venta, consultar el kardex y obtener el resumen del día. Al final se presenta la tabla de códigos de error y las recomendaciones operativas.

## 6.1 Requisitos

| Componente | Requisito | Observación |
|---|---|---|
| Sistema operativo | Windows, macOS o Linux | Los comandos se muestran para una terminal estándar. |
| Docker | Docker Desktop 4.x o superior, con Docker Compose | Es la vía recomendada: no exige instalar Java ni PostgreSQL. |
| Memoria | 4 GB disponibles como mínimo | La imagen de Maven y la base de datos consumen memoria durante la construcción. |
| Puertos | 8080 y 5433 libres | El 8080 publica la API; el 5433 publica PostgreSQL para inspección local. |
| JDK | Java 21 (opcional) | Solo se necesita para ejecutar Maven fuera de Docker. El proyecto incluye `mvnw`. |
| Cliente HTTP | Postman o un navegador | Postman permite ejecutar la colección completa; el navegador sirve para Swagger UI. |

## 6.2 Puesta en marcha con Docker

El despliegue completo se realiza con un solo comando desde la raíz del repositorio:

```bash
docker compose up -d --build
```

La primera ejecución descarga las imágenes `maven:3.9-eclipse-temurin-21`, `eclipse-temurin:21-jre-alpine` y `postgres:17-alpine`, compila el proyecto dentro de la etapa de construcción y ejecuta las pruebas JUnit. Si alguna prueba falla, la imagen no se construye. Cuando el proceso termina, Docker Compose crea la red interna, el volumen `pgdata` y los contenedores `labahia-api` y `labahia-db`. La API espera a que PostgreSQL esté saludable antes de iniciar, gracias a la condición `service_healthy` del archivo `compose.yaml`.

Para comprobar el estado se ejecutan:

```bash
docker compose ps
curl http://localhost:8080/actuator/health
```

La primera orden debe mostrar ambos contenedores con estado `healthy`. La segunda debe devolver:

```json
{
  "status": "UP"
}
```

Si la API aún no responde, se revisan los registros con `docker compose logs -f api`. Los errores más frecuentes son un puerto ocupado, Docker Desktop detenido o una contraseña de base de datos incompatible con un volumen anterior. Para detener el sistema se usa `docker compose down`; el volumen se conserva y los datos siguen disponibles en el siguiente arranque. Para reiniciar desde cero se usa `docker compose down -v`, que elimina la base y vuelve a cargar los datos iniciales.

En el primer arranque, y siempre que la base esté vacía, el componente `DatosIniciales` carga un catálogo de ejemplo con diez insumos (harina, queso mozzarella, salsa napolitana, jamón, piña, pepperoni, pollo, champiñones, caja y gaseosa) y cuatro productos con sus recetas. Ese catálogo permite probar el sistema sin digitar todo el inventario. Se puede desactivar con la variable `DATOS_INICIALES=false` o con la propiedad `app.datos-iniciales=false`.

## 6.3 Swagger y Postman

Con la API en ejecución, la documentación interactiva está disponible en:

- `http://localhost:8080/swagger-ui.html`
- `http://localhost:8080/v3/api-docs` (documento OpenAPI en JSON)

Swagger UI permite explorar los endpoints, ver los esquemas de entrada y salida y ejecutar peticiones de prueba sin escribir código. Es útil para verificar un endpoint aislado, pero no reemplaza la colección de Postman, que conserva variables y aserciones entre peticiones.

Para importar la colección del módulo de ventas se abre Postman, se elige *Import*, se selecciona el archivo `postman/ventas.postman_collection.json` y se confirma. La colección define la variable `baseUrl` con el valor `http://localhost:8080`; si la API se ejecuta en otro host o puerto, se cambia en la pestaña *Variables* de la colección. Las variables `insumoId`, `productoId` y `ventaId` se llenan automáticamente con las respuestas de las peticiones anteriores, por lo que el orden de ejecución importa.

La colección tiene tres carpetas: *1. Preparación*, *2. Ventas* y *3. Regresión: anulación con receta modificada*. Se puede ejecutar completa con el *Collection Runner* o desde la terminal:

```bash
npx newman run postman/ventas.postman_collection.json
```

El resultado esperado es **13 peticiones, 38 aserciones y 0 fallos**. La colección unificada del equipo, `postman/Pizzeria-LaBahia-API.postman_collection.json`, recorre todos los módulos y produce **31 peticiones, 41 aserciones y 0 fallos**. Ambas se ejecutaron contra la API levantada con Docker y PostgreSQL real.

## 6.4 Recorrido operativo de un día

Los ejemplos siguientes usan los identificadores de una ejecución real sobre una base recién inicializada. Los identificadores pueden variar en cada base; lo importante es conservar el orden y usar los valores devueltos por la API.

### Paso 1. Revisar el inventario

Se consultan los insumos activos:

```http
GET http://localhost:8080/api/v1/insumos
```

La respuesta es un arreglo con cada insumo, su unidad, su cantidad actual, su stock mínimo y la bandera `enAlerta`:

```json
[
  {
    "id": 1,
    "nombre": "Harina de trigo",
    "categoria": "Secos",
    "unidad": "GRAMO",
    "cantidadActual": 25000,
    "stockMinimo": 5000,
    "enAlerta": false,
    "activo": true,
    "actualizadoEn": "2026-12-02T02:20:47.852839-05:00"
  },
  {
    "id": 2,
    "nombre": "Queso mozzarella",
    "categoria": "Lácteos",
    "unidad": "GRAMO",
    "cantidadActual": 8000,
    "stockMinimo": 2000,
    "enAlerta": false,
    "activo": true,
    "actualizadoEn": "2026-12-02T02:20:47.872331-05:00"
  }
]
```

### Paso 2. Registrar una entrada de mercancía

Cuando llega una compra se registra una entrada, no se edita la cantidad directamente. Así queda el movimiento en el kardex. Por ejemplo, para reponer 3000 g del insumo 11:

```http
POST http://localhost:8080/api/v1/insumos/11/entradas
Content-Type: application/json

{
  "cantidad": 3000,
  "motivo": "Compra a proveedor, factura 1520"
}
```

La respuesta es el insumo actualizado. La cantidad pasó de 1000 g a 4000 g y el movimiento `ENTRADA` quedó registrado:

```json
{
  "id": 11,
  "nombre": "Queso demo",
  "categoria": "Lácteos",
  "unidad": "GRAMO",
  "cantidadActual": 4000,
  "stockMinimo": 500,
  "enAlerta": false,
  "activo": true,
  "actualizadoEn": "2026-12-02T02:20:56.459668957-05:00"
}
```

### Paso 3. Crear un producto con su receta

Cada producto declara cuánto insumo consume por unidad vendida:

```http
POST http://localhost:8080/api/v1/productos
Content-Type: application/json

{
  "nombre": "Pizza demo",
  "categoria": "Pizzas",
  "precio": 20000,
  "receta": [
    {
      "insumoId": 11,
      "cantidadPorUnidad": 100
    }
  ]
}
```

La respuesta confirma la receta creada:

```json
{
  "id": 5,
  "nombre": "Pizza demo",
  "categoria": "Pizzas",
  "precio": 20000,
  "activo": true,
  "receta": [
    {
      "insumoId": 11,
      "insumo": "Queso demo",
      "unidad": "GRAMO",
      "cantidadPorUnidad": 100
    }
  ]
}
```

Un producto sin receta, inactivo o con un insumo repetido es rechazado con `422` o `400`, según la regla que se incumpla.

### Paso 4. Consultar la disponibilidad

Antes de ofrecer el producto conviene saber cuántas unidades se pueden preparar:

```http
GET http://localhost:8080/api/v1/productos/5/disponibilidad
```

```json
{
  "productoId": 5,
  "producto": "Pizza demo",
  "unidadesPosibles": 40,
  "insumoLimitante": "Queso demo"
}
```

El cálculo toma el mínimo entre todos los insumos de la receta e informa cuál es el limitante. Con 4000 g y 100 g por unidad se pueden preparar 40 pizzas.

### Paso 5. Registrar una venta

La venta se registra con el cajero y los ítems. El sistema agrupa el consumo, valida que todo alcance y descuenta el inventario en una sola transacción:

```http
POST http://localhost:8080/api/v1/ventas
Content-Type: application/json

{
  "cajero": "Caja 1 - Isaac",
  "items": [
    {
      "productoId": 5,
      "cantidad": 2
    }
  ]
}
```

```json
{
  "id": 1,
  "fecha": "2026-12-02T02:20:56.546659057-05:00",
  "cajero": "Caja 1 - Isaac",
  "estado": "CONFIRMADA",
  "total": 40000.00,
  "motivoAnulacion": null,
  "detalles": [
    {
      "productoId": 5,
      "producto": "Pizza demo",
      "cantidad": 2,
      "precioUnitario": 20000.00,
      "subtotal": 40000.00
    }
  ]
}
```

### Paso 6. Verificar el descuento y las alertas

```http
GET http://localhost:8080/api/v1/insumos/11
```

El queso pasó de 4000 g a 3800 g, porque se vendieron 2 pizzas × 100 g:

```json
{
  "id": 11,
  "nombre": "Queso demo",
  "cantidadActual": 3800,
  "stockMinimo": 500,
  "enAlerta": false,
  "unidad": "GRAMO",
  "activo": true
}
```

Las alertas se consultan con `GET /api/v1/insumos/alertas`. Si un insumo está en o por debajo del mínimo, aparece en la lista con `enAlerta: true`:

```json
[
  {
    "id": 12,
    "nombre": "Orégano demo",
    "categoria": "Especias",
    "unidad": "GRAMO",
    "cantidadActual": 100,
    "stockMinimo": 200,
    "enAlerta": true,
    "activo": true
  }
]
```

### Paso 7. Anular una venta

Si el cliente cancela antes de que se prepare el pedido, se anula la venta con un motivo obligatorio de entre 5 y 200 caracteres:

```http
POST http://localhost:8080/api/v1/ventas/1/anulacion
Content-Type: application/json

{
  "motivo": "El cliente canceló el pedido"
}
```

```json
{
  "id": 1,
  "fecha": "2026-12-02T02:20:56.546659-05:00",
  "cajero": "Caja 1 - Isaac",
  "estado": "ANULADA",
  "total": 40000.00,
  "motivoAnulacion": "El cliente canceló el pedido",
  "detalles": [
    {
      "productoId": 5,
      "producto": "Pizza demo",
      "cantidad": 2,
      "precioUnitario": 20000.00,
      "subtotal": 40000.00
    }
  ]
}
```

La anulación devuelve exactamente lo que la venta consumió, aunque la receta del producto haya cambiado después. Una venta solo se puede anular una vez; el segundo intento responde `422`.

### Paso 8. Verificar la devolución y el kardex

```http
GET http://localhost:8080/api/v1/insumos/11
GET http://localhost:8080/api/v1/insumos/11/movimientos
```

El stock vuelve a 4000 g. El kardex muestra la historia completa, del movimiento más reciente al más antiguo:

```json
[
  {
    "id": 15,
    "tipo": "ANULACION",
    "cantidad": 200,
    "saldo": 4000,
    "motivo": "Anulación de la venta #1: El cliente canceló el pedido",
    "ventaId": 1,
    "fecha": "2026-12-02T02:20:56.602083-05:00"
  },
  {
    "id": 14,
    "tipo": "VENTA",
    "cantidad": -200,
    "saldo": 3800,
    "motivo": "Venta #1",
    "ventaId": 1,
    "fecha": "2026-12-02T02:20:56.559572-05:00"
  },
  {
    "id": 13,
    "tipo": "ENTRADA",
    "cantidad": 3000,
    "saldo": 4000,
    "motivo": "Compra a proveedor, factura 1520",
    "ventaId": null,
    "fecha": "2026-12-02T02:20:56.459682-05:00"
  },
  {
    "id": 11,
    "tipo": "INICIAL",
    "cantidad": 1000,
    "saldo": 1000,
    "motivo": "Inventario inicial",
    "ventaId": null,
    "fecha": "2026-12-02T02:20:56.382841-05:00"
  }
]
```

La columna `saldo` permite explicar cualquier diferencia sin cálculos manuales. El kardex es un historial de solo lectura: no se edita ni se borra.

### Paso 9. Consultar el resumen del día

Si después se registra otra venta de una unidad, el resumen diario muestra las ventas confirmadas, las anuladas, el total vendido y el detalle por producto:

```http
GET http://localhost:8080/api/v1/ventas/resumen
```

```json
{
  "fecha": "2026-12-02",
  "ventasConfirmadas": 1,
  "ventasAnuladas": 1,
  "totalVendido": 20000.00,
  "productos": [
    {
      "producto": "Pizza demo",
      "unidades": 1,
      "total": 20000.00
    }
  ]
}
```

El resumen solo suma las ventas confirmadas; las anuladas se informan por separado. Para consultar otro día se usa `GET /api/v1/ventas/resumen?fecha=2026-12-01`. La lista de ventas del día se obtiene con `GET /api/v1/ventas` o con `GET /api/v1/ventas?fecha=2026-12-01`. Las fechas se interpretan en la zona `America/Bogota`, de modo que el corte del día coincide con la operación real de la pizzería.

## 6.5 Códigos de error

Los errores de validación y de negocio usan el mismo formato: `status`, `error`, `mensaje`, `ruta`, `fecha` y `detalles`. Una falla inesperada del servidor (500) puede devolver el formato por defecto de Spring Boot, por lo que debe revisarse en los registros.

| Código | Cuándo aparece | Ejemplo de mensaje | Qué debe hacer el usuario |
|---:|---|---|---|
| 400 | Un campo no cumple las validaciones (texto vacío, cantidad negativa, lista vacía, motivo corto). | `Datos de entrada inválidos.` | Corregir los campos indicados en `detalles` y reenviar. |
| 400 | El JSON está mal formado o un parámetro tiene un tipo incorrecto. | `El JSON o un parámetro no tiene el formato esperado.` | Revisar comas, comillas y tipos del cuerpo o de la URL. |
| 404 | El insumo, producto o venta solicitada no existe. | `Producto con id 99 no existe.` | Verificar el identificador; no reintentar con el mismo valor. |
| 409 | Ya existe un insumo o producto con ese nombre. | `Ya existe un insumo llamado Queso mozzarella.` | Usar un nombre distinto. |
| 409 | No hay inventario suficiente para toda la venta. | `No hay inventario suficiente: Queso demo (hay 950, se necesitan 10000).` | Reducir la cantidad, reponer el insumo o cambiar el producto. |
| 422 | Se incumple una regla de negocio: venta ya anulada, producto inactivo o sin receta. | `La venta 5 ya estaba anulada.` | Consultar el estado actual antes de repetir la operación. |
| 500 | Falla inesperada del servidor. | `Internal Server Error` (formato por defecto de Spring) | Revisar `docker compose logs -f api` y reportar el caso. |

Ejemplo real de error de validación:

```json
{
  "status": 400,
  "error": "BAD_REQUEST",
  "mensaje": "Datos de entrada inválidos.",
  "ruta": "/api/v1/ventas",
  "fecha": "2026-12-02T02:19:09.035358001-05:00",
  "detalles": [
    "items: la venta debe tener al menos un producto"
  ]
}
```

Ejemplo real de stock insuficiente:

```json
{
  "status": 409,
  "error": "CONFLICT",
  "mensaje": "No hay inventario suficiente: Queso demo (hay 950, se necesitan 10000).",
  "ruta": "/api/v1/ventas",
  "fecha": "2026-12-02T02:19:09.011163199-05:00",
  "detalles": []
}
```

## 6.6 Recomendaciones operativas

Primero, registrar las compras como entradas y los conteos físicos como ajustes, en lugar de modificar la cantidad directamente; así el kardex conserva la trazabilidad. Segundo, anular solo ventas que aún no se prepararon y registrar un motivo claro, porque la anulación devuelve inventario y no se puede repetir. Tercero, revisar a diario la lista de alertas y el resumen, y mantener el volumen `pgdata` con copias de seguridad periódicas. Cuarto, en producción cambiar la contraseña por un secreto, no publicar el puerto de PostgreSQL y ejecutar la API detrás de un proxy con HTTPS. Quinto, no editar manualmente las tablas de movimientos: el kardex es la fuente de verdad para explicar las diferencias de inventario.

La separación entre controladores, servicios, repositorios y dominio facilita el mantenimiento: un cambio en una regla de negocio se hace en el servicio o en la entidad, sin tocar la interfaz HTTP. Esa organización corresponde a una arquitectura en capas con dependencias invertidas, en la que los módulos dependen de contratos y no de implementaciones concretas (Martin, 2017). El manual y la colección de Postman permiten que cualquier integrante del equipo reproduzca el flujo completo y verifique el sistema antes de una entrega.

## 6.7 Referencias

Docker Inc. (2024). *Docker documentation*. https://docs.docker.com/

Martin, R. C. (2017). *Clean architecture: A craftsman's guide to software structure and design*. Prentice Hall.

Postman Inc. (2024). *Postman documentation*. https://learning.postman.com/docs/

Pressman, R. S., & Maxim, B. R. (2020). *Software engineering: A practitioner's approach* (9th ed.). McGraw-Hill.

VMware. (2024). *Spring Boot reference documentation* (3.3). https://docs.spring.io/spring-boot/
