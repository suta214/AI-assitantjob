import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { Preferences } from '../models';

export function defaultPreferences(): Preferences {
  return {
    roles: [],
    keywords: [],
    countries: [],
    cities: [],
    remotePolicy: 'ANY',
    contractTypes: [],
    minSalary: null,
    salaryCurrency: 'MAD',
    languages: [],
    maxExperienceYears: null,
    needsVisaSponsorship: false,
    excludedCompanies: [],
    excludedKeywords: [],
    searchFrequency: 'DAILY',
    prepareThreshold: 75,
    reviewThreshold: 60,
  };
}

export function normalizePreferences(p: Partial<Preferences> | null | undefined): Preferences {
  const base = defaultPreferences();
  if (!p) return base;
  const merged = { ...base, ...p };
  for (const key of ['roles', 'keywords', 'countries', 'cities', 'contractTypes', 'languages', 'excludedCompanies', 'excludedKeywords'] as const) {
    (merged[key] as string[]) = (p[key] as string[] | undefined) ?? [];
  }
  return merged;
}

@Injectable({ providedIn: 'root' })
export class PreferencesService {
  private readonly http = inject(HttpClient);

  get(): Observable<Preferences> {
    return this.http.get<Preferences>('/api/preferences');
  }

  update(prefs: Preferences): Observable<Preferences> {
    return this.http.put<Preferences>('/api/preferences', prefs);
  }
}
