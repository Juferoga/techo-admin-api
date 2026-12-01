# techo-admin-api

API de la consola de administración de Techo, una plataforma de arriendos para estudiantes. Es un Backend for Frontend en Quarkus (Java 21) que habla con `contracts`, `payments`, `maintenance` y `lldap`. No tiene base de datos. Escucha en el puerto 8102.

> Proyecto académico, no es un canal oficial de la Universidad Distrital. Todos los datos son falsos.

## Qué ofrece

El contrato completo está en [openapi/openapi.yaml](openapi/openapi.yaml).

| Ruta | Qué hace |
| --- | --- |
| `GET /session` | quién usa la consola |
| `GET /dashboard` | unidades por estado, cuentas en mora y mantenimiento abierto, asignado y en curso |
| `GET /users` | usuarios de lldap, ordenados por `userId`, con filtro `group` y paginación |
| `/buildings`, `/units`, `/leases`, `/ipc-rates` | las rutas de `contracts` |
| `/late-fee-rates`, `/invoices` | consulta, generación, evaluación de mora y tasas de `payments` |
| `/maintenance-requests` | consulta y asignación en `maintenance`, donde la ruta es `/requests` |
| `GET /health`, `GET /metrics` | salud y métricas Prometheus, sin identidad |

- Solo entra el grupo `admins`. Sin identidad la respuesta es 401 y sin el grupo es 403, antes de llamar a cualquier dependencia.
- En las rutas que pasan a un servicio, el cuerpo de la petición y el de la respuesta no se reescriben, salvo la asignación de técnicos. La API exige que el cuerpo sea un objeto JSON y reenvía solo los filtros de consulta del contrato. Las reglas de negocio las aplica cada servicio.
- Los ids son UUID, el año del IPC es un entero y la vigencia de la tasa de mora es una fecha. Un valor mal formado no se reenvía.
- Al asignar una solicitud, la API comprueba en lldap que `technicianUserId` exista y sea del grupo `tecnicos`, y reenvía a `maintenance` solo ese campo. Si no cumple responde 422 `TECHNICIAN_NOT_VALID`; si lldap no puede contestar, 503 y no asigna.
- `overdue.count` es el número de cuentas en estado `OVERDUE` y `overdue.amount` la suma de su saldo pendiente. Si una dependencia falla, el resumen entero falla: no muestra cifras parciales.

## Identidad

`IDENTITY_PROVIDER` es obligatorio. Si falta o tiene otro valor, la API no arranca.

| Valor | Dónde | Qué hace |
| --- | --- | --- |
| `gateway-headers` | `APP_ENV` `local` o `dev` | toma la identidad de `Remote-*`, que pone Caddy. Una cabecera de identidad repetida deja la petición sin identidad. Con `staging`, `prod`, otro valor o sin `APP_ENV`, la API no arranca |
| `alb-oidc` | AWS | ignora `Remote-*` y toma la identidad de `x-amzn-oidc-data` |

Usa `gateway-headers` solo detrás de un gateway que borre las `Remote-*` del cliente: la API confía en ellas.

