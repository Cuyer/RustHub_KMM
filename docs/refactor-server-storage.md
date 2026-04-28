# Plan: Uproszczenie tabeli `serverEntity` + spójna strategia szyfrowania

> Status: **do akceptacji** • Autor: analiza Cowork • Data: 2026-04-28
>
> Dotyczy: `shared/src/commonMain/sqldelight/database/RusthubDB.sq`,
> `DatabaseDriverFactory.{android,ios}.kt`, `DatabasePassphraseProvider.{android,ios}.kt`,
> `EntityMappers.kt`, `ServerDataSourceImpl.kt`, mapper sieciowy serwerów.

---

## 1. Co dziś jest nie tak

### 1.1 Tabela `serverEntity` to "wielki obiekt" w SQL

`serverEntity` ma **39 kolumn**, w tym **7 enumów** wymagających `EnumColumnAdapter`
(Maps, Flag, Region, Difficulty, WipeSchedule, WipeType, ServerStatus). Każde nowe
pole wymaga zmian w 6–7 miejscach: `.sq`, oba `DatabaseDriverFactory` (Android +
iOS), `EntityMappers.toServerInfo()`, `ServerDataSourceImpl.upsertServers(...)`,
DTO sieciowe + mapper, domain model. Upsert ma ponad 36 parametrów nazwanych —
łatwo o pomyłkę i bardzo trudno go reviewować.

### 1.2 99% kolumn nie jest używane przez bazę

Sprawdziłem wszystkie zapytania w `RusthubDB.sq`. Filtrowanie listy serwerów
**nie odbywa się po kolumnach** `serverEntity` — odbywa się serwerowo, a klient
trzyma tylko mapę "cache_key → posortowana lista server_id" w
`serverResultEntity`. Reszta kolumn `serverEntity` nigdy nie pojawia się w
`WHERE` ani `ORDER BY`. W praktyce po stronie SQL używane są tylko:

- `id` (PK, JOIN, lookup po szczegółach)
- `favourite`, `subscribed` (flagi z API, nie w WHERE list)
- `name` (jest w SELECT, ale nie w żadnym WHERE/ORDER BY)

Innymi słowy: cała reszta to **dane przeznaczone tylko do odczytu i wyświetlenia**
— idealny kandydat na blob JSON. Komentarz w schema sam to potwierdza:
*"Previously this table carried indexes on name, favourite, subscribed, ranking,
player_count, server_flag and region. None of them were referenced by any query
in this schema (filtering happens server-side)."*

### 1.3 Szyfrowanie jest niespójne między platformami

| Platforma | Driver | Szyfrowanie? |
|---|---|---|
| Android | `AndroidSqliteDriver` + `SupportOpenHelperFactory` (SQLCipher) | TAK (z fallbackiem do nieszyfrowanej dla x86) |
| iOS | `NativeSqliteDriver` | **NIE** |

`DatabasePassphraseProvider.ios.kt` zwraca pusty string. Realnie aplikacja na
iOS przechowuje wszystko (w tym tokeny w `userEntity` i prywatne raidy w
`raidEntity`) **w jawnym SQLite**.

### 1.4 Co naprawdę powinno być szyfrowane

Lista serwerów to dane **publiczne** — szyfrowanie jej nie daje wartości
bezpieczeństwa, a kosztuje wydajnością i kosztem zależności. Naprawdę wrażliwe są:

- `userEntity.access_token`, `refresh_token`, `obfuscated_id`, `email`
- `raidEntity` (prywatne plany graczy)
- (opcjonalnie) `favouriteSyncEntity`, `subscriptionSyncEntity`,
  `searchQueryEntity` — preferencje użytkownika

---

## 2. Propozycja zmian

### 2.1 Slim `serverEntity` (rekomendacja: wariant B, hybryda)

Przedstawiam dwa warianty — proszę wybrać.

#### Wariant A — minimalny, jeden blob

```sql
CREATE TABLE serverEntity (
    id          INTEGER NOT NULL PRIMARY KEY,
    favourite   INTEGER NOT NULL DEFAULT 0,
    subscribed  INTEGER NOT NULL DEFAULT 0,
    cached_at   INTEGER NOT NULL,            -- epoch ms, do invalidation
    payload     TEXT    NOT NULL             -- JSON całego ServerInfo
);
```

