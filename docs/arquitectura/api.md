# Contrato HTTP observado — backend

Contrato inferido de los controllers y `SecurityConfig` en esta versión del repositorio; no representa un contrato aprobado ni el resultado de una máquina concreta. Puerto por defecto configurado: 8081. Rutas de documentación: `/swagger-ui/index.html` y `/v3/api-docs`. La configuración OpenAPI anuncia Bearer JWT globalmente, pero `/auth/**`, Swagger y las lecturas de provincias y localidades están permitidos sin token.

| Método / ruta | Autenticación | Request | Respuesta / límites |
| --- | --- | --- | --- |
| `POST /auth/oauth` | No | JSON `{ "provider": "google", "token": "<Google ID token>" }`. `provider` y `token` son obligatorios y no pueden estar en blanco. | 200 `{ "token": "<JWT Adoptr>", "user": { "id": number, "provider": string, "providerUserId": string, "email": string, "name": string, "profile": null/object, "createdAt": string } }`. 400 `VALIDATION_ERROR` si falta un campo y 400 `MALFORMED_REQUEST` si el JSON está mal formado. Un ID token de Google inválido o vencido **todavía llega como 500** (el validador lanza `RuntimeException`); pendiente de mapear a 401. No hay control confiable del `provider`. |
| `GET /provinces` | No (pública) | Sin cuerpo | 200 `[{ "id": number, "name": string }]`, las 24 provincias ordenadas por nombre. El `id` es el código oficial de Georef como número (`"06"` → `6`). Un header `Authorization` inválido se ignora: la ruta no responde 401. |
| `GET /provinces/{provinceId}/localities?q=texto` | No (pública) | `q`: texto a buscar, entre 2 y 100 caracteres. Se ignoran mayúsculas, tildes y espacios de más. | 200 `[{ "id": number, "name": string, "displayName": string }]`, hasta 20 localidades de la provincia cuyo nombre contiene el texto: primero las que empiezan con él y después el resto, por nombre. `id` es el código oficial de Georef como número. `displayName` es el texto a mostrar: igual a `name`, salvo que el nombre se repita en la provincia, en cuyo caso agrega el departamento entre paréntesis (`"San Pedro (Choya)"`). 400 `VALIDATION_ERROR` si `q` falta, es corto o largo, o si `provinceId` no es numérico. 404 `PROVINCE_NOT_FOUND` si la provincia no existe. Un header `Authorization` inválido se ignora. |
| `GET /user/google-photo` | Bearer JWT; no exige perfil | Sin cuerpo | 200 `{ "url": string \| null }`: la foto de la cuenta de Google del usuario del token, para mostrarla como opción antes de usarla con `PUT /profile/photo/google`. `null` si la cuenta no tiene foto o no es de `https://*.googleusercontent.com`. Google también manda una foto con la inicial cuando la persona no subió ninguna: no se puede distinguir. 401 sin token. |
| `GET /profile` | `Authorization: Bearer <JWT Adoptr>` | Sin cuerpo | 200 con el `ProfileDTO` del usuario del token (forma abajo). 404 `{ "code":"PROFILE_NOT_FOUND", "message":"No se encontró el perfil" }` si el usuario todavía no tiene perfil. 401 si el token falta o no es válido. |
| `POST /profile` | Bearer JWT | `ProfileDTOin` (abajo). El dueño es siempre el usuario del token. | 201 con el `ProfileDTO` creado. 400 `VALIDATION_ERROR` si falta un campo obligatorio o un dato es inválido (el mensaje lista `campo: motivo`). 400 `MALFORMED_REQUEST` si `profileType` o `genderType` no son valores válidos. 400 `LOCALITY_NOT_FOUND` si `localityId` no existe. 409 `PROFILE_ALREADY_EXISTS` si el usuario ya tiene perfil (para cambiarlo, `PUT /profile`). 401 sin token válido. |
| `PUT /profile` | Bearer JWT | `ProfileUpdateDTOin`: los campos de `ProfileDTOin` sin `profileType` (si llega, se ignora). Reemplaza todos los datos del perfil del usuario del token; la foto se cambia aparte. | 200 con el `ProfileDTO` actualizado. El tipo de perfil no cambia: se validan los campos de su tipo, con las mismas reglas que el alta, y los del otro tipo se ignoran. 400 `VALIDATION_ERROR` (campo faltante, en blanco o demasiado largo, web sin `http://` o `https://`), 400 `LOCALITY_NOT_FOUND`, 404 `PROFILE_NOT_FOUND` si todavía no tiene perfil (un body inválido da 400 antes), 401 sin token válido. Si falla, el perfil no cambia. |
| `PUT /profile/photo` | Bearer JWT | `multipart/form-data` con la parte `file`, con los mismos formatos y límites que las fotos de adopción. Si no es cuadrada, se recorta al centro en 1:1. Sube la foto o reemplaza la anterior. | 200 `ProfileDTO` con `photoUrl`. 404 `PROFILE_NOT_FOUND`, 409 `PROFILE_PHOTO_CONFLICT` (otra subida simultánea), 400 `VALIDATION_ERROR` sin `file`, 400 `IMAGE_INVALID`, 413 `IMAGE_TOO_LARGE`, 415 `UNSUPPORTED_MEDIA_TYPE`, 503 `IMAGE_STORAGE_UNAVAILABLE`, 401 sin token. |
| `PUT /profile/photo/google` | Bearer JWT | Sin cuerpo. Usa la foto de la cuenta de Google que el back guardó en el último login, nunca una URL que mande el cliente. | 200 `ProfileDTO` con `photoUrl`: la foto se descarga (solo de `https://*.googleusercontent.com`, en 800 px, sin seguir redirecciones, con timeout y hasta 5 MB), se procesa y recorta igual que en `PUT /profile/photo` y reemplaza la anterior. 404 `PROFILE_NOT_FOUND`, 404 `GOOGLE_PHOTO_NOT_FOUND` si la cuenta no tiene foto (o todavía no volvió a iniciar sesión desde que existe esta función), 503 `GOOGLE_PHOTO_UNAVAILABLE` si Google no responde o lo que devuelve no es una imagen válida, 409 `PROFILE_PHOTO_CONFLICT`, 503 `IMAGE_STORAGE_UNAVAILABLE`, 401 sin token. |
| `DELETE /profile/photo` | Bearer JWT | Sin cuerpo | 204. 404 `PROFILE_NOT_FOUND` o `PROFILE_PHOTO_NOT_FOUND`, 401 sin token. |
| `GET /adoptions?species=&sex=&size=&provinceId=&localityId=&lifeStage=&page=0&pageSize=20` | No (pública) | Filtros opcionales, combinados con Y: `species` (`DOG`/`CAT`), `sex` (`MALE`/`FEMALE`/`UNKNOWN`), `size` (`SMALL`/`MEDIUM`/`LARGE`), `provinceId`, `localityId` (ids de Georef) y `lifeStage` (`PUPPY`/`ADULT`/`SENIOR`). `page` desde 0 (por defecto 0); `pageSize` de 1 a 50 (por defecto 20). Un Bearer inválido se ignora. | 200 `Page<AdoptionSummaryDTO>` solo con publicaciones `AVAILABLE` y no dadas de baja, de la más nueva a la más vieja. Una combinación sin resultados posibles (localidad de otra provincia, `size` con `CAT`) o una página posterior a la última devuelve `items` vacío, no un error. 400 `VALIDATION_ERROR` si un filtro tiene un valor inexistente (`?species=PEZ`) o `page`/`pageSize` están fuera de rango. |
| `POST /adoptions` | Bearer JWT y perfil creado | `AdoptionDTOin` (abajo). El autor es siempre el usuario del token. | 201 `AdoptionDTO` con `status: "AVAILABLE"`. 400 `VALIDATION_ERROR` (campo faltante o en blanco, largo excedido, tamaño que no corresponde a la especie, fecha futura o de hace más de 30 años); 400 `MALFORMED_REQUEST` (JSON mal formado, enum inexistente, fecha que no es `aaaa-mm`); 400 `LOCALITY_NOT_FOUND`; 403 `PROFILE_REQUIRED` si el usuario no tiene perfil; 401 sin token válido. |
| `GET /adoptions/{id}` | No (pública) | Sin cuerpo. Un Bearer válido es opcional y solo cambia `viewerIsOwner`; uno inválido o vencido se ignora. | 200 `AdoptionDTO`, también si está `ADOPTED`, con `Cache-Control: private`. 404 `ADOPTION_NOT_FOUND` si no existe o fue dada de baja. |
| `PUT /adoptions/{id}` | Bearer JWT, solo quien publicó | `AdoptionDTOin`: reemplaza la ficha completa. No cambia estado, autor ni fecha de alta. | 200 `AdoptionDTO`. 404 `ADOPTION_NOT_FOUND`, después 403 `ADOPTION_NOT_OWNER`, después los 400 de `POST`. Un body con campos faltantes da 400 antes de chequear el dueño. 401 sin token válido. |
| `PATCH /adoptions/{id}/status` | Bearer JWT, solo quien publicó | `{ "status": "AVAILABLE" \| "ADOPTED" }` | 200 `AdoptionDTO`. Cualquier transición entre los dos estados; si ya tenía ese estado devuelve 200 sin cambiar `updatedAt`. 400 `VALIDATION_ERROR` sin `status`, 400 `MALFORMED_REQUEST` con un estado inexistente, 404 `ADOPTION_NOT_FOUND`, 403 `ADOPTION_NOT_OWNER`, 401 sin token. |
| `DELETE /adoptions/{id}` | Bearer JWT, solo quien publicó | Sin cuerpo | 204. Baja lógica: deja de aparecer en el detalle (404) y en `/adoptions/mine`; repetirla da 404. Solo se pueden eliminar las que están `AVAILABLE`: una `ADOPTED` da 409 `ADOPTION_ADOPTED_NOT_DELETABLE`. 403 `ADOPTION_NOT_OWNER`, 401 sin token. |
| `POST /adoptions/{id}/photos` | Bearer JWT, solo quien publicó | `multipart/form-data` con la parte `file`: JPEG, PNG o WebP, hasta 5 MB y 40 megapíxeles. | 201 `AdoptionDTO` con la foto al final de `photos`. Hasta 5 fotos, opcionales. 404 `ADOPTION_NOT_FOUND`, 403 `ADOPTION_NOT_OWNER`, 409 `ADOPTION_PHOTO_LIMIT_REACHED`, 409 `ADOPTION_PHOTO_CONFLICT` (otra subida simultánea; se puede reintentar), 400 `VALIDATION_ERROR` sin `file`, 400 `IMAGE_INVALID`, 413 `IMAGE_TOO_LARGE`, 415 `UNSUPPORTED_MEDIA_TYPE`, 503 `IMAGE_STORAGE_UNAVAILABLE`, 401 sin token. |
| `DELETE /adoptions/{id}/photos/{photoId}` | Bearer JWT, solo quien publicó | Sin cuerpo | 204. Si era la portada, pasa a serlo la siguiente. 404 `ADOPTION_NOT_FOUND` o `ADOPTION_PHOTO_NOT_FOUND` (no existe o es de otra publicación), 403 `ADOPTION_NOT_OWNER`, 401 sin token. |
| `GET /adoptions/mine?status=&page=0&pageSize=20` | Bearer JWT | `status` opcional (`AVAILABLE`/`ADOPTED`): sin él trae todos los estados. `page` desde 0 (por defecto 0); `pageSize` de 1 a 50 (por defecto 20). | 200 `Page<AdoptionSummaryDTO>` con las publicaciones del usuario del token (solo las del estado pedido, si viene `status`), sin las dadas de baja, de la más nueva a la más vieja. 400 `VALIDATION_ERROR` si `status` no es un estado válido o `page`/`pageSize` están fuera de rango. 401 sin token. |
| `GET /profiles/{id}` | No (pública) | Sin cuerpo. Un Bearer inválido se ignora. | 200 `PublicProfileDTO` (abajo) del perfil con ese id. 404 `PROFILE_NOT_FOUND` si no existe. 400 `VALIDATION_ERROR` si `id` no es numérico. |
| `GET /profiles/{id}/adoptions?status=&page=0&pageSize=20` | No (pública) | Mismos parámetros que `/adoptions/mine`. Un Bearer inválido se ignora. | 200 `Page<AdoptionSummaryDTO>` con las publicaciones de ese perfil (solo las del estado pedido, si viene `status`), sin las dadas de baja, de la más nueva a la más vieja. 404 `PROFILE_NOT_FOUND` si el perfil no existe. 400 `VALIDATION_ERROR` si `id` no es numérico, `status` no es válido o `page`/`pageSize` están fuera de rango. |