Con `alb-oidc` el token debe cumplir todo esto: firma ES256 válida, `signer` igual a `ALB_ARN`, `iss` igual a `OIDC_ISSUER`, `client` igual a `alb-admin` y `exp` sin vencer. Esos campos se leen de la cabecera del JWT, como muestra la [documentación de AWS](https://docs.aws.amazon.com/elasticloadbalancing/latest/application/listener-authenticate-users.html). El usuario sale de `preferred_username` y los grupos de `groups`. La llave pública se descarga de `https://public-keys.auth.elb.<región>.amazonaws.com/<kid>`, con la región tomada de `ALB_ARN`, y se guarda en memoria. No se contemplan las direcciones de AWS GovCloud. Este modo está probado con llaves y tokens propios, no contra un ALB real.

Hacia los servicios viajan `Remote-User`, `Remote-Email`, `Remote-Name` y `Remote-Groups` ya validados, junto con `X-Request-Id`, `traceparent`, `tracestate` y `X-Client`. Si `X-Client` falta o no es válido, la API envía `admin`. Un `tracestate` de más de 512 caracteres se descarta entero. A lldap solo van las cabeceras de correlación.

## Errores

Todos van en `application/problem+json` (RFC 9457).

| Situación | Respuesta |
| --- | --- |
| Un servicio responde 400, 404, 409 o 422 | el mismo código, con su `code`, `detail` y `errors`; `instance` y `requestId` son los de esta API |
| Un servicio responde otra cosa inesperada, incluidos 401, 403 y 500, o lldap rechaza la sesión en `GET /users` | 502 `UPSTREAM_ERROR` |
| Una dependencia no responde, tarda demasiado, responde 502, 503 o 504, o su cortacircuitos está abierto | 503 `UPSTREAM_ERROR` |
| lldap falla de cualquier forma al comprobar un técnico | 503 `UPSTREAM_ERROR` |
| Una ruta desconocida, incluidas `/error` y las que cuelgan de `/metrics/` | 404 `NOT_FOUND` |

## Resiliencia

| Llamada | Tiempo máximo por intento | Reintentos | Cortacircuitos |
| --- | --- | --- | --- |
| Lecturas a los servicios y consulta a lldap | 3 s | 2, con espera exponencial y variación aleatoria, ante fallos de red, tiempo agotado, 502, 503 o 504 | sí |
| Escrituras a los servicios | 15 s | ninguno | sí |
| Inicio de sesión en lldap | 3 s | ninguno | sí |

Cada operación tiene su propio cortacircuitos: se abre cuando falla la mitad de las últimas 8 llamadas y prueba de nuevo a los 5 s. Las respuestas 4xx no cuentan como fallo. Los valores están en las anotaciones de las interfaces `*Reads`, `*Writes` y `LldapClient`.

La API guarda el token de lldap y vuelve a iniciar sesión cuando lldap responde 401. lldap no pagina, así que `GET /users` pide la lista completa y la pagina en memoria. La lista incluye lo que lldap devuelva, también su cuenta de administración.

La resolución de nombres es asíncrona (`quarkus.vertx.use-async-dns=true`) para que un nombre que tarda en resolver no bloquee un event loop.

## Observabilidad

Por cada petición se escribe en la salida estándar una línea que es solo JSON:

```json
{"requestId":"5f0c2a9e","method":"GET","route":"/units/{id}","status":200,"durationMs":12}
```

`route` es la plantilla, o `unmatched` cuando ninguna ruta atendió la petición. La línea no lleva ids, usuario, filtros, cuerpos ni cabeceras. `/health` y `/metrics` no se registran. Tampoco el 413 de un cuerpo de más de 256 KB: Quarkus lo rechaza antes de llegar a este registro. Los demás mensajes, como los avisos de una dependencia que falla, van en el formato de texto habitual, con `requestId` y `traceId`.

Cada cliente REST tiene su propia clave de configuración (`contracts-reads`, `contracts-writes` y así con `payments` y `maintenance`), que es la etiqueta `clientName` de sus métricas. Así cada uno registra las suyas.

## Variables

Los valores de juguete están en [.env.example](.env.example).

| Variable | Obligatoria | Para qué |
| --- | --- | --- |
| `PORT` | no, 8102 | puerto HTTP |
| `APP_ENV` | con `gateway-headers` | `local`, `dev`, `staging` o `prod`; `gateway-headers` solo admite los dos primeros |
| `IDENTITY_PROVIDER` | sí | `gateway-headers` o `alb-oidc` |
| `ALB_ARN` | con `alb-oidc` | ARN del balanceador |
| `OIDC_ISSUER` | con `alb-oidc` | emisor que debe traer el token |
| `CONTRACTS_URL`, `PAYMENTS_URL`, `MAINTENANCE_URL` | sí | direcciones de los servicios |
| `LDAP_GRAPHQL_URL` | sí | dirección base de lldap, sin `/api/graphql` |
| `LDAP_ADMIN_USER`, `LDAP_ADMIN_PASSWORD` | sí | cuenta con la que se consulta lldap |

## Cómo se corre

Desde esta carpeta, con [techo-java-commons](https://github.com/Juferoga/techo-java-commons) como contexto `commons`:

```sh
docker build --build-context commons=../../libs/techo-java-commons -t techo/admin-api:dev .
docker run --rm --env-file .env.example -p 127.0.0.1:8102:8102 techo/admin-api:dev
```

Con los valores del ejemplo, `/health` responde aunque no existan las dependencias. Para el resto de rutas, corre el contenedor en la red del stack de [techo-dev](https://github.com/Juferoga/techo-dev).

## Cómo se prueba

```sh
docker build --build-context commons=../../libs/techo-java-commons --target test .
```

Los servicios y lldap se reemplazan por dobles HTTP dentro de las pruebas. La construcción falla si una prueba falla, si no hay pruebas o si la cobertura baja del 85 % de las líneas o del 80 % de las ramas (JaCoCo). Una prueba exige que las rutas y los filtros de `openapi/openapi.yaml` sean los que existen en el código. La prueba no compara los esquemas de los cuerpos.

JaCoCo es 0.8.16. La extensión `quarkus-jacoco` instrumenta las clases con la versión que trae la plataforma de Quarkus.

El Maven wrapper (3.3.4, Maven 3.9.16) se genera en un contenedor:

```sh
docker build --build-context commons=../../libs/techo-java-commons --target wrapper --output type=local,dest=. .
```

Los patrones del código están en [PATRONES.md](PATRONES.md).

## Licencia

El código y el contenido propio de este repo se publican bajo la [GNU General Public License, versión 2](LICENSE), sin versiones posteriores (SPDX `GPL-2.0-only`).

Quedan excluidos `mvnw`, `mvnw.cmd` y `.mvn/wrapper/maven-wrapper.properties`: son del Maven Wrapper de la Apache Software Foundation y se rigen por la Apache License 2.0, con su texto en [licenses/Apache-2.0.txt](licenses/Apache-2.0.txt) y su aviso en [licenses/Maven-Wrapper-NOTICE.txt](licenses/Maven-Wrapper-NOTICE.txt). Las dependencias que se descargan al construir conservan sus propias licencias.
