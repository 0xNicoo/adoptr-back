# Dominio y alcance — backend

Vocabulario de trabajo para consensuar requisitos con el equipo. No confundir modelos técnicos (ver [arquitectura](../arquitectura/lineamientos.md)) con reglas de negocio aprobadas ni asumir avances de otras ramas.

## Conceptos de dominio

- **Usuario/perfil:** identidad y datos de quien usa la plataforma. Tipos de perfil decididos (ver abajo); por definir si hay verificaciones para refugios.
- **Responsable:** persona u organización que publica y gestiona consultas sobre una mascota; por definir si puede transferir titularidad o colaborar con otros usuarios.
- **Publicación de adopción:** anuncio de una mascota con ubicación, información y estado; por definir atributos obligatorios, imágenes, visibilidad y transiciones.
- **Persona interesada/solicitud:** quien expresa interés en adoptar; por definir identidad requerida, datos compartidos, canal de contacto y resolución de la solicitud.
- **Ubicación:** provincia/localidad para búsqueda y contacto; por definir la granularidad pública. Fuente de datos decidida (ver abajo).

### Decisión: catálogo de provincias y localidades (Dolores, 2026-11-05)

- **Fuente:** Servicio Georef (datos.gob.ar), elaborado con datos de IGN, BAHRA e INDEC. Se guarda una copia en el repositorio (`src/main/resources/data/georef/locations.json`, descargada el 2026-11-05) y el backend la importa al arrancar si la tabla de provincias está vacía. No se consulta Georef en tiempo de ejecución.
- **Licencia:** CC BY 4.0. **Toda interfaz que muestre provincias o localidades debe citar la fuente** como «Servicio Georef – argentina.gob.ar/georef» o con un enlace a ese sitio.
- **Alcance:** las 24 provincias y las localidades simples y componentes de localidades compuestas. Se descartan las «Entidad» (subdivisiones de otra localidad, que duplicaban nombres como Mar del Plata), salvo en CABA, que se ofrece por sus 48 barrios más «Ciudad de Buenos Aires». Total: 3.398 localidades.
- **Ids:** el código oficial de Georef como número; no cambia al reimportar.
- **Nombres repetidos:** hay pueblos distintos con el mismo nombre en una provincia (por ejemplo, cuatro San Pedro en Santiago del Estero). No se filtran: el nombre para mostrar agrega el departamento solo en esos casos («San Pedro (Choya)»).
- **Actualización:** una copia nueva no se aplica sola sobre una base ya cargada; actualizar el catálogo queda pendiente hasta tener migraciones.

### Decisión: perfil de persona u organización (Dolores, 2026-11-05)

- **Un perfil por usuario**, de una **persona** o de una **organización** (refugio, grupo de rescate u ONG). Los dos tipos pueden adoptar y publicar: no hay limitaciones por tipo, solo cambian los datos que se piden. 
- **Persona** (todo obligatorio): nombre, apellido, género (Femenino, Masculino o X), descripción y localidad.
- **Organización:** nombre de la organización, descripción y localidad obligatorios; Instagram, Facebook y sitio web opcionales. Las redes son texto libre (usuario, link o nombre de página); el sitio web debe empezar con `http://` o `https://`.
- **Para más adelante**, porque dependen de decisiones abiertas: teléfono/WhatsApp y email de contacto (según cómo se resuelva el contacto), dirección física del refugio, CUIT o personería (solo si se verifican organizaciones) y persona responsable.
- **Modelo:** herencia JPA `JOINED` (`PersonProfile`, `OrganizationProfile`), porque se espera que los datos de cada tipo crezcan bastante.
- **Cuándo se pide:** inmediatamente después del login, si el usuario no tiene perfil. Se puede postergar («Completar más tarde»), pero al intentar publicar, contactar o guardar una publicación se lo redirige al alta.

### Decisión: publicación de adopción (Dolores, 2026-11-07)

