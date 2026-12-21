# Nettsiden eabapp.no

Nettsiden ligger i `site/` og er ren statisk HTML og CSS, uten byggesteg. Den engelske versjonen ligger i `site/en/`.

## Språk

En liten Worker (`nettside-worker/index.js`) kjører bare for forsiden `/` og velger språk, uten informasjonskapsler og uten å lagre noe:

- Nettleser på norsk (nb, no, nn): norsk.
- Besøk fra Norge med nettleser på engelsk eller uten språk: norsk.
- Alle andre (også sjåfører i Norge med polsk, litauisk osv.): videresendes til `/en/`.
- `/?sprak=nb` viser alltid norsk (lenken «Norsk» på de engelske sidene). Søkemotorer sendes ikke videre.

Alle andre adresser serveres direkte som statiske filer. Logikken kan testes med Node uten Cloudflare (`velgSprak` er eksportert). Den publiseres som en Cloudflare Worker med statiske filer. Oppsettet står i `wrangler.jsonc` i rotmappen, blant annet at `site/404.html` vises for adresser som ikke finnes.

## Koble Cloudflare (gjøres én gang)

1. Logg inn på Cloudflare og gå til **Workers & Pages** → **Create** → **Import a repository**.
2. Gi Cloudflare tilgang til GitHub-repoet `Bekkenes/eab-fartsskriver` og velg det.
3. Innstillinger:
   - Project name: `eab-fartsskriver`
   - Build command: tomt
   - Deploy command: `npx wrangler deploy`
   - Path: `/`
4. Trykk **Deploy**. Siden blir da tilgjengelig på `eab-fartsskriver.<konto>.workers.dev`, og hver push til `main` publiseres automatisk.

Den eldre kommandoen `npx wrangler deploy --assets ./site --name eab-fartsskriver --compatibility-date 2026-12-08` virker også, fordi wrangler slår den sammen med `wrangler.jsonc`.

## Domenene

Begge domenene må legges til i Cloudflare (**Add a domain**, gratisplanen holder). Cloudflare viser to navnetjenere som skal settes inn hos registraren der domenene er kjøpt. Det kan ta fra noen minutter til et døgn før det virker.

### eabapp.no (hovedadressen)

I Worker-prosjektet: **Settings** → **Domains & Routes** → **Add** → **Custom domain** → `eabapp.no`. Gjør det samme for `www.eabapp.no`. Cloudflare lager DNS-oppføringene selv.

### eabfartsskriver.no (videresending)

1. Under domenet `eabfartsskriver.no` → **DNS** → legg til to oppføringer med oransje sky (Proxied):
   - Type `A`, navn `@`, verdi `192.0.2.1`
   - Type `A`, navn `www`, verdi `192.0.2.1`
   (Adressen er en plassholder. Trafikken stoppes av Cloudflare og videresendes før den når den.)
2. **Rules** → **Redirect Rules** → **Create rule**:
   - When incoming requests match: **All incoming requests**
   - Then: Type **Dynamic**, expression `concat("https://eabapp.no", http.request.uri.path)`, status **301**, kryss av for **Preserve query string**.
3. Sjekk at `https://eabfartsskriver.no` havner på `https://eabapp.no`.

## Merk

- Nedlastingsknappen peker på forhåndsutgivelsen `utvikling` på GitHub. Den virker bare for andre når repoet er offentlig.
- APK-bygget i GitHub Actions hopper over endringer som bare gjelder `site/` og `wrangler.jsonc`.
