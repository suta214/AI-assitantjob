// Génère les référentiels géographiques du backend à partir des exports GeoNames (CC BY 4.0).
// Usage : node build-geo.mjs <dossier contenant countryInfo.txt, cities5000.txt, admin1CodesASCII.txt> <dossier de sortie>
// Source : https://download.geonames.org/export/dump/ — attribution obligatoire : « Données GeoNames (geonames.org), CC BY 4.0 ».
import fs from 'node:fs';
import path from 'node:path';
import zlib from 'node:zlib';

const [src, out] = process.argv.slice(2);
const read = (f) => fs.readFileSync(path.join(src, f), 'utf8').split('\n').filter((l) => l && !l.startsWith('#'));
const clean = (s) => (s ?? '').replace(/[\t\r\n]/g, ' ').trim();

// Pays : code ISO2, ISO3, nom anglais, capitale, continent, indicatif, langues
const countries = read('countryInfo.txt').map((l) => l.split('\t')).filter((c) => /^[A-Z]{2}$/.test(c[0]));
const countryRows = countries.map((c) => [c[0], c[1], clean(c[4]), clean(c[5]), c[8], clean(c[12]).replace(/^\+/, ''), clean(c[15])].join('\t'));
fs.writeFileSync(path.join(out, 'countries.tsv'), countryRows.join('\n') + '\n');

// Régions (admin1) : "MA.06" -> nom
const admin1 = new Map(read('admin1CodesASCII.txt').map((l) => l.split('\t')).map((a) => [a[0], clean(a[1])]));

// Villes : uniquement les lieux habités (classe P), noms alternatifs en alphabet latin pour la recherche
const latin = /^[\p{Script=Latin}\s'’.\-()0-9]+$/u;
const cities = [];
for (const l of read('cities5000.txt')) {
  const c = l.split('\t');
  if (c[6] !== 'P' || !/^[A-Z]{2}$/.test(c[8])) continue;
  const name = clean(c[1]);
  const seen = new Set([name.toLowerCase(), clean(c[2]).toLowerCase()]);
  const alts = [];
  for (const a of (c[3] ?? '').split(',')) {
    const t = clean(a);
    if (t.length < 2 || t.length > 60 || !latin.test(t) || seen.has(t.toLowerCase())) continue;
    seen.add(t.toLowerCase());
    alts.push(t);
    if (alts.length >= 8) break;
  }
  cities.push([c[0], name, clean(c[2]), c[8], admin1.get(`${c[8]}.${c[10]}`) ?? '', Number(c[14]) || 0, alts.join('|')]);
}
cities.sort((a, b) => b[5] - a[5]);
const tsv = cities.map((r) => r.join('\t')).join('\n') + '\n';
fs.writeFileSync(path.join(out, 'cities.tsv.gz'), zlib.gzipSync(Buffer.from(tsv, 'utf8'), { level: 9 }));
console.log(`${countryRows.length} pays, ${cities.length} villes`);

// Fichier frontend : codes pays, indicatifs, continents (les noms français sont fournis par Intl.DisplayNames).
const front = process.argv[4];
if (front) {
  const rows = countries.map((c) => {
    const phone = clean(c[12]).replace(/^\+/, '').split(/\s*(?:and|,)\s*/)[0];
    return `  ['${c[0]}', '${phone}', '${c[8]}', ${JSON.stringify(clean(c[4]))}],`;
  });
  fs.writeFileSync(front, `// Généré par database/geo/build-geo.mjs — données GeoNames (geonames.org), CC BY 4.0. Ne pas modifier à la main.
/** [code ISO 3166-1, indicatif téléphonique, continent, nom anglais] */
export const COUNTRY_DATA: readonly (readonly [string, string, string, string])[] = [
${rows.join('\n')}
];
`);
  console.log('fichier frontend écrit');
}