- **Acceso:** el catálogo y el detalle de una publicación son públicos, sin login. Publicar, editar, cambiar el estado y dar de baja requieren login. Guardar publicaciones también (ver «Favoritos / Guardadas»); contactar, en un módulo siguiente, también.
- **Perfil obligatorio para publicar:** el backend rechaza el alta sin perfil (403 `PROFILE_REQUIRED`), además de la redirección del front. La misma regla valdrá para contactar. Guardar no la exige (ver «Favoritos / Guardadas»).
- **Ficha** (todo obligatorio salvo el tamaño): nombre de la mascota (no un «título»), descripción, especie (perro o gato), sexo (macho, hembra o indeterminado), fecha de nacimiento estimada (mes y año), vacunado, desparasitado, castrado y localidad. La localidad se precarga con la del perfil pero se puede cambiar.
- **Tamaño:** solo para perros. Obligatorio para perros; no se carga para gatos.
- **Salud:** vacunado, desparasitado y castrado son **sí o no**. No existe la opción «no sé»: si no se sabe, se carga «no», por seguridad.
- **Edad:** se guarda la fecha de nacimiento estimada; la edad y la etapa de vida se calculan. Etapas: cachorro (menos de 1 año), adulto (de 1 a 7) y mayor (8 o más). La fecha no puede ser futura ni de hace más de 30 años.
- **Estados:** en adopción y adoptada. Toda publicación nace en adopción. Solo quien publicó cambia el estado, en los dos sentidos (para corregir un error o una adopción que no funcionó). Más adelante pueden sumarse pausada, reservada o borrador.
- **Catálogo y detalle:** el catálogo muestra solo las publicaciones en adopción, de la más nueva a la más vieja, y se puede filtrar por especie, sexo, tamaño, provincia, localidad y etapa de vida (los filtros se combinan). No hay filtros por salud ni por texto por ahora. El detalle de una adoptada sigue siendo público y muestra su estado, para que un link viejo compartido en redes diga «ya fue adoptada» y corte las consultas.
- **Edición:** se puede editar en cualquier estado. Quien publicó también puede editar desde el detalle: el detalle informa si quien mira es el dueño.
- **Baja:** lógica. La publicación desaparece del detalle y de «mis publicaciones», pero queda guardada. Solo se da de baja una publicación en adopción: una adoptada no se puede eliminar (Dolores, 2026-11-26). No hay forma de deshacerla desde la app.
- **Responsable visible:** nombre y apellido de la persona, o nombre de la organización, y el tipo de perfil. Nunca el email.
- **Para más adelante:** quién adoptó (depende del módulo de contacto), raza, color, compatibilidad con chicos y otros animales.

### Decisión: favoritos / Guardadas (Dolores, 2026-11-12)

- **Qué es:** una persona con sesión marca publicaciones con un corazón y las ve en «Guardadas», a la que se llega desde el menú del usuario. En el código y la API se llama `Favorite` / `/favorites`; en la interfaz, «Guardadas».
- **Acceso:** alcanza con la sesión; no hace falta tener perfil. Guardar es personal y no le muestra nada a nadie.
- **Qué se puede guardar:** hoy, publicaciones de adopción en cualquier estado. El modelo apunta a la publicación en general para sumar servicios más adelante. No se pueden guardar las publicaciones propias.
- **Listado:** de la guardada más reciente a la más vieja, con filtro «Todas / Perros / Gatos». Las adoptadas siguen apareciendo con su estado, en la misma lista: no hay una sección aparte. Las dadas de baja desaparecen. Las tarjetas no muestran cuándo se guardaron.
- **Quitar:** sacando el corazón, sin confirmación. En «Guardadas» la tarjeta desaparece y un aviso ofrece «Deshacer»; en el resto de las pantallas el corazón cambia sin aviso.

### Decisión: chat por publicación (kralsito, 2026-11-15)

