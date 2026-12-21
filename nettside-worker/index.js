// Cloudflare Worker for eabapp.no.
//
// Alle sider er statiske filer i site/. Workeren kjører bare for forsiden «/» og velger
// språk: norsk eller engelsk (/en/). Ingen informasjonskapsler, ingen logging, ingen sporing.
//
//  - «/?sprak=nb» viser alltid norsk (språkvelgeren på de engelske sidene lenker hit).
//  - Søkemotorer sendes ikke videre, så begge språkene kan indekseres.
//  - Ellers: se velgSprak().

const NORSK = /^(nb|no|nn)\b/i;
const ROBOT = /bot|crawl|spider|slurp|facebookexternalhit|embedly|preview/i;

/** Første språk i Accept-Language, f.eks. «nb» fra «nb-NO,nb;q=0.9,en;q=0.8». */
export function forstespraak(acceptLanguage) {
  if (!acceptLanguage) return "";
  const deler = acceptLanguage
    .split(",")
    .map((d) => {
      const [kode, ...param] = d.trim().split(";");
      const q = param.map((p) => p.trim()).find((p) => p.startsWith("q="));
      return { kode: kode.toLowerCase(), q: q ? parseFloat(q.slice(2)) || 0 : 1 };
    })
    .filter((d) => d.kode && d.kode !== "*")
    .sort((a, b) => b.q - a.q);
  return deler.length ? deler[0].kode : "";
}

/**
 * Norsk når nettleseren helst vil ha norsk, eller når besøket kommer fra Norge og nettleseren
 * står på engelsk eller ikke sier noe (mange nordmenn har engelsk telefon). Alle andre får engelsk,
 * også sjåfører i Norge med for eksempel polsk eller litauisk nettleser.
 */
export function velgSprak(acceptLanguage, land) {
  const forste = forstespraak(acceptLanguage);
  if (NORSK.test(forste)) return "nb";
  if (land === "NO" && (forste === "" || forste.startsWith("en"))) return "nb";
  return "en";
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    if (url.pathname !== "/" || (request.method !== "GET" && request.method !== "HEAD")) {
      return env.ASSETS.fetch(request);
    }
    const tvungen = url.searchParams.get("sprak");
    const agent = request.headers.get("User-Agent") || "";
    let sprak = "nb";
    if (tvungen === "nb" || tvungen === "en") sprak = tvungen;
    else if (!ROBOT.test(agent)) sprak = velgSprak(request.headers.get("Accept-Language"), request.cf && request.cf.country);

    if (sprak === "en") {
      return new Response(null, {
        status: 302,
        headers: { Location: "/en/", "Cache-Control": "no-store", Vary: "Accept-Language" },
      });
    }
    const svar = await env.ASSETS.fetch(new Request(new URL("/", url), request));
    const ny = new Response(svar.body, svar);
    ny.headers.set("Cache-Control", "no-store");
    ny.headers.set("Vary", "Accept-Language");
    return ny;
  },
};
