import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import {
  AcademicCriteria,
  Campaign,
  CampaignCriteria,
  CampaignExecution,
  CampaignRequest,
  JobCriteria,
  OpportunityFamily,
  Page,
} from '../models';

export function browserTimezone(): string {
  try {
    return Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC';
  } catch {
    return 'UTC';
  }
}

export function emptyJobCriteria(): JobCriteria {
  return {
    experienceMin: null,
    experienceMax: null,
    educationLevel: null,
    salaryMin: null,
    salaryMax: null,
    currency: null,
    visa: null,
    availableFrom: null,
  };
}

export function emptyAcademicCriteria(): AcademicCriteria {
  return {
    speciality: null,
    institutionType: 'ANY',
    teachingLanguages: [],
    certifications: [],
    maxTuition: null,
    maxApplicationFee: null,
    monthlyBudget: null,
    currency: null,
    scholarshipRequired: false,
    funding: 'ANY',
    acceptedDiplomas: [],
    minGrade: null,
    intake: null,
    deadlineAfter: null,
    withoutGreGmat: false,
    conditionalAdmission: false,
    workWhileStudying: false,
  };
}

export function emptyCriteria(): CampaignCriteria {
  return {
    geo: {
      worldwide: false,
      continents: [],
      countries: [],
      regions: [],
      cities: [],
      excludedCountries: [],
      excludedCities: [],
      workModes: [],
      remoteScope: 'ANYWHERE',
    },
    categories: [],
    customCategories: [],
    titles: [],
    domains: [],
    skills: [],
    sectors: [],
    requiredKeywords: [],
    excludedKeywords: [],
    targetOrganizations: [],
    excludedOrganizations: [],
    languages: [],
    publishedWithinDays: null,
    job: emptyJobCriteria(),
    academic: emptyAcademicCriteria(),
  };
}

/** Nouvelle campagne : mode assisté par défaut, une recherche par jour à 9 h dans le fuseau du navigateur. */
export function newCampaign(family: OpportunityFamily = 'JOB'): CampaignRequest {
  return {
    name: '',
    family,
    mode: 'ASSISTED',
    criteria: emptyCriteria(),
    schedule: { frequency: 'DAILY', times: ['09:00'], days: [], timezone: browserTimezone() },
    minScore: 60,
    dailyQuota: 5,
    weeklyQuota: 20,
    documentIds: [],
    startsOn: null,
    endsOn: null,
  };
}

/** Complète une campagne reçue du serveur (listes absentes, sous-critères nuls) pour l'édition. */
export function toRequest(c: Campaign): CampaignRequest {
  const base = emptyCriteria();
  const cr = c.criteria ?? base;
  return {
    name: c.name,
    family: c.family,
    mode: c.mode,
    criteria: {
      ...base,
      ...cr,
      geo: { ...base.geo, ...cr.geo },
      job: { ...emptyJobCriteria(), ...(cr.job ?? {}) },
      academic: { ...emptyAcademicCriteria(), ...(cr.academic ?? {}) },
    },
    schedule: {
      frequency: c.schedule?.frequency ?? 'MANUAL',
      times: (c.schedule?.times ?? []).map((t) => t.slice(0, 5)),
      days: c.schedule?.days ?? [],
      timezone: c.schedule?.timezone ?? browserTimezone(),
    },
    minScore: c.minScore,
    dailyQuota: c.dailyQuota,
    weeklyQuota: c.weeklyQuota,
    documentIds: c.documentIds ?? [],
    startsOn: c.startsOn,
    endsOn: c.endsOn,
    version: c.version,
  };
}

/** Avant envoi : on n'envoie que les sous-critères utiles à la famille choisie. */
export function cleanRequest(r: CampaignRequest): CampaignRequest {
  const academicLike = r.family === 'ACADEMIC' || r.family === 'SCHOLARSHIP' || r.family === 'TRAINING';
  return {
    ...r,
    name: r.name.trim(),
    criteria: {
      ...r.criteria,
      languages: r.criteria.languages.filter((l) => !!l.code),
      job: r.family === 'JOB' || r.family === 'TRAINING' ? r.criteria.job : null,
      academic: academicLike ? r.criteria.academic : null,
    },
    schedule: r.schedule.frequency === 'MANUAL' ? { ...r.schedule, times: [], days: [] } : r.schedule,
    startsOn: r.startsOn || null,
    endsOn: r.endsOn || null,
  };
}

@Injectable({ providedIn: 'root' })
export class CampaignsService {
  private readonly http = inject(HttpClient);

  list(includeArchived = false): Observable<Campaign[]> {
    return this.http.get<Campaign[]>('/api/campaigns', { params: { includeArchived } });
  }

  get(id: string): Observable<Campaign> {
    return this.http.get<Campaign>(`/api/campaigns/${id}`);
  }

  create(req: CampaignRequest): Observable<Campaign> {
    return this.http.post<Campaign>('/api/campaigns', cleanRequest(req));
  }

  update(id: string, req: CampaignRequest): Observable<Campaign> {
    return this.http.put<Campaign>(`/api/campaigns/${id}`, cleanRequest(req));
  }

  action(id: string, action: 'activate' | 'pause' | 'resume' | 'archive' | 'duplicate'): Observable<Campaign> {
    return this.http.post<Campaign>(`/api/campaigns/${id}/${action}`, {});
  }

  /** Recherche manuelle, exécutée en arrière-plan. */
  run(id: string): Observable<CampaignExecution> {
    return this.http.post<CampaignExecution>(`/api/campaigns/${id}/run`, {});
  }

  /** Arrêt d'urgence : toutes les campagnes actives en pause, recherches en cours annulées. */
  emergencyStop(): Observable<{ paused: number }> {
    return this.http.post<{ paused: number }>('/api/campaigns/emergency-stop', {});
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`/api/campaigns/${id}`);
  }

  executions(id: string, page = 0): Observable<Page<CampaignExecution>> {
    return this.http.get<Page<CampaignExecution>>(`/api/campaigns/${id}/executions`, { params: { page } });
  }
}