- **Qué es:** desde el detalle de una publicación ajena, «Contactar» abre un chat con quien publicó **sobre esa publicación**. Hay una conversación por publicación y persona interesada: si el mismo usuario tiene otra publicación, contactarlo por ella abre otro chat; volver a contactar por la misma publicación sigue en el chat existente.
- **Acceso:** hace falta sesión y perfil para iniciar. No se puede contactar por una publicación propia. Solo los dos participantes ven la conversación.
- **Inicio:** la conversación se crea con el primer mensaje, para que no queden chats vacíos.
- **Roles y bandejas:** según quién mira, cada conversación es `OWNER` (la publicación es mía: me contactaron) o `INTERESTED` (contacté yo). El front filtra por ese rol; el rol no se guarda, se calcula.
- **Tiempo real desde el inicio:** los mensajes llegan al instante por WebSocket; se envían por HTTP.
- **Solo lectura:** si la publicación pasa a `ADOPTED` (o se da de baja), el chat se puede leer pero no se puede escribir ni iniciar uno nuevo. Si vuelve a `AVAILABLE`, el chat se reabre.
- **Leídos:** cada participante tiene su marca de lectura y ve cuántos mensajes sin leer tiene cada conversación.
- **Sin definir:** bloquear o reportar usuarios, moderación, adjuntar imágenes, editar o borrar mensajes, notificaciones fuera de la app (email, push) y cuánto tiempo se conservan los mensajes.

### Decisión: perfil propio y perfil de otras personas (Dolores, 2026-11-10; actualizada 2026-11-10)

- **Mi perfil:** quien inició sesión ve sus datos y todas sus publicaciones de adopción, en adopción y adoptadas, cada una con su estado. Puede filtrar para ver solo las que están en adopción. No se muestra la fecha de alta en Adoptr.
- **Perfil de otra persona:** público, sin iniciar sesión. Muestra todos los datos del perfil, incluidas la descripción y la localidad (reemplaza la decisión anterior, que las reservaba para usuarios con sesión), **salvo el género** de una persona, que no se expone. Lista todas sus publicaciones de adopción con su estado, con el mismo filtro «Todas / En adopción». Se llega desde el responsable en el detalle de una publicación. Si quien mira es el dueño, el front lo lleva a «Mi perfil».

### Decisión: imágenes de publicaciones y perfiles (kralsito, 2026-11-08)

- **Almacenamiento:** AWS S3, en un bucket público de lectura (se puede leer un archivo con su URL, pero no listar el bucket). Un bucket por entorno. En desarrollo local se usa una carpeta del proyecto, sin credenciales de AWS.
- **Referencia:** en la base se guarda la `key`, no la URL completa; la API devuelve la URL armada. Pasar a un CDN solo requiere cambiar una variable.
- **Subida:** a través del backend, no directa desde el navegador, para garantizar en el servidor que no lleguen a S3 los metadatos ni la ubicación GPS de las fotos de celular.
- **Formato:** se aceptan JPEG, PNG y WebP de hasta 5 MB y 40 megapíxeles. Siempre se guarda JPEG de hasta 1600 px por lado.
- **Publicaciones de adopción:** fotos opcionales, hasta 5. La primera es la portada. Formato **vertical 3:4** (Dolores, 2026-11-10): quien publica recorta y ubica cada foto en ese formato al elegirla; si igual llega otra proporción, el backend recorta al centro. Las tarjetas de los listados son apaisadas y muestran la franja central de la foto; el detalle la muestra entera. Las fotos subidas antes de esta regla quedan como estaban. La tabla cuelga de `Publication`, así que otros tipos (como `LOST`) pueden reutilizarla.
- **Perfiles:** una foto opcional, que se reemplaza al subir otra. Formato **cuadrado 1:1** (Dolores, 2026-11-16), porque se muestra en un círculo: si llega otra proporción, el backend recorta al centro. Las fotos subidas antes de esta regla quedan como estaban. La foto es pública (Dolores, 2026-11-16): se ve en el perfil, en «Lo publica» del detalle de una adopción (`owner.photoUrl`) y en el chat (`counterpart.photoUrl`). También se puede usar la foto de la cuenta de Google (Dolores, 2026-11-16): no viene elegida, la persona la elige; el backend la descarga y la guarda como cualquier otra foto de perfil, así no depende de Google ni se rompe si la cambia allá.
- **Baja lógica:** las fotos de una publicación dada de baja quedan guardadas junto con ella.
- **Sin definir:** reordenar fotos o elegir portada, y cuánto tiempo conservar las fotos de publicaciones dadas de baja.

