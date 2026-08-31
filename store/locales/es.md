# Español — Play (es-ES + es-419) + App Store (es-ES, es-MX)

Same pipeline as the EN files; `copy/build.py` parses every fence below,
applies the Apple deltas to the Play body to produce the Apple body, and runs
the gates. Headings state the limit; `build.py` prints the live counts. The
copy is written to read naturally on both sides of the Atlantic (no
`vosotros`, community loanwords kept), so one text can serve es-ES and
es-419/es-MX until the two are worth splitting.

## Data this file stands on (extracted 2026-08-30)

- **Live incumbent (Play, hl=es):** localized title
  `RustHub: Compañero Rust Mobile` over a full Spanish description. The gates
  cut from that body: «nunca te pierdas un wipe», «¡No vuelvas a perder la
  oportunidad perfecta», «el compañero móvil definitivo», «100% sin
  anuncios», «Notificaciones push instantáneas», «domina», the console claim
  («jugadores de PC y Consola») and all emoji.
- **App Store (country=es):** companion competitors are EN-named (`Rust Raid
  Tool`, `Rust Raid Toolkit`, `Help for Rust`) — no localized rival occupies
  Spanish feature terms.
- **App vocabulary (moko es):** «Servidores», «Monumentos», «Favoritos»,
  «Notificaciones». The community keeps `wipe`, `raid`, `loot`, `craftear` as
  loanwords — the live listing already used them and this one does too.

## Play title (limit 30)

```
RustHub: Compañero Rust Mobile
```

The localized incumbent stays — it carries the owner's top query
(`Rust Mobile`) plus `Compañero`, and it survived review.

## Play short description (limit 80)

```
Servidores Rust y wipes: mapas, objetos, monumentos, calculadora de raid.
```

## Play full description (limit 4000)

```text
RustHub es una aplicación compañera para el juego de supervivencia Rust en PC: un navegador de servidores con seguimiento de wipes, bases de objetos y monumentos, una calculadora de raid, un planificador de genes y un planificador de raids — todo junto, en tu teléfono.

Lo que RustHub no es: es una aplicación compañera y de seguimiento de servidores para quienes juegan Rust en PC. No es una versión móvil jugable del juego.

Aplicación no oficial

RustHub es una aplicación compañera independiente y no está afiliada, respaldada ni patrocinada por Facepunch Studios. Rust es una marca registrada de Facepunch Studios. La información de servidores, objetos y monumentos se recopila de fuentes públicas y del propio juego, y puede ir por detrás de una actualización.

Encuentra un servidor que valga tu wipe

Busca servidores de Rust con filtros por región, país, tipo de mapa, dificultad (vanilla, softcore, hardcore, primitive), calendario de wipes, límite de grupo, oficial o de comunidad, con mods o sin ellos — y ordena por último o próximo wipe para caer en un mapa fresco. La página del servidor muestra el mapa actual, los horarios de wipe, los jugadores conectados y los datos de conexión; la IP se copia o se comparte con tu equipo en un toque.

Alertas de wipe para los servidores que de verdad juegas

Sigue un servidor y RustHub te avisa antes de su próximo wipe, más un recordatorio antes del force wipe mensual. Seguir es un toque desde la lista y ya es la alerta: no hay un segundo interruptor. El calendario del servidor muestra lo que viene, wipes de mapa y de blueprints incluidos.

La base de objetos

Consulta un objeto en plena partida: estadísticas, costes de crafteo, de investigación y del árbol tecnológico, rendimiento de reciclaje, fuentes de loot, dónde encontrarlo y recetas de la mesa de mezclas. La base queda en caché en tu teléfono — la respuesta está ahí incluso sin cobertura.

Calculadora de raid

Abre una pared, puerta o cualquier pieza de construcción y mira qué hace falta para atravesarla: C4, cohetes, munición explosiva, satchels y más — para que los explosivos que farmeaste todo el wipe no acaben en la pared equivocada.

Monumentos, puzles y códigos de cámaras

Las páginas de monumentos cubren el loot, las rutas de puzles de tarjetas, los spawns de NPC y enemigos, los recicladores, minería y máquinas expendedoras, los códigos de cámaras CCTV y un plano del monumento — allí donde el monumento los tiene. Lee la incursión antes de comprometerte con ella.

El planificador de genes

Escribe las cadenas de genes de tus jardineras (G, Y, H, W, X) y RustHub calcula qué clones cruzar hacia tu objetivo — crecimiento, cosecha o una mezcla equilibrada — con las probabilidades a la vista antes de gastar semillas en un mal ciclo.

Planifica el raid, no solo la pelea

Programa un raid y una alarma sonará en tu teléfono a la hora que fijes. Añade objetivos por su SteamID y consulta cuándo estuvieron en línea. Tres raids programados son gratis; RustHub Pro quita el límite y añade recordatorios de inicio de raid más alertas cuando un objetivo seguido se conecta o se desconecta.

RustHub Pro

Gratis tienes el navegador de servidores, las alertas de wipe, las bases de objetos y monumentos, la calculadora de raid, el planificador de genes y tres raids programados — con anuncios, que puedes apagar un día entero viendo un breve vídeo con recompensa.

Pro quita todos los anuncios y desbloquea las herramientas de raid: raids ilimitados, un aviso al arrancar el raid y alertas de presencia de los jugadores seguidos. Seguir servidores y la cuenta atrás del force wipe seguirán siendo gratis. Mensual, anual o una compra única de por vida.

Ocho idiomas

Inglés, alemán, español, francés, polaco, portugués, ruso y ucraniano.

No hace falta registrarse para consultar. Una cuenta gratuita sincroniza favoritos, notificaciones y raids entre dispositivos, y puedes borrarla en cualquier momento desde la aplicación.
```

## What's New (limit 500)

```text
La ficha pasó por la misma revisión de honestidad que la aplicación: aquí solo está lo que de verdad hay dentro. Navegador de servidores con seguimiento de wipes, alertas de wipe en favoritos, bases de objetos y monumentos, calculadora de raid, planificador de genes y planificador de raids. Lista completa de cambios: rusthub.me/changelog
```

## Apple name (limit 30)

```
RustHub: Compañero Rust Mobile
```

## Apple subtitle (limit 30)

```
Alertas de wipe y raids
```

## Apple keywords (limit 100 bytes)

```
servidor,mapa,objetos,monumento,craft,reciclaje,genes,granja,loot,puzle,chatarra,calculadora
```

Composes `servidor rust`, `mapa rust`, `calculadora de raids` (subtitle),
`chatarra` (scrap). Excluded: marks, `consola`, `skins`.

## Apple promotional text (limit 170)

```
Un wipe fresco es un comienzo limpio. Tus servidores favoritos, alertas de wipe, planes de raid y la base de objetos — a un toque cuando la cola por fin abre.
```

## Apple deltas

### Delta 1 — Play

```
todo junto, en tu teléfono.
```

### Delta 1 — Apple

```
todo junto, en tu iPhone y iPad.
```

### Delta 2 — Play

```
Programa un raid y una alarma sonará en tu teléfono a la hora que fijes.
```

### Delta 2 — Apple

```
Programa un raid y se creará un recordatorio en este dispositivo para la hora que fijes.
```

### Delta 3 — Play

```
Mensual, anual o una compra única de por vida.
```

### Delta 3 — Apple

```
Mensual, anual o una compra única de por vida — cobrada a través del App Store y restaurable desde él.
```

### Legal links

```
Condiciones de uso: https://rusthub.me/terms
Política de privacidad: https://rusthub.me/privacy
```
