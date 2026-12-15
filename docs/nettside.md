# Nettsiden eabapp.no

Nettsiden ligger i `site/` og er ren statisk HTML og CSS, uten byggesteg. Den publiseres med Cloudflare Pages.

## Koble Cloudflare Pages (gjøres én gang)

1. Logg inn på Cloudflare og gå til **Workers & Pages** → **Create** → **Pages** → **Connect to Git**.
2. Gi Cloudflare tilgang til GitHub-repoet `Bekkenes/eab-fartsskriver` og velg det.
3. Innstillinger:
   - Production branch: `main`
   - Framework preset: `None`
   - Build command: tomt
   - Build output directory: `site`
4. Trykk **Save and Deploy**. Siden blir da tilgjengelig på en `*.pages.dev`-adresse.

## Domenene

Begge domenene må legges til i Cloudflare (**Add a domain**, gratisplanen holder). Cloudflare viser to navnetjenere som skal settes inn hos registraren der domenene er kjøpt. Det kan ta fra noen minutter til et døgn før det virker.

### eabapp.no (hovedadressen)

I Pages-prosjektet: **Custom domains** → **Set up a custom domain** → `eabapp.no`. Gjør det samme for `www.eabapp.no`. Cloudflare lager DNS-oppføringene selv.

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
- APK-bygget i GitHub Actions hopper over endringer som bare gjelder `site/`.