### Decisión: reportes y moderación de publicaciones (Dolores, 2026-12-03)

- **Dónde:** la administración tiene su propio frontend (`adoptr-admin-front`) y usa este backend, con endpoints aparte bajo `/admin/**` (Dolores, 2026-12-21; reemplaza la idea de un backend propio de la administración). Los usuarios reportan desde Adoptr; quienes moderan revisan y actúan desde la administración.
- **Reportar:** con sesión, eligiendo un motivo de un catálogo propio de cada tipo de objeto (publicación, perfil), más un comentario opcional. No se puede reportar algo propio ni reportar dos veces lo mismo; la base lo garantiza con una restricción única por persona y objeto, no solo el código. El catálogo de motivos se carga al arrancar desde un archivo del repositorio, como el de ubicaciones: se agregan los motivos que falten y no se modifican ni borran los existentes (Dolores, 2026-12-21; reemplaza «con migraciones» hasta que haya migraciones).
- **Solo se reportan publicaciones en adopción** (Dolores, 2026-12-21). Si una publicación reportada pasa a adoptada, sus reportes pendientes se ven en la administración y se pueden descartar, pero no se puede eliminar.
- **Primera etapa:** solo publicaciones. Los reportes de perfiles, el umbral y el aviso al autor quedan para después (Dolores, 2026-12-21).
- **Privacidad:** la identidad de quien reporta no se le muestra al autor y solo se expone en la administración lo necesario para moderar.
- **Rol:** solo usuarios con rol de moderación acceden a la administración y a sus datos. El permiso lo verifica el backend en cada operación, no la interfaz. Es moderador quien tiene su email en la variable `MODERATOR_EMAILS` del servidor (Dolores, 2026-12-21).
- **Ciclo de vida del reporte:** pendiente, resuelto o descartado, con quién y cuándo lo cerró. Al eliminar una publicación por moderación, sus reportes pendientes quedan resueltos.
- **Eliminación por moderación:** es distinta de la baja que hace el dueño y queda registrado quién la hizo, cuándo y por qué. Es **reversible**: quien modera puede restaurar la publicación. Una publicación **adoptada no se puede eliminar** por moderación, igual que en la baja del dueño.
- **Aviso al autor:** se le avisa cuando se elimina su publicación. No hay apelación por ahora.
- **Umbral:** a partir de cierta cantidad de reportes la publicación se trata automáticamente (por ejemplo, se oculta hasta que alguien la revise).
- **Sin definir:**
  - El texto del aviso al autor y por qué canal llega: hoy no hay notificaciones en la app ni fuera de ella.
  - El valor del umbral y qué pasa al alcanzarlo: ¿se oculta o solo se prioriza en la administración? ¿Cuentan los reportes descartados?
  - Qué ve el autor de una publicación eliminada por moderación: ¿desaparece de «mis publicaciones», como la baja propia, o aparece marcada?
  - Si al restaurar se avisa al autor y si los reportes resueltos se reabren.
  - Cómo cerrar el hueco de una publicación reportada que su autor marca como adoptada: así queda fuera del alcance de la moderación.
  - Reportes de perfiles: qué acción se toma sobre un perfil reportado.

`LOST` y `SERVICE` son otras categorías contempladas por el modelo de publicaciones, pero su alcance respecto del MVP debe definirse explícitamente.

## Estado observado del código (no requisitos aprobados)

