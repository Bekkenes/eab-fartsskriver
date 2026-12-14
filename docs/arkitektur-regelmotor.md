# Planlagt arkitektur for regelmotoren (steg 2)

Dette er et notat om hvordan regelmotoren skal bygges. Den er **ikke** implementert ennå.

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
