# adoptr-back

API Java/Spring Boot de Adoptr. Ver [arquitectura](docs/arquitectura/lineamientos.md), [contrato HTTP](docs/arquitectura/api.md) y [dominio](docs/producto/dominio-y-alcance.md) antes de agregar funcionalidades.

## Levantar localmente (Windows/Linux)

Necesitás Docker con Compose; en Windows, Docker Desktop con contenedores Linux. No hace falta instalar Java ni PostgreSQL. Esto levanta el backend y su base, no el frontend.

**1. Creá `.env.local` dentro de `adoptr-back`** (si ya existe, no lo sobrescribas):

```dotenv
SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/adoptr
SPRING_DATASOURCE_USERNAME=postgres
SPRING_DATASOURCE_PASSWORD=<elegí-una-contraseña>
SECURITY_JWT_SECRET=<generá-un-secreto-nuevo>
SECURITY_JWT_EXPIRATION=3600000
GOOGLE_CLIENT_ID=<client-id-web-de-google>
SPRING_JPA_HIBERNATE_DDL_AUTO=update
PORT=8081
```

No hacen falta credenciales de AWS: en local las imágenes se guardan en la carpeta `local-images/` del proyecto, ignorada por Git. Si tu `.env.local` tiene variables `AWS_*`, borralas.

Reemplazá los valores entre `<...>`. La contraseña es para la base que Docker va a crear. Para generar el secreto JWT:

- Linux: `openssl rand -hex 32`
- PowerShell: `[guid]::NewGuid().ToString('N') + [guid]::NewGuid().ToString('N')`

Pegá el resultado completo en `SECURITY_JWT_SECRET`. Los archivos `.env`, `.env.local` y `.env.develop` están ignorados por Git: **no subirlos ni compartir secretos**. Para evitar diferencias entre Compose y Docker, preferí valores sin comillas ni `$`.

`GOOGLE_CLIENT_ID` es obligatorio en cada entorno y debe coincidir con `NEXT_PUBLIC_GOOGLE_CLIENT_ID` del frontend. Es el Client ID web autorizado para el origen del navegador; no hace falta un secreto de cliente de Google. Este cambio reemplaza `POST /auth/oauth` por `POST /auth/google`: actualizar ambos repositorios.

**2. Desde `adoptr-back`, ejecutá:**

```bash
docker compose --env-file .env.local up --build
```

La primera vez descarga y compila. Cuando termine de arrancar, abrí [Swagger](http://localhost:8081/swagger-ui/index.html).

**3. Para detener:** `Ctrl+C`. Para retirar los contenedores conservando los datos:

```bash
docker compose --env-file .env.local down
```

Los datos quedan guardados en un volumen. **No usar `down -v` salvo que quieras borrarlos.** Esta base es nueva e independiente de PostgreSQL instalado en tu máquina; no importa sus datos. Compose adapta la URL al servicio `db` y espera a que PostgreSQL acepte conexiones. Cambiar la contraseña en `.env.local` después del primer arranque no cambia la contraseña de la base existente.

Si el puerto 8081 está ocupado, detené el backend anterior o cambiá `PORT` en `.env.local`.

**En Linux,** antes del primer arranque creá la carpeta de imágenes para el usuario del contenedor: `mkdir -p local-images && sudo chown 10001:10001 local-images`. Si la crea Docker queda como root y las subidas responden 503.

La carpeta y la base van juntas: si borrás `local-images/` y conservás la base, esas imágenes quedan rotas.

## Imágenes

`IMAGE_STORAGE` elige dónde se guardan. En la base queda solo la `key` en ambos casos.

| Valor | Dónde | Quién lo usa |
|---|---|---|
| `s3` o sin definir | Bucket de AWS S3 | Servidor y `./run.sh develop` |
| `local` | Carpeta `local-images/`, servida en `/local-images` | `docker compose` y `./run.sh local`, ya configurados |

Sin definir usa S3 a propósito: si falta configuración en un servidor, las subidas responden 503 en vez de guardarse en su disco. `local` es solo para desarrollo.

### AWS S3

Las fotos de publicaciones y perfiles se guardan en un bucket público de lectura. Usá un bucket por entorno.

1. **Bucket:** ACLs deshabilitadas. En *Block Public Access* mantené bloqueadas las dos opciones de ACLs y destildá las dos de *bucket policies*.
2. **Lectura pública** (*Permissions → Bucket policy*): permite leer un archivo si se conoce su URL, no listar el bucket.

   ```json
   { "Version": "2012-10-17", "Statement": [{ "Sid": "PublicReadImages", "Effect": "Allow", "Principal": "*", "Action": "s3:GetObject", "Resource": "arn:aws:s3:::TU-BUCKET/*" }] }
   ```

3. **Usuario IAM para el backend**, sin acceso a la consola y con una access key. Nunca uses las claves root.

   ```json
   { "Version": "2012-10-17", "Statement": [{ "Effect": "Allow", "Action": ["s3:PutObject", "s3:DeleteObject"], "Resource": "arn:aws:s3:::TU-BUCKET/*" }] }
   ```

4. **Variables:** cargá en el servidor (o en `.env.develop`) `AWS_REGION`, con la región del bucket, `AWS_S3_BUCKET`, `AWS_ACCESS_KEY_ID` y `AWS_SECRET_ACCESS_KEY`. `AWS_S3_PUBLIC_BASE_URL` es opcional: si queda vacía se usa la URL pública del bucket; sirve para pasar a un CDN sin tocar la base.

Como el bucket no permite listar, un archivo que no existe responde 403, no 404.

## Otras formas de ejecutar

- **PostgreSQL instalado en el host (Linux):** usá sus credenciales en `.env.local`, la URL con `localhost` y ejecutá `./run.sh local`. Solo levanta el backend, usando la red del host.
- **Base remota:** creá `.env.develop` con las mismas variables, pero con URL JDBC, usuario y contraseña de esa base, más las `AWS_*` de su bucket: la base y las imágenes tienen que ser del mismo entorno. Ejecutá `./run.sh develop`. Corre Docker localmente, no realiza despliegues remotos.
- **Sin Docker:** necesitás JDK 25 y PostgreSQL. Exportá las variables en tu terminal, incluida `IMAGE_STORAGE=local`, y ejecutá `./gradlew bootRun`. Gradle no carga los archivos `.env` automáticamente.

Los scripts construyen el mismo Dockerfile multietapa con JDK/JRE 25 y usuario sin privilegios. No incluyen secretos en la imagen. `ddl-auto=update` es para desarrollo; para producción se requieren migraciones y revisión de seguridad. Los secretos anteriormente versionados deben rotarse: borrarlos del archivo no los elimina del historial. Consultar las limitaciones de autenticación en el [contrato HTTP](docs/arquitectura/api.md).

## Pruebas

```bash
./gradlew test
```

La suite completa requiere PostgreSQL accesible y las variables JDBC/JWT de prueba. La prueba de contexto configura un Client ID ficticio; las pruebas del validador usan claves de prueba y no llaman a Google. La construcción de la imagen ejecuta `bootJar`, no las pruebas.