| Pieza | Lo que existe | Lo que **no** se puede inferir |
| --- | --- | --- |
| Identidad | `User` guarda proveedor, ID externo, email, nombre y la URL de la foto de Google (`googlePhotoUrl`, se actualiza en cada login); `POST /auth/oauth` busca o crea el usuario y emite JWT. `GET /user/google-photo` devuelve esa foto. | Google como única opción futura, cuentas verificadas, vinculación de cuentas o autorización para publicar. La validación de identidad actual tiene riesgos; ver [API](../arquitectura/api.md). |
| Perfil y ubicación | `Profile` (abstracta, herencia `JOINED` en `PersonProfile` y `OrganizationProfile`) se relaciona 1:1 con `User` (único por usuario) y N:1 con `Locality`; `Locality` pertenece a `Province`. `POST /profile` crea el perfil, `PUT /profile` lo edita y `GET /profile` lo devuelve. El tipo de perfil (persona u organización) no se puede cambiar después del alta (Dolores, 2026-11-16); `GET /profiles/{id}` y `GET /profiles/{id}/adoptions` muestran públicamente cualquier perfil (sin el género) y sus publicaciones. Provincias y localidades se importan de Georef al arrancar y se consultan con `GET /provinces` y `GET /provinces/{id}/localities?q=`. El enum `Gender` (`FEMALE`, `MALE`, `X`) pertenece al **perfil de persona**, no a la mascota. | Cambiar el tipo de perfil ni verificación de organizaciones. |
| Publicación | Entidad abstracta `Publication` (herencia JPA `JOINED`) con tipo `ADOPTION`, `LOST` o `SERVICE`, descripción, autor obligatorio, localidad opcional y fechas de alta, modificación y baja lógica. Su único subtipo es `AdoptionPublication`. `PublicationPhoto` guarda la referencia a sus fotos en S3. | Publicaciones de perdidas o servicios. |
| Adopción | `AdoptionPublication` con la ficha y el estado. `POST /adoptions`, `GET /adoptions` (catálogo público con filtros), `GET /adoptions/{id}` (público, con `viewerIsOwner`), `PUT`, `PATCH /{id}/status`, `DELETE` (baja lógica) y `GET /adoptions/mine` (filtrable por estado), con permisos por dueño y perfil obligatorio para publicar. `POST` y `DELETE /adoptions/{id}/photos` gestionan las fotos. | Solicitud o contacto, registro de quién adoptó, ni filtros por salud o texto. |
| Favoritos | `Favorite` une un usuario con una `Publication` (única por par, con fecha). `GET /favorites/adoptions` (filtrable por especie), `GET /favorites/ids`, `PUT` y `DELETE /favorites/{publicationId}`, todo con sesión; hoy solo acepta publicaciones de adopción ajenas. | Favoritos de servicios o perdidas, ni avisos cuando una favorita cambia de estado. |
| Chat | `Conversation` une una `Publication`, su dueño y una persona interesada (única por publicación e interesado), con la marca de lectura de cada uno; `ChatMessage` guarda los mensajes. `POST /conversations` (inicia con el primer mensaje), `GET /conversations` (filtrable por rol y publicación), `GET /conversations/{id}`, `GET` y `POST /conversations/{id}/messages` y `PUT /conversations/{id}/read`, todo con sesión. Tiempo real por WebSocket/STOMP en `/ws`. Solo lectura si la adopción está `ADOPTED` o dada de baja. | Bloqueos, reportes, moderación, adjuntos, notificaciones fuera de la app ni registro de quién adoptó. |
| Reportes | `Report` une una `Publication`, quien reporta y un `ReportReason` (catálogo cargado al arrancar), con estado `PENDING`/`RESOLVED`/`DISMISSED`; único por persona y publicación. `GET /reports/reasons` y `POST /reports`, con sesión; solo publicaciones de adopción ajenas en adopción. | Reportes de perfiles, umbral ni aviso al autor. |
| Moderación | Rol calculado en cada request: es moderador quien tiene su email en `MODERATOR_EMAILS`. `GET /admin/me`, `GET /admin/reported-publications` (pendientes o eliminadas), `GET /admin/publications/{id}`, `POST` y `DELETE /admin/publications/{id}/removal` (eliminar y restaurar) y `POST /admin/reports/{id}/dismissal`. La eliminación pone `deletedAt` y `moderationRemovedAt`, resuelve los reportes pendientes y queda en `ModerationAction`. | Aviso al autor, umbral, qué ve el autor de una publicación eliminada (hoy desaparece como una baja propia) ni moderación de perfiles. |