### Perfil

Hay un perfil por usuario, de tipo `PERSON` u `ORGANIZATION`. En los dos casos se puede adoptar y publicar: solo cambian los datos.

**`ProfileDTOin`** (request de `POST /profile`; `PUT /profile` usa los mismos campos sin `profileType`). Los textos se recortan; un texto en blanco cuenta como ausente. Los campos del otro tipo se ignoran y no se guardan.

| Campo | Tipo | Obligatorio | Límite |
| --- | --- | --- | --- |
| `profileType` | `"PERSON"` \| `"ORGANIZATION"` | Siempre | |
| `description` | string | Siempre | 500 |
| `localityId` | number (id de Georef) | Siempre | Debe existir |
| `firstName`, `lastName` | string | Persona | 100 c/u |
| `genderType` | `"FEMALE"` \| `"MALE"` \| `"X"` | Persona | |
| `organizationName` | string | Organización | 150 |
| `instagram`, `facebook` | string libre (usuario, link o nombre de página) | No | 100 c/u |
| `website` | string, empieza con `http://` o `https://` | No | 255 |

**`ProfileDTO`** (respuesta de `GET` y `POST /profile`, y `user.profile` en `POST /auth/oauth`, que es `null` si el usuario no tiene perfil):

```json
{
  "id": 1,
  "profileType": "PERSON",
  "description": "string",
  "photoUrl": null,
  "locality": { "id": 6441030, "name": "La Plata", "displayName": "La Plata" },
  "province": { "id": 6, "name": "Buenos Aires" },
  "firstName": "string", "lastName": "string", "genderType": "X",
  "organizationName": null, "instagram": null, "facebook": null, "website": null
}
```

