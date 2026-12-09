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

@Injectable({ providedIn: 'root' })
export class ProfileService {
  private readonly http = inject(HttpClient);

  get(): Observable<Profile> {
    return this.http.get<Profile>('/api/profile');
  }

  update(profile: Profile): Observable<Profile> {
    return this.http.put<Profile>('/api/profile', profile);
  }
}