Fuentes de este inventario: `src/main/java/com/adoptr/adoptr/{user,profile,location,publication,adoption,favorite}/model/`, `auth/service/AuthService.java`, `profile/controller/ProfileController.java`, `adoption/controller/AdoptionController.java`, `favorite/controller/FavoriteController.java`, `chat/controller/ConversationController.java`, `report/controller/ReportController.java`, `moderation/controller/AdminController.java` y [contrato HTTP observado](../arquitectura/api.md). Revisarlo al cambiar código: un enum, DTO o asociación JPA no aprueba una regla de negocio.

## Recorrido de producto a definir con el equipo

Como hipótesis para un MVP (no contrato aprobado): una persona responsable publica una mascota; visitantes la descubren y consultan; alguien interesado inicia una solicitud; la persona responsable responde y se registra un resultado. Antes de construirlo, cerrar estas preguntas:

1. ¿Requiere verificación publicar como organización? (Resuelto: publican personas y organizaciones con perfil, y el catálogo es público; ver la decisión de publicación de adopción.)
2. ¿Qué fotos son obligatorias? ¿Quién almacena las imágenes y por cuánto tiempo? (Resuelto: atributos de la ficha y datos visibles del responsable.)
3. ¿Cómo se evita recibir solicitudes de una publicación adoptada? (Resuelto: estados en adopción y adoptada, que cambia solo quien publicó.)
4. ¿Qué es una solicitud de adopción: formulario, contacto externo o conversación? ¿Quién la ve, cómo se notifica, se modera y se cierra? (Resuelto en parte: el contacto es un chat por publicación; ver la decisión de chat. Faltan moderación, notificaciones fuera de la app y si se registra un resultado.)
5. ¿Qué ubicación mostrar y con qué precisión? ¿Qué políticas aplican a animales perdidos y servicios si se incorporan al alcance?

## Decisiones que habilitan implementación (pendientes)

- **Identidad y acceso:** acordar proveedores admitidos, uso de email verificado, duplicados/vinculación de cuentas y si la lectura del catálogo será anónima. La configuración actual exige JWT para toda ruta futura excepto `/auth/**`, Swagger y la lectura de provincias y localidades (pública por decisión de Dolores, 2026-11-07, para que visitantes anónimos puedan filtrar por ubicación): habilitar catálogo público requeriría cambiarla y probarlo; no basta con dibujar una pantalla pública.
- **Perfil y datos personales:** acordar cuándo se exige completar perfil, qué campos son necesarios, quién los puede consultar y si la localidad del perfil difiere de la de la publicación. Decidir fuente/actualización de provincias y localidades y precisión de la ubicación mostrada; no copiar datos de contacto al DTO público por comodidad.
- **Publicación y titularidad:** decidir datos de mascota, imágenes (almacenamiento, consentimiento y retención), quién puede crear/editar/cerrar y qué estados/transiciones existen. La relación `Publication.author` no verifica permisos por sí sola. Definir qué pasa con consultas pendientes al cerrar o adoptar.
- **Interés y resolución:** decidir si la interacción es formulario, contacto externo o mensajería; quién ve qué datos, notificaciones, moderación, consentimiento, retención y resultado. No crear estados ni endpoints de solicitud antes de acordarlo.
- **Otras categorías:** decidir explícitamente si `LOST` y `SERVICE` se implementan en el MVP o después; que aparezcan en `PublicationType` no significa que haya flujos disponibles.

Registrar cada acuerdo con **decisión, responsable/fecha, alcance, casos límite, datos visibles y criterio de aceptación**; hasta entonces mantenerlo como pregunta, no como contrato. Antes de declarar funcional un recorrido exigir endpoint y persistencia reales, permisos por dueño, validaciones, DTO público mínimo, errores y pruebas de éxito/rechazo/transición/privacidad, más UI integrada con estados. Hoy solo hay prueba de carga de contexto en backend. Referencias: [arquitectura](../arquitectura/lineamientos.md), [contrato API](../arquitectura/api.md) y [flujos frontend](../../../adoptr-front/docs/producto/flujos-producto.md).
