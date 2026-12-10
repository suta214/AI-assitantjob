import { Campaign, CampaignRequest } from '../../core/models';
import { CATEGORY_LABELS, CONTINENT_LABELS, DAY_LABELS } from '../../core/campaign-labels';
import { countryName } from '../../core/geo';

/** Résumé lisible de la zone géographique d'une campagne. */
export function geoSummary(c: CampaignRequest | Campaign): string {
  const g = c.criteria.geo;
  const parts: string[] = [];
  if (g.worldwide) parts.push('Monde entier');
  parts.push(...g.continents.map((x) => CONTINENT_LABELS[x] ?? x));
  parts.push(...g.countries.slice(0, 4).map((x) => countryName(x)));
  if (g.countries.length > 4) parts.push(`+${g.countries.length - 4} pays`);
  parts.push(...g.cities.slice(0, 3));
  if (!parts.length && g.workModes.length === 1 && g.workModes[0] === 'REMOTE') parts.push('Télétravail');
  let s = parts.length ? parts.join(', ') : 'Sans restriction géographique';
  if (g.excludedCountries.length) s += ` — sauf ${g.excludedCountries.map((x) => countryName(x)).join(', ')}`;
  return s;
}

export function categoriesSummary(c: CampaignRequest | Campaign): string {
  const all = [...c.criteria.categories.map((x) => CATEGORY_LABELS[x] ?? x), ...c.criteria.customCategories];
  return all.length ? all.join(', ') : 'Toutes catégories';
}

export function scheduleSummary(c: CampaignRequest | Campaign): string {
  const s = c.schedule;
  if (s.frequency === 'MANUAL') return 'Recherche manuelle';
  const times = s.times.map((t) => t.slice(0, 5).replace(':', ' h ')).join(', ');
  const days = s.days.length && s.days.length < 7 ? ` (${s.days.map((d) => DAY_LABELS[d]).join(', ')})` : '';
  const freq = s.frequency === 'WEEKLY' ? 'Chaque semaine' : 'Chaque jour';
  return `${freq}${days} à ${times}`;
}