Plusy: 5 kolumn zamiast 39, koniec z 7 enumami w adapterze, dodanie nowego pola
serwera = zmiana wyłącznie w `ServerInfo` + `@Serializable`. Upsert ma 5
parametrów. Migracja schematu jest jednorazowa.

Minusy: każdy render wiersza listy = `Json.decodeFromString<ServerInfo>(payload)`
. Dla ~200 wierszy w pamięci (`maxSize = PAGE_SIZE * 8`) jest to bezpieczne (rząd
1–3 ms na całą stronę), ale wciąż jest to praca per scroll.

#### Wariant B — hybryda (rekomendowany)

```sql
CREATE TABLE serverEntity (
    -- klucze i flagi modyfikowane per-id
    id              INTEGER NOT NULL PRIMARY KEY,
    favourite       INTEGER NOT NULL DEFAULT 0,
    subscribed      INTEGER NOT NULL DEFAULT 0,
    cached_at       INTEGER NOT NULL,

    -- "kolumny listy" — to, co naprawdę widać na karcie listy
    name            TEXT    NOT NULL,
    server_ip       TEXT,
    server_status   TEXT    AS ServerStatusEntity,    -- on/off badge
    server_flag     TEXT    AS FlagEntity,            -- ikonka flagi w wierszu

    -- wszystko inne (description, mapImage, headerImage, decay, upkeep,
    -- blueprints, kits, rates, seed, mapSize, monuments, averageFps, pve,
    -- website, isPremium, mapUrl, region, maxGroup, nextWipe, nextMapWipe,
    -- difficulty, wipeSchedule, wipeType, isOfficial, modded, ranking,
    -- cycle, playerCount, capacity, mapName, wipe) jako jeden blob
    list_payload    TEXT    NOT NULL,    -- pola dla ServerListItemUi (małe)
    detail_payload  TEXT                 -- pola tylko dla detail screen, lazy
);
```

Plusy:
- 9 kolumn zamiast 39, ale nadal mam:
  - twardo typowane `favourite/subscribed` przepisywane przy upsercie z API,
  - `name` (gdyby kiedyś przyszło lokalne sortowanie/`LIKE`),
  - flagę i status do szybkiego renderingu listy bez deserializacji JSON,
- `detail_payload` może być `NULL` dopóki użytkownik nie wejdzie w detal
  (oszczędza pamięć/IO przy paged loading),
- spada liczba enum-adapterów z 7 do 2 (Flag + ServerStatus),
- upsert: 9 parametrów, czytelny.

Minusy: nadal trzeba zmapować `list_payload` na `ServerListItemUi` — ale to ma
ciasno zdefiniowany kontrakt (`ServerListItemUi` ma 7 pól), więc DTO listy
będzie krótkie.

#### Co z `filtersEntity`?

`filtersEntity` przechowuje **stan ekranu** (wybrane filtry) — tu blob JSON jest
jeszcze sensowniejszy. Cały rekord jest niezmiennie czytany "po `id`" i nigdy
nie jest filtrowany. Propozycja:

```sql
CREATE TABLE filtersEntity (
    id      TEXT NOT NULL PRIMARY KEY,
    payload TEXT NOT NULL    -- JSON ServerQuery
);
```

To samo: 13 kolumn → 2.

### 2.2 Strategia szyfrowania (rekomendacja: wariant 2)

#### Wariant 1 — pełne szyfrowanie bazy na obu platformach

Dodać SQLCipher na iOS:
- `co.touchlab.sqliter:sqliter-driver-cipher` (SQLite ze SQLCipher dla
  Native), wymaga przepięcia driver iOS z `NativeSqliteDriver` na wariant z
  `DatabaseConfiguration.Encryption(key)`.
- Klucz: 32-bajtowy losowy passphrase trzymany w iOS Keychain (analogicznie do
  Android Keystore + DataStore na Androidzie).
- Implementacja `DatabasePassphraseProvider.ios.kt` przez Keychain (np. lib
  `multiplatform-settings` z wariantem `KeychainSettings`).