Los campos de persona vienen en `null` en un perfil de organización y viceversa: el front decide por `profileType`. `photoUrl` es `null` si el perfil no tiene foto.

**`PublicProfileDTO`** (respuesta de `GET /profiles/{id}`, visible para cualquiera): los mismos campos que `ProfileDTO` **sin `genderType`**. Nunca incluye email, ids de proveedor ni el id interno del usuario.

### Publicación de adopción

Decisiones de producto en [dominio](../producto/dominio-y-alcance.md). Fechas con hora en ISO local sin zona (hora de Argentina), por ejemplo `"2026-11-07T12:00:00"`.

**`AdoptionDTOin`** (request de `POST` y `PUT /adoptions/{id}`). `petName` y `description` se recortan; en blanco cuentan como ausentes.

| Campo | Tipo | Obligatorio | Regla |
| --- | --- | --- | --- |
| `petName` | string | Sí | Hasta 50 caracteres |
| `description` | string | Sí | Hasta 2000 caracteres |
| `species` | `"DOG"` \| `"CAT"` | Sí | |
| `sex` | `"MALE"` \| `"FEMALE"` \| `"UNKNOWN"` | Sí | |
| `size` | `"SMALL"` \| `"MEDIUM"` \| `"LARGE"` \| `null` | Solo perros | Obligatorio si es perro; debe ser `null` o faltar si es gato |
| `estimatedBirthDate` | string `"aaaa-mm"` | Sí | No futura ni de hace más de 30 años (el mes actual vale) |
| `vaccinated`, `dewormed`, `neutered` | boolean | Sí | Solo sí o no: si no se sabe, se envía `false` |
| `localityId` | number (id de Georef) | Sí | Debe existir |

**`AdoptionDTO`** (detalle; respuesta de `POST`, `GET /{id}`, `PUT` y `PATCH`):

