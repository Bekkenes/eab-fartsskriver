# EAB – Fartsskriver og hviletid

Gratis Android-app med åpen kildekode som hjelper lastebilsjåfører å holde oversikt over **kjøre- og hviletid** etter EU-forordning 561/2006 og **arbeidstid** etter den norske forskriften om arbeidstid for sjåfører (FATS).

- Ingen reklame, ingen sporing og ingen konto.
- Alle data lagres kun lokalt på telefonen.
- Lisensiert under GNU GPL v3.

> **Merk:** Appen er et hjelpemiddel. Den erstatter ikke fartsskriveren i bilen, og det er alltid fartsskriveren og regelverket som gjelder.

## Om navnet

EAB er initialene til Evald Atle Bekkenes, som jobbet mange år i transportbransjen, fra Norske Godslinjer til Bring. Appen er laget til minne om ham.

## Status

Prosjektet er i tidlig fase.

| Steg | Innhold | Status |
|---|---|---|
| 1 | Rammeverk: Android-prosjekt, tema, fire faner, CI | Pågår |
| 2 | Regelmotor for EU 561/2006 og FATS, med tester | Planlagt |
| 3 | Appen etter designprototypen (Oversikt, Logg, Regler, Oppsett) | Planlagt |
| 4 | Testing og publisering | Planlagt |

I første versjon registrerer sjåføren aktivitet manuelt med knappene **Kjøring**, **Arbeid**, **Disponibel** og **Pause / hvile**. Appen leser ikke sjåførkortet.

## Faner

- **Oversikt** – fartsskrivermodus, nedtelling til pause, kjøre- og arbeidstid og eventuelle brudd.
- **Logg** – tidslinje for siste 24 timer og historikk for 28 dager.
- **Regler** – søkbar oversikt over regelverket.
- **Oppsett** – firma, sjåfør, bilder og varsler.

## Bygge selv

Krever JDK 17 og Android SDK (enklest via Android Studio).

```sh
./gradlew assembleDebug
```

APK-en havner i `app/build/outputs/apk/debug/`. Hver push og pull request bygges også automatisk i GitHub Actions, og APK-en kan lastes ned fra byggeresultatet.

## Teknologi

Kotlin, Jetpack Compose og Material 3. Se [docs/arkitektur-regelmotor.md](docs/arkitektur-regelmotor.md) for planlagt arkitektur for regelmotoren.

## Nettside

Nettsiden [eabapp.no](https://eabapp.no) ligger i `site/`. Se [docs/nettside.md](docs/nettside.md) for oppsett med Cloudflare Pages.

## Lisens

Copyright © 2026 Thomas Bekkenes og bidragsytere.

Dette programmet er fri programvare: du kan distribuere og/eller endre det under vilkårene i [GNU General Public License versjon 3](LICENSE).
