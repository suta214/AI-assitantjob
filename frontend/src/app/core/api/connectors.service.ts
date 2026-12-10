import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { Connectors, Source, SourceCreateRequest, SourcePreviewItem } from '../models';

@Injectable({ providedIn: 'root' })
export class ConnectorsService {
  private readonly http = inject(HttpClient);

  get(): Observable<Connectors> {
    return this.http.get<Connectors>('/api/connectors');
  }

  gmailAuthorizeUrl(): Observable<{ url: string }> {
    return this.http.get<{ url: string }>('/api/connectors/gmail/authorize');
  }

  disconnectGmail(): Observable<void> {
    return this.http.delete<void>('/api/connectors/gmail');
  }

  sources(): Observable<Source[]> {
    return this.http.get<Source[]>('/api/sources');
  }

  /** Administration : ajout d'une source (créée désactivée) et activation / désactivation. */
  createSource(req: SourceCreateRequest): Observable<Source> {
    return this.http.post<Source>('/api/admin/sources', req);
  }

  toggleSource(id: string, enabled: boolean): Observable<Source> {
    return this.http.patch<Source>(`/api/admin/sources/${id}`, { enabled });
  }

  /** Lecture réelle d'une source sans rien enregistrer, pour la vérifier avant de l'activer. */
  previewSource(id: string): Observable<SourcePreviewItem[]> {
    return this.http.post<SourcePreviewItem[]>(`/api/admin/sources/${id}/preview`, {});
  }
}