```json
{
  "id": 12,
  "petName": "Luna",
  "description": "Muy cariñosa.",
  "species": "DOG",
  "sex": "FEMALE",
  "size": "MEDIUM",
  "estimatedBirthDate": "2024-03",
  "lifeStage": "ADULT",
  "vaccinated": true,
  "dewormed": true,
  "neutered": false,
  "status": "AVAILABLE",
  "locality": { "id": 6441030, "name": "La Plata", "displayName": "La Plata" },
  "province": { "id": 6, "name": "Buenos Aires" },
  "owner": { "profileId": 3, "displayName": "Refugio Patitas", "profileType": "ORGANIZATION", "photoUrl": "https://…/profiles/3/….jpg" },
  "photos": [{ "id": 1, "url": "https://adoptr.s3.sa-east-1.amazonaws.com/adoptions/12/a1b2c3.jpg" }],
  "coverPhotoUrl": null,
  "viewerIsOwner": false,
  "createdAt": "2026-11-07T12:00:00",
  "updatedAt": "2026-11-07T12:00:00"
}
```

- `lifeStage` se calcula con los meses cumplidos hasta el mes actual: `PUPPY` menos de 12, `ADULT` de 12 a menos de 96 (8 años), `SENIOR` 96 o más.
- `owner` es el responsable: el id de su perfil (para enlazar a `GET /profiles/{id}`), nombre y apellido de una persona o nombre de la organización, el tipo de perfil y la URL de su foto de perfil (`null` si no tiene). Nunca incluye email, ids de proveedor ni el id interno del usuario.
- `photos` viene en orden y vacía si no hay fotos: la primera es la portada. Las URLs son públicas y no vencen. Una imagen subida siempre se guarda como JPEG de hasta 1600 px por lado, sin metadatos (se descarta la ubicación GPS) y con la orientación ya aplicada. Las fotos de adopción se guardan además **verticales, en 3:4** (hasta 1200×1600): el front las recorta antes de subirlas y, si llega otra proporción, el back recorta al centro lo que sobra. Las fotos de perfil conservan su proporción. El detalle no completa `coverPhotoUrl`: usar `photos`.
- `viewerIsOwner` es `true` solo si el request trae un JWT válido de quien publicó. Sirve para que la interfaz muestre «Editar», «Marcar como adoptada» o «Dar de baja»; los permisos reales los verifica el backend en cada operación. Como la respuesta cambia según quién mira, el detalle sale con `Cache-Control: private` y **no debe cachearse compartido entre usuarios**.

**`AdoptionSummaryDTO`** (tarjeta de `GET /adoptions` y `GET /adoptions/mine`): los mismos campos que `AdoptionDTO` sin `description`, `owner`, `photos` ni `viewerIsOwner`, con `coverPhotoUrl` (`null` si no tiene fotos).

**`Page<T>`** (listados paginados):

```json
{ "items": [], "page": 0, "pageSize": 20, "totalItems": 134, "totalPages": 7 }
```

### Favoritos

Una persona con sesión guarda publicaciones para verlas después («Guardadas» en la interfaz). Hoy solo se guardan publicaciones de adopción; la tabla apunta a `Publication` para sumar otros tipos. Decisiones en [dominio](../producto/dominio-y-alcance.md). Todas las rutas requieren Bearer y responden 401 `UNAUTHENTICATED` sin token válido.

| Método y ruta | Request | Respuesta | Errores |
| --- | --- | --- | --- |
| `GET /favorites/adoptions` | Query opcional `species` (`DOG` \| `CAT`), `page` (desde 0) y `pageSize` | 200 `Page<AdoptionSummaryDTO>` con las favoritas del usuario del token, de la guardada más reciente a la más vieja, en cualquier estado (las adoptadas siguen apareciendo). Las dadas de baja no aparecen. | 400 `VALIDATION_ERROR` si `species` no es válido |
| `GET /favorites/ids` | — | 200 `{ "publicationIds": [3, 1] }`: los ids de todas las favoritas activas, para marcar el corazón en el catálogo sin agregar token al catálogo público | — |
| `PUT /favorites/{publicationId}` | Sin body | 204. Idempotente: si ya estaba guardada, o si llegan dos pedidos a la vez, también responde 204 | 404 `PUBLICATION_NOT_FOUND` si no existe, fue dada de baja o no es de adopción; 403 `FAVORITE_OWN_PUBLICATION` si es propia |
| `DELETE /favorites/{publicationId}` | Sin body | 204, aunque no estuviera guardada o la publicación ya no exista | — |

### Chat

Conversaciones entre quien publicó y una persona interesada, **una por publicación y persona interesada**: contactar al mismo usuario por otra publicación abre otro chat. Hoy solo se inicia desde publicaciones de adopción; la conversación apunta a `Publication` para sumar otros tipos. Decisiones en [dominio](../producto/dominio-y-alcance.md). Los mensajes **se envían por HTTP** y **se reciben en tiempo real por WebSocket** (más abajo). Todas las rutas requieren Bearer y responden 401 `UNAUTHENTICATED` sin token válido.

