# Polski — Play (pl-PL) + App Store (pl)

Same pipeline as the EN files; `copy/build.py` parses every fence below,
applies the Apple deltas to the Play body to produce the Apple body, and runs
the gates. Headings state the limit; `build.py` prints the live counts.

## Data this file stands on (extracted 2026-08-30)

- **Live incumbent (Play, hl=pl):** the TITLE is the English one
  (`RustHub: Rust Mobile Companion`) over a full Polish description — Polish
  is localized in body only. The gates cut from that body: «nigdy więcej nie
  przegap wipe'a», «Już nigdy nie przegapisz», «najlepszy mobilny towarzysz»,
  «100% bez reklam», «Błyskawiczne powiadomienia», «zdominuj», the console
  claim («graczy PC i konsol») and all emoji.
- **Play search `rust serwery` (hl=pl):** RustHub ranks #4 with the EN title;
  competitor `TC: Mapy i Raid do Rust` shows Polish feature words earning
  placement. Every other companion competitor is EN-titled — Polish players
  search a mix, with EN gaming terms (wipe, raid) intact.
- **App vocabulary (moko pl):** «Serwery», «Harmonogram wipe'ów», «Rajdy»,
  «Monumenty», «Przedmioty», «Ulubione» — the community keeps `wipe` and
  `raid` as loanwords, and so does this listing.

## Play title (limit 30)

```
RustHub: Rust Mobile Companion
```

The incumbent stays: it already ranks in Polish search, Polish gaming
vocabulary is anglophone at exactly this altitude, and the owner's demand data
(`Rust`, `Rust Mobile` as top queries) is Latin-script here. Polish-word
alternate if the mix ever needs testing: `RustHub: Serwery i Raidy Rust` (29).

## Play short description (limit 80)

```
Serwery Rust i wipe: mapy, przedmioty, monumenty, kalkulator raidów, geny.
```

## Play full description (limit 4000)

```text
RustHub to aplikacja-kompan do survivalowego Rusta na PC i konsolach: przeglądarka serwerów ze śledzeniem wipe'ów, bazy przedmiotów i monumentów, kalkulator raidów, planer elektryki, planer genów i planer raidów — wszystko razem, na Twoim telefonie.

Czym RustHub nie jest: to kompan i tracker serwerów dla osób grających w Rusta na PC lub konsoli. To nie jest mobilna wersja gry i nie da się w niego grać.

Nieoficjalna aplikacja

RustHub jest niezależną aplikacją pomocniczą i nie jest w żaden sposób powiązany z Facepunch Studios ani przez nie wspierany czy sponsorowany. Rust jest znakiem towarowym Facepunch Studios. Informacje o serwerach, przedmiotach i monumentach są zbierane z publicznych źródeł oraz samej gry i mogą nie nadążać za aktualizacją gry.

Znajdź serwer wart Twojego wipe'a

Szukaj serwerów Rust z filtrami regionu, kraju, typu mapy, poziomu trudności (vanilla, softcore, hardcore, primitive), harmonogramu wipe'ów, limitu grupy, official lub community, z modami lub bez — i sortuj po ostatnim albo następnym wipie, żeby wejść na świeżą mapę. Strona serwera pokazuje aktualną mapę, czasy wipe'ów, liczbę graczy i dane połączenia; IP skopiujesz lub podeślesz ekipie jednym tapnięciem.

Powiadomienia o wipe'ach Twoich serwerów

Zacznij obserwować serwer, a RustHub powiadomi Cię przed jego najbliższym wipe'em, plus przypomnienie przed comiesięcznym force wipe'em, który resetuje wszystkie serwery. Harmonogram na stronie serwera pokazuje, co nadchodzi, łącznie z wipe'ami mapy i blueprintów (BP).

Serwery Rust Console Edition

Przełącz przeglądarkę na konsole: oficjalne i community serwery z filtrami regionu, platformy (PlayStation, Xbox lub crossplay), limitu grupy i PvE, od ostatnio wipe'owanych. Obserwuj serwer, a RustHub powiadomi Cię, gdy wykryje wipe.

Baza przedmiotów

Sprawdź przedmiot w trakcie gry: statystyki, koszty craftingu, cenę badań i gałąź tech tree, zwrot z recyklingu, źródła lootu, gdzie go znaleźć oraz recepty mixing table. Baza jest cache'owana na telefonie — odpowiedź będzie nawet tam, gdzie nie ma zasięgu.

Kalkulator raidów

Otwórz ścianę, drzwi albo dowolny element budowli i zobacz, czym go przebić: C4, rakiety, amunicja wybuchowa, satchele i inne.

Monumenty, zagadki i kody kamer

Strony monumentów: loot, trasy zagadek z kartami dostępu, spawny NPC i przeciwników, recyklery, wydobycie i automaty, kody kamer CCTV oraz mapa monumentu — tam, gdzie monument je ma.

Planer elektryki bazy

Rozpisz obwody prądu, wody i industriala: panele słoneczne, baterie, zraszacze, conveyory i piece. Zasymuluj dzień i noc, żeby zobaczyć, co ma prąd i dokąd trafia każdy przedmiot, albo zacznij od gotowych obwodów, np. linii przetopu.

Planer genów

Wpisz ciągi genów ze swoich donic (G, Y, H, W, X), a RustHub wyliczy, które klony krzyżować pod Twój cel: wzrost, plon albo wariant zbalansowany — z szansami podanymi zanim zmarnujesz nasiona na nieudany cykl.

Zaplanuj raid, nie tylko walkę

Zaplanuj raid, a alarm zadzwoni na Twoim telefonie o ustawionej godzinie. Dodawaj cele po SteamID i sprawdzaj, kiedy były online. Trzy zaplanowane raidy są darmowe; RustHub Pro zdejmuje limit.

RustHub Pro

Za darmo: wszystko powyżej, z maksymalnie trzema zaplanowanymi raidami — z reklamami, które możesz wyłączać na dobę, oglądając krótką reklamę z nagrodą.

Pro usuwa reklamy i odblokowuje narzędzia do raidów: nielimitowane zaplanowane raidy, przypomnienie w chwili startu raidu oraz alerty, gdy śledzony gracz wchodzi do gry lub z niej wychodzi. Miesięcznie, rocznie albo jednorazowy zakup na zawsze.

Do przeglądania nie trzeba się rejestrować. Darmowe konto synchronizuje ulubione, powiadomienia i raidy między urządzeniami, a usuniesz je w każdej chwili z poziomu aplikacji.
```

