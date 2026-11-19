# Despliegue con Docker Compose

Levanta PostgreSQL y el microservicio `system-tracker-service` construyendo la imagen desde
los Dockerfiles de `docker/`.

## Prerrequisitos

- Docker con el plugin `compose` (`docker compose version`).
- No hace falta tener Maven ni Java instalados: la compilación ocurre dentro de la imagen.

## Comandos

Desde esta carpeta:

```bash
# Modo JVM -> http://localhost:8080
docker compose --profile jvm up -d --build

# Modo nativo (GraalVM) -> http://localhost:8081
docker compose --profile native up -d --build

# Ver los logs de la aplicación
docker compose logs -f app-jvm

# Bajar los contenedores. Hay que indicar el mismo perfil: sin él, compose ignora
# los servicios con profiles y la aplicación sigue arriba.
docker compose --profile jvm down

# Bajar y además borrar la data de PostgreSQL
docker compose --profile jvm down -v
```

El primer `--build` tarda: la imagen compila el proyecto con Maven (el modo nativo, bastante
más). Los builds siguientes son más rápidos porque las capas quedan en caché.

## URLs

El root-path del servicio es `/mitocode/api/v1/system/tracker-service`:

| Modo | Endpoint |
|---|---|
| JVM | `http://localhost:8080/mitocode/api/v1/system/tracker-service/tracker-events` |
| Nativo | `http://localhost:8081/mitocode/api/v1/system/tracker-service/tracker-events` |

Recordatorio: **toda** petición necesita el header `traceparent` (W3C). Sin él, la respuesta
es `400`.

```bash
curl -H "traceparent: 00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01" \
  http://localhost:8080/mitocode/api/v1/system/tracker-service/tracker-events
```

Para crear un evento (necesita salida a internet, porque geocodifica con Nominatim):

```bash
curl -X POST \
  -H "Content-Type: application/json" \
  -H "traceparent: 00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01" \
  -d '{"shipment_code":"11111111-2222-3333-4444-555555555555","latitude":-12.0464,"longitude":-77.0428}' \
  http://localhost:8080/mitocode/api/v1/system/tracker-service/tracker-events
```

La colección de Postman de `../postman/` funciona igual, cambiando el `baseUrl` del entorno al
puerto que corresponda.

## Base de datos

El puerto no se publica: solo lo necesita la aplicación, que la alcanza por la red interna de
compose. Para entrar con un cliente:

```bash
# Con psql dentro del contenedor
docker compose exec postgres psql -U postgres -d tracker-service-db

# O publicar el puerto: descomentar la sección ports del servicio postgres
# (usar un puerto libre, por ejemplo 5434)
```

El esquema lo crea Flyway al arrancar la aplicación (`V1__create_tracker_tables.sql`), así que
la base no necesita scripts de inicialización.

## Configuración

Los valores se pueden sobreescribir con un archivo `.env` en esta carpeta o con variables de
entorno:

| Variable | Valor por defecto | Uso |
|---|---|---|
| `DB_NAME` | `tracker-service-db` | Nombre de la base |
| `DB_USER` | `postgres` | Usuario |
| `DB_PASSWORD` | `postgres` | Password |
| `NOMINATIM_URL` | `https://nominatim.openstreetmap.org` | Proveedor de geocodificación |
| `JVM_HOST_PORT` | `8080` | Puerto del host para el modo JVM |
| `NATIVE_HOST_PORT` | `8081` | Puerto del host para el modo nativo |

Son las mismas claves que `application.properties` espera en el perfil `prod`
(`DB_URL`, `DB_REACTIVE_URL`, `DB_USER`, `DB_PASSWORD`, `NOMINATIM_URL`): el compose no
inventa configuración, solo se la pasa. La base se expone con dos URLs del mismo datasource:
`DB_URL` (JDBC, la que usa Flyway) y `DB_REACTIVE_URL` (la que usa la aplicación, ya que lee y
escribe de forma reactiva con Hibernate Reactive). Ambas usan el nombre del servicio `postgres`
como hostname.

OpenTelemetry va con `QUARKUS_OTEL_TRACES_EXPORTER=none` porque en `prod` el exporter está
activo y no hay collector: sin esto, el log se llena de errores de exportación. Si quieres ver
trazas, agrega un collector al compose y quita esa variable.

## Notas

- **`docker compose down` sin el perfil no baja la aplicación.** Compose ignora los servicios
  que están en un `profile` que no se activó, así que solo elimina `postgres` y la app queda
  corriendo. Hay que usar `docker compose --profile jvm down` (o `--profile native down`).
- Si prefieres construir la imagen aparte, los scripts `../script/build-jvm-image.sh` y
  `../script/build-native-image.sh` solo construyen: después alcanza con
  `docker compose --profile jvm up -d` (sin `--build`).
- **No usar a la vez** el compose y `quarkus:dev`: publican los mismos puertos.
- `docker compose --profile jvm down -v` borra el volumen `postgres-data`, es decir, los
  eventos registrados.
