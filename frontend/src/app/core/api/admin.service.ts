import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { map, Observable } from 'rxjs';
import { AdminRun, AdminStats, Page, RunStatus, Source, SourceCreateRequest, SourceUpdateRequest } from '../models';
import { toParams } from '../util';

@Injectable({ providedIn: 'root' })
export class AdminService {
  private readonly http = inject(HttpClient);

  sources(): Observable<Source[]> {
    return this.http.get<Source[]>('/api/admin/sources');
  }

  createSource(body: SourceCreateRequest): Observable<Source> {
    return this.http.post<Source>('/api/admin/sources', body);
  }

  updateSource(id: string, body: SourceUpdateRequest): Observable<Source> {
    return this.http.put<Source>(`/api/admin/sources/${encodeURIComponent(id)}`, body);
  }

  /** Le contrat ne précise pas si la réponse est paginée : on accepte un tableau ou une Page. */
  runs(status: RunStatus = 'FAILED'): Observable<AdminRun[]> {
    return this.http
      .get<AdminRun[] | Page<AdminRun>>('/api/admin/runs', { params: toParams({ status }) })
      .pipe(map((res) => (Array.isArray(res) ? res : (res?.content ?? []))));
  }

  stats(): Observable<AdminStats> {
    return this.http.get<AdminStats>('/api/admin/stats');
  }
}
