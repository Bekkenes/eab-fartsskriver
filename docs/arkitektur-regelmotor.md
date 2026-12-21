# Planlagt arkitektur for regelmotoren (steg 2)

Dette notatet beskriver regelmotoren. Første versjon er implementert i modulen `:regelmotor` (steg 2).
Se avsnittet «Status for v1» nederst for hva som er dekket, og hvilke forenklinger som er gjort.

## Mål

Regelmotoren tar inn en liste med registrerte aktiviteter og svarer på:

- Hvor lenge kan sjåføren kjøre før neste pause eller hvile?
- Hvor mye kjøretid er brukt i dag, denne uken og de to siste ukene?
- Når må døgnhvile og ukehvile starte, og hvor lang må den være?
- Hvilke brudd har skjedd (EU 561/2006 og FATS)?

Den må være korrekt, forutsigbar og godt testet, fordi sjåfører tar beslutninger ut fra den.

## Modul

En egen ren Kotlin/JVM-modul, `:regelmotor`, uten avhengighet til Android. Det gir:

- raske enhetstester som kjører uten emulator,
- mulighet for å gjenbruke motoren senere (for eksempel ved lesing av sjåførkort),
- et tydelig skille mellom regler og brukergrensesnitt.

Appen (`:app`) avhenger av `:regelmotor`, aldri omvendt.

## Datamodell (utkast)

```kotlin
enum class AktivitetType { KJORING, ARBEID, DISPONIBEL, HVILE }

data class Aktivitet(
    val type: AktivitetType,
    val start: Instant,
    val slutt: Instant?,           // null = pågår
    val merknad: String? = null,   // f.eks. artikkel 12-begrunnelse
    val ferge: Boolean = false,    // ferge/tog-unntak (art. 9)
)
```

Tid lagres som `Instant` (UTC). Visning i lokal tid skjer i appen. Dette unngår feil ved sommertid.

## Oppbygging

1. **Normalisering** – sorterer, slår sammen og validerer aktiviteter (ingen overlapp, ingen hull uten forklaring).
2. **Periodisering** – deler tidslinjen i kjøreperioder, arbeidsdøgn (24-timersperioder fra slutten av forrige døgnhvile) og uker (mandag 00:00 – søndag 24:00, som i forordningen).
3. **Regler** – hver regel er en egen, liten klasse med samme grensesnitt:

   ```kotlin
   interface Regel {
       val id: String          // f.eks. "EU561-art7"
       fun vurder(tidslinje: Tidslinje, naa: Instant): RegelResultat
   }
   ```

   `RegelResultat` inneholder status (OK / varsel / brudd), gjenstående tid og en kort forklaring som kan vises i appen.

4. **Sammendrag** – samler resultatene til det Oversikt-fanen trenger (neste pause, gjenstående kjøretid, brudd).

## Regler som skal dekkes (første runde)

**EU 561/2006**

- Art. 6: daglig kjøretid 9 t (10 t inntil to ganger per uke), ukentlig 56 t, 90 t over to uker.
- Art. 7: pause 45 min etter 4 t 30 min kjøring (kan deles 15 + 30).
- Art. 8: døgnhvile 11 t (redusert 9 t inntil tre ganger mellom ukehviler, delt 3 + 9), ukehvile 45 t (redusert 24 t med kompensasjon).
- Art. 9: avbrudd i hvile ved ferge/tog.
- Art. 12: avvik ved uforutsette hendelser, registrert som merknad.

**FATS (forskrift om arbeidstid for sjåfører)**

- Gjennomsnittlig ukentlig arbeidstid og maks 60 t i én uke.
- Pause ved mer enn 6 t sammenhengende arbeid.
- Nattarbeid: maks 10 t arbeid per 24 timer.

Nøyaktige tall og unntak verifiseres mot gjeldende regelverk (Lovdata og EUR-Lex) før implementering, og hver regel lenker til kilden i koden.

## Testing