Plusy: parytet platform, "wszystko-szyfrowane".
Minusy: dodatkowy ciężar (CPU, rozmiar pliku, czas startu), szyfrujemy też
publiczne dane serwerów. SQLCipher na iOS dokłada zewnętrzną zależność
natywną i zwykle wymusza wyłączenie część optymalizacji (FTS, niektóre PRAGMA).

#### Wariant 2 — szyfrowanie selektywne (rekomendowane)

Trzymamy bazę **bez SQLCipher** (i wyłączamy go też po stronie Androida —
upraszcza build, eliminuje fallback dla x86), za to:

- **Tokeny** (`userEntity.access_token`, `refresh_token`, `obfuscated_id`,
  `email`) wynosimy z bazy do bezpiecznego storage:
  - Android: `EncryptedSharedPreferences` lub szyfrowane DataStore (już macie
    `androidx.security.crypto` i własny `PassphraseSerializer` używający
    AES/GCM + Android Keystore — gotowy wzorzec).
  - iOS: Keychain (np. via `multiplatform-settings` `KeychainSettings`).
- **Raidy** (`raidEntity`) — pole-po-polu szyfrowanie kolumn `name`,
  `description`, `steamIds` przy zapisie/odczycie (custom ColumnAdapter
  korzystający z klucza w bezpiecznym storage). Albo cały rekord jako jeden
  zaszyfrowany blob.
- **Lista serwerów / filtry / search history** — bez szyfrowania; to dane
  publiczne, niewrażliwe.

Plusy: zero kosztu wydajnościowego dla list, jedna spójna ścieżka tokenów na
obu platformach, mniejszy build, brak SQLCipher w ogóle (-1 zależność natywna,
-1 ABI fallback).
Minusy: trzeba napisać migrację „wyciągnij tokeny z DB do Keychain/DataStore".

#### Wariant 3 — Room KMP (eksperymentalny)

Ostatnie wersje AndroidX Room (2.7+) działają w KMP z `BundledSQLiteDriver`
(jednolite SQLite na Android/iOS/JVM). Daje:
- jeden driver, jeden zestaw adapterów, brak `expect/actual` na driver,
- KSP generuje DAO zamiast `.sq`,
- natywne wsparcie dla `@TypeConverter` (nasze enumy → 0 boilerplate).

Ale: szyfrowanie out-of-the-box **nie** jest wspierane — można podpiąć własny
`SQLiteDriver`, lecz jest to ścieżka pionierska. Migracja całego schematu i
zapytań do Room to duża zmiana (~tygodnie pracy). **Nie rekomenduję teraz**;
warto zostawić jako temat na osobną decyzję.

### 2.3 Podsumowanie rekomendacji

> **Wariant B (hybryda) + Wariant 2 (szyfrowanie selektywne).**
> Zostajemy przy SQLDelight, drasycznie chudniemy `serverEntity` i
> `filtersEntity`, a szyfrowanie kierujemy tylko tam, gdzie ma sens — do
> tokenów i raidów — w platformowo-natywnych skarbcach.

---

## 3. Plan wdrożenia

Etapy są rozłączne; każdy można merdżować osobno.

### Etap 1 — Slim `serverEntity` (Wariant B)

1. Dodać do `domain/model` dwa nowe `@Serializable` rekordy:
   `ServerListPayload` (pola listy) i `ServerDetailPayload` (reszta).
   `ServerInfo` zostaje jako "view model" składający oba.
2. Nowy `RusthubDB.sq` z 9-kolumnową `serverEntity`. Schema bump.
3. Napisać migrację SQLDelight `1.sqm` *lub* (prościej i bezpieczniej dla
   cache) wymusić `clearServers()` + ponowny sync z backendu — to nie są
   krytyczne dane lokalne, paging i tak je odtworzy.
4. Przepisać `ServerDataSourceImpl.upsertServers()` na 9 parametrów.
5. Przepisać `EntityMappers.toServerInfo()` (i nową `toServerListItem()`
   bezpośrednio z `list_payload` bez ładowania `detail_payload`).
6. `getServerById` ładuje oba bloby; paged query — tylko `list_payload`.
7. Usunąć z `DatabaseDriverFactory.{android,ios}` 5 zbędnych
   `EnumColumnAdapter` dla serverEntity (zostają Flag + ServerStatus).