| Método y ruta | Request | Respuesta | Errores |
| --- | --- | --- | --- |
| `POST /conversations` | `{ "publicationId": number, "body": string }` | La conversación nace con el primer mensaje. **201** `ConversationDTO` si se creó; **200** si ya existía (el mensaje se suma a ella). Es lo que usa el botón «Contactar». | 400 `VALIDATION_ERROR` (falta `publicationId`, `body` en blanco o de más de 2000 caracteres); 404 `PUBLICATION_NOT_FOUND` (no existe, fue dada de baja o no es de adopción); 403 `CHAT_OWN_PUBLICATION` (es propia); 403 `PROFILE_REQUIRED` (sin perfil); 409 `CHAT_READ_ONLY` (está `ADOPTED`); 409 `CHAT_CONFLICT` (dos primeros mensajes simultáneos de la misma persona; se puede reintentar). Se controlan en ese orden. |
| `GET /conversations?role=&publicationId=&page=0&pageSize=20` | `role` opcional: `OWNER` (me contactaron por mis publicaciones) o `INTERESTED` (contacté yo); sin él, las dos bandejas juntas. `publicationId` opcional. `pageSize` de 1 a 50. | 200 `Page<ConversationDTO>` de las conversaciones en las que participa el usuario, de la de actividad más reciente a la más vieja. | 400 `VALIDATION_ERROR` si `role` no es válido o la paginación está fuera de rango |
| `GET /conversations/{id}` | — | 200 `ConversationDTO` | 404 `CHAT_CONVERSATION_NOT_FOUND` si no existe **o el usuario no participa** (no revela qué conversaciones existen) |
| `GET /conversations/{id}/messages?before=&pageSize=30` | `before` opcional: id de mensaje (cursor). `pageSize` de 1 a 50 (por defecto 30). | 200 `{ "items": MessageDTO[], "hasMore": boolean }`. Sin `before`, los más recientes; con `before`, los anteriores a ese id. `items` va **del más viejo al más nuevo**; para cargar más, pedir con `before` = id del primer elemento. También funciona en chats de solo lectura. | 404 `CHAT_CONVERSATION_NOT_FOUND` |
| `POST /conversations/{id}/messages` | `{ "body": string }` (se recorta; hasta 2000 caracteres) | 201 `MessageDTO` | 400 `VALIDATION_ERROR`; 404 `CHAT_CONVERSATION_NOT_FOUND`; 409 `CHAT_READ_ONLY` |
| `PUT /conversations/{id}/read` | Sin body | 204. Marca como leído todo lo recibido hasta ahora para quien llama. Llamarlo al abrir el chat y al recibir mensajes con el chat abierto. | 404 `CHAT_CONVERSATION_NOT_FOUND` |

**Botón «Contactar»** en el detalle de una publicación ajena: `GET /conversations?role=INTERESTED&publicationId={id}` devuelve el chat existente (si hay) para ir directo a él; si `items` viene vacío, mostrar el campo del primer mensaje y enviarlo con `POST /conversations`.

**`ConversationDTO`** (cambia según quién mira):

```json
{
  "id": 14,
  "role": "OWNER",
  "publication": {
    "id": 74, "type": "ADOPTION", "petName": "Luna", "species": "DOG",
    "status": "AVAILABLE", "coverPhotoUrl": null, "deleted": false
  },
  "counterpart": { "profileId": 6, "displayName": "Ana Pérez", "profileType": "PERSON", "photoUrl": null },
  "lastMessage": { "id": 15, "conversationId": 14, "senderRole": "INTERESTED", "body": "Hola, ¿sigue disponible?", "createdAt": "2026-11-15T18:30:48" },
  "unreadCount": 1,
  "readOnly": false,
  "createdAt": "2026-11-15T18:30:47",
  "lastMessageAt": "2026-11-15T18:30:48"
}
```

- `role`: `OWNER` si la publicación es de quien mira (lo contactaron), `INTERESTED` si inició quien mira (contactó). Sirve para filtrar o separar las bandejas en el front.
- `counterpart`: la otra persona, con la misma forma que `owner` de una adopción (para enlazar a `GET /profiles/{id}`), incluida su foto. Las fotos de toda la bandeja se buscan en una sola consulta. Nunca incluye email ni ids internos.
- `publication`: lo justo para la bandeja y el encabezado. `petName`, `species` y `status` son `null` en publicaciones que no son de adopción. `deleted: true` significa que la publicación fue dada de baja y su detalle ya no se puede abrir.
- `unreadCount`: mensajes de la otra persona posteriores a la última vez que quien mira marcó leído. Al enviar un mensaje, lo anterior queda leído automáticamente.
- `readOnly`: `true` si la publicación está `ADOPTED` o fue dada de baja. Se puede leer el historial pero no escribir (409 `CHAT_READ_ONLY`). No se guarda: si vuelve a `AVAILABLE`, el chat se reabre.

**`MessageDTO`**: `{ id, conversationId, senderRole, body, createdAt }`. `senderRole` (`OWNER` o `INTERESTED`) es igual para los dos participantes: el mensaje es propio si coincide con el `role` de la conversación. Los `id` son crecientes y ordenan los mensajes.

#### Tiempo real (WebSocket + STOMP)