- Enhetstester per regel med konstruerte tidslinjer (grensetilfeller: akkurat 4 t 30, delt pause i feil rekkefølge, sommertid, ukeskifte).
- Scenariotester med realistiske uker, gjerne fra en testsjåfør.
- Testene kjøres i GitHub Actions på hver pull request.

## Utenfor omfang i v1

- Lesing av sjåførkort eller fartsskriverfiler (.ddd).
- Synkronisering eller sky-lagring.

## Status for v1 (steg 2)

Regelverksversjonen står i `Regelverk.kt` (`Regelverk.VERSJON`, kilder og dato for kontroll) og kan vises i Regler-fanen.
Inngangen er `Regelmotor.vurder(aktiviteter, naa)`, som gir et `Sammendrag` med det Oversikt-fanen trenger, og
`Regelmotor.historikk(...)` for Logg-fanen.

| Regel | Klasse | Kilde |
|---|---|---|
| Pause etter 4 t 30 min (45 eller 15 + 30) | `PauseRegel` | EU 561/2006 art. 7 |
| Daglig kjøretid 9 t / 10 t to ganger i uken | `DagligKjoretidRegel` | art. 6 nr. 1 |
| Ukentlig 56 t og 90 t over to uker | `UkentligKjoretidRegel` | art. 6 nr. 2 og 3 |
| Døgnhvile 11 t, redusert 9 t (maks 3), delt 3 + 9 | `DognhvileRegel`, `Arbeidsdognberegning` | art. 8 nr. 2 og 4 |
| Ferge/tog-avbrudd i hvile | `Tidslinje.hvileblokker` | art. 9 |
| Ukehvile 45 t / 24 t, seks 24-timersperioder, kompensasjon | `UkehvileRegel` | art. 8 nr. 6 og 7 |
| To påfølgende uker: minst to ukehviler, minst én normal (ukehvile over to uker telles i én av dem) | `ToUkersregel` i `UkehvileRegel` | art. 8 nr. 6 og 9 |
| Merknad om uforutsette hendelser følger bruddet | `Regelmotor` | art. 12 |
| Pause etter 6 t arbeid, 30/45 min per dag | `ArbeidstidRegel` | FATS § 15 |
| Nattarbeid maks 10 t | `ArbeidstidRegel` | FATS § 12 og § 5 nr. 8 |
| Maks 60 t i uken, snitt 48 t (vises) | `ArbeidstidRegel` | FATS § 13 |

Alvorlighetsgrad (MI, SI, VSI, MSI) følger kommisjonsforordning (EU) 2016/403. FATS-brudd og manglende
kompensasjon har ingen kategori i 2016/403 og får `alvorlighet = null`.

**Viktig avvik fra prototypen:** FATS § 5 nr. 8 definerer nattarbeid som arbeid mellom **21:00 og 06:00**,
ikke 00:00–04:00. Motoren bruker 21–06 som standard (`Innstillinger.nattStart`/`nattSlutt`).

**Forenklinger og ting som ikke er dekket ennå:**

- Hull i loggen regnes som hvile.
- 10-timersdag regnes til uken der arbeidsdøgnet starter.
- To-ukersregelen vurderes per kalenderuke, bare for uker som ligger helt innenfor loggen og er avsluttet. En uke som er hvile fra start til slutt (fri, ferie) oppfyller kravet. Unntaket for to reduserte ukehviler på rad i internasjonal godstransport (art. 8 nr. 6 annet ledd, 2020/1054) er ikke med.
- «Start ukehvile / fri» (`Aktivitet.fri`) påvirker bare visningen; motoren avgjør ut fra lengden om en hvile er ukehvile.
- Kompensasjon kan dekkes av en senere hvile på minst 9 t + underskuddet (45 t + underskuddet om den er en normal ukehvile).
- Gjennomsnittet på 48 t (FATS § 13) vises som status, ikke som brudd.
- Flere sjåfører (art. 8 nr. 5), unntak etter art. 13 og lesing av sjåførkort er utenfor v1.
