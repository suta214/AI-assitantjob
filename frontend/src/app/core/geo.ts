import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable, of } from 'rxjs';
import { COUNTRY_DATA } from './geo-data';

export interface CountryOption {
  code: string;
  name: string;
  /** Indicatif sans « + » (ex. « 212 »), vide si inexistant. */
  phone: string;
  continent: string;
  /** Texte de recherche replié (nom français, nom anglais, code). */
  search: string;
}

export interface CityOption {
  id: number;
  name: string;
  country: string;
  region: string;
  population: number;
}

/** Minuscules sans accents, pour la recherche. */
export const fold = (s: string) => s.normalize('NFD').replace(/\p{M}+/gu, '').toLowerCase();

const PHONE_FALLBACK: Record<string, string> = { XK: '383' };
const displayNames = (() => {
  try {
    return new Intl.DisplayNames(['fr'], { type: 'region' });
  } catch {
    return null;
  }
})();

/** Tous les pays du monde (ISO 3166-1, source GeoNames), triés par nom français. */
export const COUNTRIES: CountryOption[] = COUNTRY_DATA.map(([code, phone, continent, nameEn]) => {
  const name = displayNames?.of(code) ?? nameEn;
  return {
    code,
    name: name && name !== code ? name : nameEn,
    phone: (phone || PHONE_FALLBACK[code] || '').replace(/[^0-9]/g, ''),
    continent,
    search: fold(`${name} ${nameEn} ${code}`),
  };
}).sort((a, b) => a.name.localeCompare(b.name, 'fr'));

const BY_CODE = new Map(COUNTRIES.map((c) => [c.code, c]));

export function countryByCode(code: string | null | undefined): CountryOption | undefined {
  return code ? BY_CODE.get(code.toUpperCase()) : undefined;
}

export function countryName(code: string | null | undefined): string {
  return countryByCode(code)?.name ?? code ?? '';
}

/** Filtre : d'abord les noms qui commencent par la recherche, puis ceux qui la contiennent. */
export function searchCountries(query: string, list: CountryOption[] = COUNTRIES): CountryOption[] {
  const q = fold(query.trim());
  if (!q) return list;
  const starts = list.filter((c) => fold(c.name).startsWith(q) || c.code.toLowerCase() === q);
  const rest = list.filter((c) => !starts.includes(c) && (c.search.includes(q) || c.phone.startsWith(q.replace(/^\+/, ''))));
  return [...starts, ...rest];
}

/** Retrouve le pays d'un numéro international (« +212 6… »), en privilégiant le pays donné (indicatifs partagés, ex. +1). */
export function countryOfPhone(phone: string, preferred?: string | null): CountryOption | undefined {
  const digits = phone.replace(/[^0-9+]/g, '');
  if (!digits.startsWith('+')) return undefined;
  const d = digits.slice(1);
  const pref = countryByCode(preferred);
  if (pref?.phone && d.startsWith(pref.phone)) return pref;
  let best: CountryOption | undefined;
  for (const c of COUNTRIES) {
    if (c.phone && d.startsWith(c.phone) && (!best || c.phone.length > best.phone.length)) best = c;
  }
  return best;
}

@Injectable({ providedIn: 'root' })
export class GeoService {
  private readonly http = inject(HttpClient);

  /** Villes réelles d'un pays (plus de 5 000 habitants), recherche par nom ou orthographe alternative. */
  cities(country: string | null | undefined, q: string, limit = 12): Observable<CityOption[]> {
    if (!country) return of([]);
    return this.http.get<CityOption[]>('/api/geo/cities', { params: { country, q, limit } });
  }
}