- **Endpoint:** `ws://<host>:8081/ws` (STOMP 1.2 sobre WebSocket nativo, sin SockJS). El origen debe estar entre los del CORS (hoy `http://localhost:3000`).
- **Autenticación:** el navegador no manda headers en el handshake, así que el JWT va en el frame `CONNECT`: `Authorization: Bearer <JWT Adoptr>`. Sin token o con uno inválido el servidor responde un frame `ERROR` (`message: UNAUTHENTICATED`) y cierra.
- **Suscripción:** una sola, a `/user/queue/chat`. Recibe los mensajes de **todas** las conversaciones del usuario. Solo se permite suscribirse a `/user/queue/...` (otro destino da `ERROR` `ACCESS_DENIED`) y el canal es solo de recepción: `SEND` está bloqueado; los mensajes se envían por `POST`.
- **Evento:** `{ "type": "MESSAGE", "message": MessageDTO }`. Llega a los dos participantes, también a quien escribió (así se sincronizan sus otras pestañas). Usar `message.conversationId` para agregarlo al chat abierto o actualizar la bandeja (último mensaje, `unreadCount`, orden). Si el chat está abierto, deduplicar por `message.id` contra la respuesta del `POST`. `type` deja lugar para eventos futuros: ignorar los tipos desconocidos.
- **Heartbeats:** el servidor ofrece 10 s en ambos sentidos.
- **Reconexión:** el evento se emite una sola vez y solo después de guardar el mensaje; si el cliente estaba desconectado, no se reenvía. Al reconectar, recargar la bandeja y el historial del chat abierto por HTTP.

```js
// @stomp/stompjs
const client = new Client({
  brokerURL: 'ws://localhost:8081/ws',
  connectHeaders: { Authorization: `Bearer ${token}` },
  heartbeatIncoming: 10000,
  heartbeatOutgoing: 10000,
  onConnect: () => client.subscribe('/user/queue/chat', (frame) => {
    const event = JSON.parse(frame.body);
    if (event.type === 'MESSAGE') handleMessage(event.message);
  }),
});
client.activate();
```

Límite actual: el broker vive en memoria del backend, así que funciona con una sola instancia. Con varias instancias, pasar a un broker externo (RabbitMQ, ActiveMQ) con `enableStompBrokerRelay`; el contrato para el front no cambia.

### Reportes

Una persona con sesión reporta una publicación de adopción ajena, eligiendo un motivo del catálogo. Hoy solo se reportan publicaciones. Decisiones en [dominio](../producto/dominio-y-alcance.md). Todas las rutas requieren Bearer y responden 401 `UNAUTHENTICATED` sin token válido.

| Método y ruta | Request | Respuesta | Errores |
| --- | --- | --- | --- |
| `POST /reports` | JSON `{ "publicationId": number, "reasonCode": string, "comment"?: string }`. `comment` es opcional, de hasta 500 caracteres; se guarda sin espacios al principio ni al final, y si queda vacío se guarda como `null`. No exige perfil. | 204. El reporte queda pendiente para la moderación. Quien publicó no ve quién reportó. | Se controlan en este orden: 400 `VALIDATION_ERROR` (falta `publicationId` o `reasonCode`, o `comment` supera 500 caracteres); 404 `PUBLICATION_NOT_FOUND` (no existe, fue dada de baja o no es de adopción); 403 `REPORT_OWN_PUBLICATION` (es propia); 409 `REPORT_NOT_REPORTABLE` (está `ADOPTED`: solo se reportan publicaciones en adopción); 400 `REPORT_REASON_NOT_FOUND` (el código no existe); 409 `REPORT_ALREADY_EXISTS` (la persona ya la reportó, también si llegan dos pedidos a la vez). |
| `GET /reports/reasons` | — | 200 `[{ "code": string, "label": string, "description": string }]`: los motivos para reportar una publicación, en el orden en que se muestran. `code` es estable y es lo que se envía al reportar. El catálogo se carga al arrancar desde `src/main/resources/data/report/reasons.json`: se agregan los códigos que falten y no se modifican ni borran los existentes. | — |

### Moderación

Endpoints de la administración (`adoptr-admin-front`). Decisiones en [dominio](../producto/dominio-y-alcance.md). Todas las rutas `/admin/**` requieren Bearer (401 `UNAUTHENTICATED` sin token válido) y que el usuario del token sea moderador: si su email no está en `MODERATOR_EMAILS` (separados por coma, sin distinguir mayúsculas ni espacios), responden 403 `ACCESS_DENIED`. El rol no viaja en el JWT ni se guarda en la base: se calcula en cada request a partir del email del usuario, así que sacar un email de la variable corta el acceso al reiniciar el backend. Variable vacía o sin definir: nadie es moderador.