**Zysk netto:** ~25 linii w `.sq`, ~30 linii w upsert, 5 mniej adapterów,
gigantyczny zysk czytelności.

### Etap 2 — Slim `filtersEntity`

Analogicznie: 13 kolumn → 2 (`id`, `payload`). Wszystkie 7 enum-adapterów
`FiltersEntity.Adapter` znika.

### Etap 3 — Tokeny do bezpiecznego storage

1. Wprowadzić `expect class SecureTokenStorage { suspend fun saveTokens(...)
   ; suspend fun loadTokens(): Tokens? ; suspend fun clear() }`.
2. Android impl: szyfrowane DataStore (wzór z `DatabasePassphraseProvider.android.kt`).
3. iOS impl: Keychain (`multiplatform-settings:KeychainSettings` lub własny
   wrapper na `SecItemAdd/Copy/Delete`).
4. Migracja: przy starcie aplikacji, jeśli `userEntity.access_token != null`,
   przepisać do `SecureTokenStorage` i wyzerować kolumny w bazie. Po jednym
   release wycinamy kolumny z `userEntity`.
5. Cały kod `AuthRepositoryImpl` używa `SecureTokenStorage` zamiast bazy.

### Etap 4 — Wyłączenie SQLCipher na Androidzie (opcjonalne)

Jeśli wybierzesz Wariant 2 szyfrowania:
- usunąć `libs.sqlcipher.android`,
- usunąć `useEncryptedDb`/`isSqlCipherSupportedAbi`/`SupportOpenHelperFactory`
  z `DatabaseDriverFactory.android.kt`,
- usunąć `DatabasePassphraseProvider.android.kt` (lub zachować jako
  `SecureTokenStorage` impl — recykling kodu),
- migracja: pierwsze otwarcie nowej wersji robi
  `context.deleteDatabase("RustHubDatabase.db")` żeby wymusić odtworzenie z
  jawnego pliku (już dziś jest fallback `catch (SQLiteException)`).

### Etap 5 — Szyfrowanie raidów (opcjonalne)

Nowy `EncryptedStringColumnAdapter` używający klucza z `SecureTokenStorage`.
Podpięty pod `raidEntity.name/description/steamIds`. Wpływ na wydajność
znikomy — raidów jest mało.

---

## 4. Ryzyka i otwarte pytania

1. **Inwalidacja cache po zmianie schematu.** Najbezpieczniej: bump wersji DB +
   `DROP serverEntity` w migracji + ponowny sync z API. Czy są scenariusze
   offline-first dla listy serwerów, których nie wolno utracić? (Z kodu wynika,
   że nie — `serverResultEntity` i `serverQueryCacheEntity` zarządzają TTL.)
2. **Czy chcemy zachować `name` jako prawdziwą kolumnę?** Jeśli kiedyś
   wprowadzimy lokalne sortowanie/wyszukiwanie po nazwie — tak. Jeśli nigdy —
   można wsadzić w blob.
3. **Wariant szyfrowania.** Decyzja produktowa: czy *wszystkie* dane lokalne
   muszą być szyfrowane (np. wymóg compliance / Play Store data safety), czy
   wystarczy szyfrowanie wrażliwych pól?
4. **Room KMP.** Czy temat zostawiamy zamknięty, czy chcesz osobny dokument
   porównujący SQLDelight vs Room KMP w kontekście tego projektu?

---

## 5. Decyzje do podjęcia (zaznacz)

- [ ] **Schemat serwera:** Wariant A (1 blob) / **Wariant B (hybryda, rekom.)**
- [ ] **`filtersEntity`:** uprościć do `(id, payload)` — TAK / NIE
- [ ] **Szyfrowanie:** Wariant 1 (pełna baza) / **Wariant 2 (selektywne, rekom.)** / Wariant 3 (Room KMP)
- [ ] **Migracja danych lokalnych:** zachować (napisać `.sqm`) / wyczyścić i resyncować z API
- [ ] **Wyłączyć SQLCipher na Androidzie** (jeśli Wariant 2): TAK / NIE
- [ ] **Etapy do realizacji w pierwszym PR:** 1 / 1+2 / 1+2+3 / wszystkie

Po zaznaczeniu — wracamy z konkretnymi diffami pod każdy etap.
