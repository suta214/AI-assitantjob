import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { JobDetail, JobImportRequest, JobPreview, JobListItem, JobSearchParams, Match, Page } from '../models';
import { silent } from '../http/context';
import { toParams } from '../util';

@Injectable({ providedIn: 'root' })
export class JobsService {
  private readonly http = inject(HttpClient);

  search(params: JobSearchParams): Observable<Page<JobListItem>> {
    return this.http.get<Page<JobListItem>>('/api/jobs', { params: toParams(params) });
  }

  get(id: string): Observable<JobDetail> {
    return this.http.get<JobDetail>(`/api/jobs/${encodeURIComponent(id)}`);
  }

  /** Lit la page de l'annonce pour pré-remplir l'import (erreurs gérées par le formulaire). */
  preview(url: string): Observable<JobPreview> {
    return this.http.post<JobPreview>("/api/jobs/preview", { url }, { context: silent() });
  }

  import(body: JobImportRequest): Observable<JobDetail> {
    return this.http.post<JobDetail>('/api/jobs/import', body);
  }

  match(id: string): Observable<Match> {
    return this.http.post<Match>(`/api/jobs/${encodeURIComponent(id)}/match`, null);
  }

  setSaved(id: string, saved: boolean): Observable<void> {
    return this.http.put<void>(`/api/jobs/${encodeURIComponent(id)}/saved`, { saved });
  }

  setArchived(id: string, archived: boolean): Observable<void> {
    return this.http.put<void>(`/api/jobs/${encodeURIComponent(id)}/archived`, { archived });
  }
}