| Método y ruta | Request | Respuesta | Errores |
| --- | --- | --- | --- |
| `GET /admin/me` | — | 200 `{ "id": number, "name": string, "email": string }` del moderador. Sirve para que la administración confirme el acceso después del login. | 403 `ACCESS_DENIED` |
| `GET /admin/reported-publications?filter=PENDING\|REMOVED&page=0&pageSize=20` | `filter` opcional, por defecto `PENDING`. `page` desde 0 y `pageSize` de 1 a 50, como en los demás listados. | 200 `Page<{ "publication": AdoptionSummaryDTO, "state": "ACTIVE"\|"DELETED_BY_OWNER"\|"REMOVED_BY_MODERATION", "pendingReports": number, "lastReportedAt": string \| null }>`. `PENDING`: publicaciones con al menos un reporte pendiente, también las dadas de baja por su dueño, de la que más reportes pendientes tiene a la que menos y, a igual cantidad, por el reporte pendiente más reciente. `REMOVED`: publicaciones eliminadas por moderación, de la eliminación más reciente a la más vieja; `pendingReports` es 0 y `lastReportedAt` es `null` si no les quedan reportes pendientes. | 400 `VALIDATION_ERROR` si `filter`, `page` o `pageSize` no son válidos; 403 `ACCESS_DENIED` |
| `GET /admin/publications/{id}` | — | 200 `{ "publication": AdoptionSummaryDTO, "description": string, "photoUrls": string[], "owner": OwnerDTO \| null, "state": "ACTIVE"\|"DELETED_BY_OWNER"\|"REMOVED_BY_MODERATION", "removal": { "removedAt": string, "moderatorName": string, "reason": string } \| null, "reports": [{ "id": number, "reasonCode": string, "reasonLabel": string, "comment": string \| null, "status": "PENDING"\|"RESOLVED"\|"DISMISSED", "createdAt": string, "closedAt": string \| null }] }`. Responde también si la publicación fue dada de baja. `removal` solo viene en `REMOVED_BY_MODERATION`, con la última eliminación. Los reportes van del más nuevo al más viejo y **no dicen quién reportó**. | 404 `PUBLICATION_NOT_FOUND` si no existe; 403 `ACCESS_DENIED` |
| `POST /admin/publications/{id}/removal` | JSON `{ "reason": string }`, obligatorio, de hasta 500 caracteres; se guarda sin espacios al principio ni al final. | 204. Elimina la publicación por moderación: deja de verse igual que una baja del dueño (404 en el detalle público, fuera del catálogo, de «mis publicaciones», del perfil y de las guardadas, chat en solo lectura). Sus reportes pendientes pasan a `RESOLVED`, y quedan registrados quién la eliminó, cuándo y por qué. No cambia `updatedAt`. | Se controlan en este orden: 400 `VALIDATION_ERROR` (falta `reason`, está en blanco o supera 500 caracteres); 404 `PUBLICATION_NOT_FOUND`; 409 `MODERATION_NOT_ACTIVE` (ya fue dada de baja, por su dueño o por moderación); 409 `MODERATION_ADOPTED_NOT_REMOVABLE` (está `ADOPTED`); 403 `ACCESS_DENIED` |
| `DELETE /admin/publications/{id}/removal` | — | 204. Restaura una publicación eliminada por moderación: vuelve a verse como antes, en el estado que tenía. Los reportes resueltos no se reabren. No cambia `updatedAt`. | 404 `PUBLICATION_NOT_FOUND`; 409 `MODERATION_NOT_REMOVED` (está activa o la dio de baja su dueño: una baja del dueño no se puede deshacer); 403 `ACCESS_DENIED` |
| `POST /admin/reports/{id}/dismissal` | — | 204. Descarta un reporte pendiente: pasa a `DISMISSED`, con quién y cuándo lo cerró. Se puede descartar aunque la publicación esté adoptada o dada de baja. | 404 `REPORT_NOT_FOUND`; 409 `REPORT_NOT_PENDING` (ya estaba resuelto o descartado); 403 `ACCESS_DENIED` |

## Formato de errores

Todos los errores tienen el cuerpo `{ "code": string, "message": string }`, tanto los del filtro de seguridad como los de los controllers. **`code` es un texto estable y único en toda la API** (`MAYÚSCULAS_CON_GUIONES`): el front decide por `code`, no por `message`, que puede cambiar de redacción. Los errores de un módulo llevan su prefijo (`PROFILE_…`, `PUBLICATION_…`); los de `CommonError` son transversales:

| Estado | `code` | Cuándo |
| --- | --- | --- |
| 401 | `UNAUTHENTICATED` | Token ausente, inválido, vencido o firmado con otro secreto (lo emite `AuthenticationEntryPoint`, no el handler MVC). |
| 403 | `ACCESS_DENIED` | Autenticado sin permiso: lo emite `AccessDeniedHandler` y también las rutas `/admin/**` cuando quien llama no es moderador. Los 403 de reglas de negocio llevan su propio `code` (ver abajo). |
| 400 | `VALIDATION_ERROR` | Falla de validación de un DTO (el mensaje lista `campo: motivo` de cada campo), de un parámetro de búsqueda o de un parámetro de ruta con formato inválido. |
| 400 | `MALFORMED_REQUEST` | Cuerpo ilegible o JSON mal formado. |
| 404 | `ROUTE_NOT_FOUND` | Ruta inexistente. |
| 405 | `METHOD_NOT_ALLOWED` | Método HTTP no permitido en la ruta. |
| 415 | `UNSUPPORTED_MEDIA_TYPE` | `Content-Type` que la ruta no acepta. |
| 500 | `INTERNAL_ERROR` | Error inesperado. El mensaje es genérico; el detalle solo va al log del servidor. |

