import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { JobDetail, JobImportRequest, JobListItem, JobSearchParams, Match, Page } from '../models';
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
