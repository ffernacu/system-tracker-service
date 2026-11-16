# Colección de Postman — system-tracker-service

Pruebas locales del microservicio. Incluye casos felices, validaciones y el caso de
servicio externo caído (`502`).

## Archivos

| Archivo | Contenido |
|---|---|
| `system-tracker-service.postman_collection.json` | La colección |
| `system-tracker-service-mitocode-env.postman_environment.json` | Entorno `system-tracker-service-mitocode-env` (`baseUrl` y datos de ejemplo) |

## Cómo usarla

1. Levantar el servicio:

   ```bash
   cd system-tracker-service
   ./mvnw quarkus:dev
   ```

   En dev, Dev Services levanta PostgreSQL en Docker automáticamente y Flyway aplica la
   migración `V1`.

2. En Postman: **Import** → arrastrar los dos archivos JSON.
3. Seleccionar el entorno **system-tracker-service-mitocode-env** (arriba a la derecha).
4. Ejecutar primero **Tracker Events → Crear evento (201)**. Ese request guarda el id
   creado en la variable de colección `eventId`, que usan los `GET` siguientes.
5. Para correr todo de una vez: **Run collection**. La carpeta *Servicio externo caído*
   se explica más abajo.

La variable `baseUrl` ya incluye el root-path del servicio
(`/mitocode/api/v1/system/tracker-service`), así que las rutas de la colección son
relativas a él. Si cambias el `quarkus.http.root-path`, actualiza esa variable.

## Atributos de log

El filtro de entrada registra cada petición con su root-path y su endpoint completo:

```
REQUEST method=POST rootPath=/mitocode/api/v1/system/tracker-service path=/tracker-events endpoint=/mitocode/api/v1/system/tracker-service/tracker-events
RESPONSE statusCode=201 duration=911ms
```

`path` es la ruta del recurso sin el root-path (lo que devuelve `UriInfo.getPath()`), y
`endpoint` es root-path + path, es decir la ruta tal como la ve el cliente.

## Formato de las respuestas

Todas las respuestas exitosas van envueltas en un response genérico:

```json
// Consulta paginada (GET /tracker-events)
{
  "data": [ { "id": "...", "shipmentCode": "...", "formattedAddress": "..." } ],
  "statusCode": 200,
  "currentPage": 1,
  "totalPages": 2,
  "totalElements": 12
}
```

```json
// Crear, consultar por id y geocodificación: sin campos de paginación
{
  "data": { "id": "...", "shipmentCode": "...", "formattedAddress": "..." },
  "statusCode": 201
}
```

Los campos de paginación solo aparecen en la consulta paginada. Los errores (`400`, `404`,
`502`, `504`) mantienen su propio formato `ErrorResponseDto`, con `status`, `message` y
`errors`.

### Paginación

`GET /tracker-events` acepta:

| Parámetro | Por defecto | Límites |
|---|---|---|
| `shipmentCode` | (sin filtro) | UUID válido si viene |
| `page` | `1` | 1-based; `0` da `400` |
| `size` | `10` | entre 1 y 100; fuera de rango da `400` |

Sin `shipmentCode` devuelve todos los registros de `tracker_events`. Una página más allá
del final devuelve `200` con `data: []`.

## El header `traceparent` es obligatorio

Todas las rutas exigen el header W3C `traceparent`. Si falta o es inválido, el servicio
responde `400` con el `ErrorResponseDto` habitual.

Cada request lo declara en su pestaña **Headers** como `{{traceparent}}`, así que se ve en
todos. Un script de *pre-request* a nivel de colección le asigna un valor nuevo por
petición y lo imprime en la consola de Postman:

```
traceparent generado -> trace_id=4bf92f3577b34da6a3ce929d0e0e4736 parent_id=00f067aa0ba902b7
```

- La variable `traceparent` tiene un valor válido por defecto en la colección. Es solo una
  red de seguridad: si el script no llegara a ejecutarse, los requests enviarían un header
  válido (el mismo para todos) en lugar del texto literal `{{traceparent}}`, que daría `400`
  en las 16 peticiones.
- Los requests de la carpeta **Trazabilidad (traceparent)** que prueban un header inválido
  envían su propio valor literal, así que la variable no se usa en ellos.
- El request "Sin header traceparent (400)" también declara el header, pero un script
  propio lo elimina antes de enviar. Es la forma de probar el `400` sin que el header deje
  de verse en la colección.
- La carpeta **Trazabilidad** cubre los cuatro casos que rechaza el estándar: header
  ausente, hexadecimal en mayúsculas, `trace-id` en ceros y versión `ff`.

## Correlacionar con los logs

Cada petición genera un `trace_id` nuevo. Para seguir una petición completa:

1. Abrir la consola de Postman (**View → Show Postman Console**) y copiar el `trace_id`.
2. Buscarlo en la consola del servicio. Deben aparecer cuatro líneas con el mismo id:

   ```
   REQUEST              method=POST path=/tracker-events
   REST CLIENT REQUEST  method=GET uri=https://nominatim.openstreetmap.org/reverse?...
   REST CLIENT RESPONSE statusCode=200 duration=338ms
   RESPONSE             statusCode=201 duration=684ms
   ```

   Los 2xx/3xx salen en `INFO`; los 4xx/5xx en `ERROR`.

## Reproducir el `502`

La URL de Nominatim se fija al arrancar el servicio, así que hay que reiniciarlo apuntando
a un destino que falle:

```bash
NOMINATIM_URL=http://localhost:9999 ./mvnw quarkus:dev
```

No hay nada escuchando en ese puerto: el cliente REST lanza un error de conexión y el
servicio responde `502 Bad Gateway` (no reenvía el fallo del proveedor). Ejecutar entonces
**Servicio externo caído → Crear evento con Nominatim caído (502)**.

Con el servicio apuntando al Nominatim real, ese mismo request devuelve `201`, así que el
test de `502` fallará: es lo esperado. Conviene correr esa carpeta por separado.

## Variables

| Variable | Valor por defecto | Uso |
|---|---|---|
| `baseUrl` | `http://localhost:8080/mitocode/api/v1/system/tracker-service` | Host **más el root-path** del servicio |
| `traceparent` | `00-4bf92f35…-01` | Valor del header; el script lo regenera por petición |
| `shipmentCode` | `11111111-…-555555555555` | Código de envío de ejemplo |
| `eventId` | (vacío) | Lo llena *Crear evento (201)* |
| `eventIdInexistente` | `00000000-…-000000000000` | Caso `404` |
| `latitude` / `longitude` | `-12.0464` / `-77.0428` | Lima |
| `address` | `Lima, Peru` | Geocodificación directa |
| `oceanLatitude` / `oceanLongitude` | `-30.0` / `-100.0` | Caso sin dirección |

Están en el entorno `system-tracker-service-mitocode-env` y con los mismos valores por defecto en la colección, así que
funciona aunque no se seleccione ningún entorno. `eventId` y `traceparent` solo existen como
variables de colección: el primero para que el encadenado no dependa del entorno elegido, y
el segundo porque lo regenera el script en cada petición.