Errores de dominio vigentes: 404 `PROFILE_NOT_FOUND`, 409 `PROFILE_ALREADY_EXISTS`, 403 `PROFILE_REQUIRED` (la acción exige tener perfil, por ejemplo publicar), 404 `PROVINCE_NOT_FOUND`, 400 `LOCALITY_NOT_FOUND` (una localidad inexistente enviada en un body), 404 `ADOPTION_NOT_FOUND` (no existe o fue dada de baja), 409 `ADOPTION_ADOPTED_NOT_DELETABLE` (se intentó eliminar una publicación adoptada), 403 `ADOPTION_NOT_OWNER` (la publicación es de otra persona) 404 `ADOPTION_PHOTO_NOT_FOUND`, 409 `ADOPTION_PHOTO_LIMIT_REACHED` (ya tiene 5 fotos), 409 `ADOPTION_PHOTO_CONFLICT` y 409 `PROFILE_PHOTO_CONFLICT` (subidas simultáneas), 404 `PROFILE_PHOTO_NOT_FOUND`, 400 `IMAGE_INVALID` (el contenido no es un JPEG, PNG o WebP válido, sin importar lo que declare el cliente), 413 `IMAGE_TOO_LARGE`, 503 `IMAGE_STORAGE_UNAVAILABLE` (S3 no disponible o sin configurar) 404 `PUBLICATION_NOT_FOUND` (al guardar una favorita que no existe, fue dada de baja o no es de adopción) , 403 `FAVORITE_OWN_PUBLICATION` (no se pueden guardar las publicaciones propias), 404 `CHAT_CONVERSATION_NOT_FOUND` (no existe o el usuario no participa), 403 `CHAT_OWN_PUBLICATION` (contactar por una publicación propia), 409 `CHAT_READ_ONLY` (escribir en un chat cuya publicación está adoptada o dada de baja) y 409 `CHAT_CONFLICT` (dos primeros mensajes simultáneos), 403 `REPORT_OWN_PUBLICATION` (reportar una publicación propia), 409 `REPORT_NOT_REPORTABLE` (reportar una publicación adoptada), 400 `REPORT_REASON_NOT_FOUND` (motivo inexistente) 409 `REPORT_ALREADY_EXISTS` (ya reportada por esa persona), 404 `REPORT_NOT_FOUND` (descartar un reporte inexistente), 409 `REPORT_NOT_PENDING` (descartar un reporte ya cerrado), 409 `MODERATION_NOT_ACTIVE` (eliminar por moderación una publicación ya dada de baja), 409 `MODERATION_ADOPTED_NOT_REMOVABLE` (eliminar por moderación una publicación adoptada) y 409 `MODERATION_NOT_REMOVED` (restaurar una publicación que no fue eliminada por moderación). `PUBLICATION_NOT_FOUND` también lo devuelven `POST /conversations` y `POST /reports`. Los recursos de dominio inexistentes responden 404 (`NotFoundException`); reglas de negocio incumplidas o referencias inválidas en el body responden 400 (`BadRequestException`); un choque con el estado actual, como un recurso que ya existe, responde 409 (`ConflictException`); una operación que la persona autenticada no puede hacer responde 403 (`ForbiddenException`); un contenido que supera los límites responde 413 (`PayloadTooLargeException`); un servicio externo caído responde 503 (`ServiceUnavailableException`). Al agregar un error nuevo, usar el prefijo del módulo y registrarlo acá.

Reglas globales: son públicas `/auth/**`, Swagger, las lecturas `GET /provinces` y `GET /provinces/**` (catálogo oficial sin datos personales), el catálogo `GET /adoptions`, el detalle `GET /adoptions/{id}` y los perfiles ajenos `GET /profiles/{id}` y `GET /profiles/{id}/adoptions` (el perfil propio, `/profile`, requiere token); `GET /adoptions/mine` requiere token (la regla está antes que la de `{id}`); `/favorites/**` y `/conversations/**` requieren token; `/admin/**` requiere token y rol de moderación (ver «Moderación»); `GET /ws` (handshake de WebSocket) es pública porque el navegador no manda headers ahí, y el JWT se valida en el frame STOMP `CONNECT` (`StompAuthInterceptor`) antes de poder suscribirse; cualquier otra ruta, u otro método sobre esas rutas, exige autenticación salvo cambio de configuración. El JWT de Adoptr lleva como `sub` el **id interno del usuario** (numérico) y, como principal, el filtro deja ese mismo `Long`; los servicios lo obtienen con `MembershipSupport`. Los JWT emitidos antes de este cambio (con el nombre como `sub`) dejan de ser válidos. No reenviar mensajes internos o credenciales en errores nuevos.

### Límite de confianza actual (bloqueo para producción)

`GoogleTokenValidator` comprueba firma y expiración del ID token, **no comprueba `iss` ni `aud`**; `AuthService` usa el `provider` declarado por el cliente para buscar/crear identidad, sin ligarlo al validador Google. La identidad externa no tiene unicidad compuesta explícita en `User`. Además, el secreto de firma JWT estuvo versionado como valor por defecto en `application.properties`. Ahora se exige `SECURITY_JWT_SECRET` externo, pero el valor anterior sigue en el historial: quien lo conozca podría firmar un Bearer si se reutiliza. **No considerar confiables el login ni las rutas protegidas para un despliegue mientras estos riesgos sigan presentes.** El rol de moderación depende del email del token, así que validar `aud` e `iss` es requisito antes de desplegar la administración. Antes de desplegar: externalizar y rotar el secreto (invalidar los JWT firmados con el anterior), validar issuer/audience/proveedor/tiempos y resolver unicidad/concurrencia con pruebas negativas y de integración. Esto describe riesgos del código; no afirma que exista un despliegue.

La respuesta actual de `/auth/oauth` incluye `UserDTO` con email e identificador externo del usuario que inicia sesión; revisar minimización y serialización antes de ampliar consumidores. Esto **no** demuestra exposición pública anónima.

**No existen endpoints HTTP** para users, solicitudes de adopción formales, perdidas o servicios. El contacto por una publicación se hace con el chat. `PublicationService.get(Long)` es un método Java interno, no `/publication/{id}`.

## Al evolucionar el contrato (propuesta, no implementada)

Para cada nueva ruta acordar: público vs privado, ownership, JSON/DTO, validaciones, códigos HTTP y error estable, paginación/filtros, compatibilidad con el frontend y tests de contrato. No exponer `UserDTO` completo por defecto: el responsable de una publicación se expone solo como `owner` (nombre para mostrar y tipo de perfil). Documentar la decisión aquí antes de darla por existente.