## What's New (limit 500)

```text
• Lista serwerów otwiera się teraz na top 500, zaczynając od ostatniego wipe’a. Zmienisz to w filtrach.
• Licznik na przycisku filtrów uwzględnia też top 500.
• Nowy ekran powitalny z krótkim przeglądem aplikacji. Wejdziesz bez konta.
• Błędy mówią, co poszło nie tak, a logowanie można anulować.
• Naprawione: kilka flag serwerów rysowało się źle.
```

## Apple name (limit 30)

```
RustHub: Rust Mobile Companion
```

## Apple subtitle (limit 30)

```
Serwery, mapy, raidy i geny
```

Polish tokens with zero overlap against the (English) name.

## Apple keywords (limit 100 bytes)

```
wipe,kalkulator,przedmioty,monumenty,farma,loot,craft,recykling,alarm,mapa,serwer,tracker,konsola
```

`wipe` deliberately lives here, not the subtitle, so the subtitle stays a
readable Polish phrase; the union composes `rust wipe`, `kalkulator raidów`,
`serwery rust`, `mapa rust`.

## Apple promotional text (limit 170)

```
Świeży wipe to czysty start. Ulubione serwery, powiadomienia o wipe'ach, plany raidów i baza przedmiotów — jedno tapnięcie, gdy kolejka wreszcie puści.
```

## Apple deltas

### Delta 1 — Play

```
wszystko razem, na Twoim telefonie.
```

### Delta 1 — Apple

```
wszystko razem, na Twoim iPhonie i iPadzie.
```

### Delta 2 — Play

```
Zaplanuj raid, a alarm zadzwoni na Twoim telefonie o ustawionej godzinie.
```

### Delta 2 — Apple

```
Zaplanuj raid, a przypomnienie zostanie utworzone na tym urządzeniu na ustawioną godzinę.
```

### Delta 3 — Play

```
Miesięcznie, rocznie albo jednorazowy zakup na zawsze.
```

### Delta 3 — Apple

```
Miesięcznie, rocznie albo jednorazowy zakup na zawsze — płatność przez App Store i przywracanie z niego.
```

### Legal links

```
Warunki korzystania: https://rusthub.me/terms
Polityka prywatności: https://rusthub.me/privacy
```
