import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { Profile } from '../models';

export function emptyProfile(fullName = ''): Profile {
  return {
    fullName,
    headline: null,
    email: null,
    phone: null,
    city: null,
    country: 'MA',
    summary: null,
    skills: [],
    languages: [],
    experiences: [],
    education: [],
    experienceYears: null,
    experienceStatus: 'UNKNOWN',
    availability: { date: null, noticeWeeks: null, status: 'UNKNOWN' },
    mobility: { countries: [], willingToRelocate: false, status: 'UNKNOWN' },
    workAuthorizations: [],
    salaryExpectation: { min: null, currency: 'MAD', status: 'UNKNOWN' },
  };
}

/** Complète un profil partiel renvoyé par l'API pour que le formulaire dispose de toutes les structures. */
export function normalizeProfile(p: Partial<Profile> | null | undefined, fallbackName = ''): Profile {
  const base = emptyProfile(fallbackName);
  if (!p) return base;
  return {
    ...base,
    ...p,
    fullName: p.fullName ?? fallbackName,
    skills: p.skills ?? [],
    languages: p.languages ?? [],
    experiences: p.experiences ?? [],
    education: p.education ?? [],
    workAuthorizations: p.workAuthorizations ?? [],
    availability: { ...base.availability, ...(p.availability ?? {}) },
    mobility: { ...base.mobility, ...(p.mobility ?? {}), countries: p.mobility?.countries ?? [] },
    salaryExpectation: { ...base.salaryExpectation, ...(p.salaryExpectation ?? {}) },
  };
}

const blank = (s: string | null | undefined): string | null => {
  const t = (s ?? '').trim();
  return t ? t : null;
};
const cut = (s: string | null | undefined, max: number): string => (s ?? '').trim().slice(0, max);
const month = (s: string | null | undefined): string | null => {
  const t = blank(s);
  return t && /^\d{4}-\d{2}$/.test(t) ? t : null;
};

/**
 * Prépare le profil pour l'enregistrement : retire les lignes laissées vides, transforme les champs vidés
 * en « non renseigné » (null) et tronque aux longueurs acceptées par le serveur.
 */
export function cleanProfile(p: Profile): Profile {
  const year = (y: number | null) => (y != null && y >= 1950 && y <= 2100 ? Math.trunc(y) : null);
  return {
    ...p,
    fullName: cut(p.fullName, 200),
    headline: blank(p.headline)?.slice(0, 200) ?? null,
    email: blank(p.email),
    phone: blank(p.phone)?.slice(0, 40) ?? null,
    city: blank(p.city)?.slice(0, 120) ?? null,
    country: blank(p.country)?.toUpperCase() ?? null,
    summary: blank(p.summary)?.slice(0, 3000) ?? null,
    skills: p.skills.filter((s) => blank(s.name)).map((s) => ({ ...s, name: cut(s.name, 80), level: s.level || null })),
    languages: p.languages.filter((l) => blank(l.code)).map((l) => ({ ...l, name: cut(l.name, 60), level: l.level || null })),
    experiences: p.experiences
      .filter((e) => blank(e.title))
      .map((e) => ({
        ...e,
        title: cut(e.title, 200),
        company: cut(e.company, 200),
        location: cut(e.location, 200),
        startDate: month(e.startDate),
        endDate: month(e.endDate),
        description: cut(e.description, 3000),
      })),
    education: p.education
      .filter((e) => blank(e.degree))
      .map((e) => ({ ...e, degree: cut(e.degree, 200), school: cut(e.school, 200), field: cut(e.field, 200), year: year(e.year) })),
    workAuthorizations: p.workAuthorizations.filter((w) => blank(w.country)).map((w) => ({ ...w, note: cut(w.note, 300) })),
    salaryExpectation: { ...p.salaryExpectation, currency: cut(p.salaryExpectation.currency, 3) },
    availability: { ...p.availability, date: blank(p.availability.date) },
  };
}

@Injectable({ providedIn: 'root' })
export class ProfileService {
  private readonly http = inject(HttpClient);

  get(): Observable<Profile> {
    return this.http.get<Profile>('/api/profile');
  }

  update(profile: Profile): Observable<Profile> {
    return this.http.put<Profile>('/api/profile', cleanProfile(profile));
  }
}
