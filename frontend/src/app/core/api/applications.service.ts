import { HttpClient, HttpContext, HttpHeaders } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import {
  AgendaItem,
  ApplicationDetail,
  ApplicationListItem,
  ApplicationSearchParams,
  ApplicationStatus,
  ApplicationUpdateRequest,
  ConfirmationType,
  FollowUpDraft,
  ManualMessageRequest,
  Message,
  MessageClassification,
  Page,
} from '../models';
import { toParams } from '../util';

@Injectable({ providedIn: 'root' })
export class ApplicationsService {
  private readonly http = inject(HttpClient);

  private url(id: string, suffix = ''): string {
    return `/api/applications/${encodeURIComponent(id)}${suffix}`;
  }

  create(jobId: string): Observable<ApplicationDetail> {
    return this.http.post<ApplicationDetail>('/api/applications', { jobId });
  }

  list(params: ApplicationSearchParams): Observable<Page<ApplicationListItem>> {
    return this.http.get<Page<ApplicationListItem>>('/api/applications', { params: toParams(params) });
  }

  get(id: string, context?: HttpContext): Observable<ApplicationDetail> {
    return this.http.get<ApplicationDetail>(this.url(id), { context });
  }

  update(id: string, body: ApplicationUpdateRequest): Observable<ApplicationDetail> {
    return this.http.put<ApplicationDetail>(this.url(id), body);
  }

  updateNotes(id: string, notes: string): Observable<ApplicationDetail> {
    return this.http.patch<ApplicationDetail>(this.url(id, '/notes'), { notes });
  }

  regenerate(id: string): Observable<ApplicationDetail> {
    return this.http.post<ApplicationDetail>(this.url(id, '/regenerate'), null);
  }

  approve(id: string, contentVersion: number, confirmations: ConfirmationType[]): Observable<ApplicationDetail> {
    return this.http.post<ApplicationDetail>(this.url(id, '/approve'), { contentVersion, confirmations });
  }

  /** Envoi : `idempotencyKey` doit être généré une seule fois à l'ouverture de l'écran et réutilisé lors des nouvelles tentatives. */
  send(id: string, idempotencyKey: string): Observable<ApplicationDetail> {
    return this.http.post<ApplicationDetail>(this.url(id, '/send'), null, {
      headers: new HttpHeaders({ 'Idempotency-Key': idempotencyKey }),
    });
  }

  verify(id: string, sent: boolean): Observable<ApplicationDetail> {
    return this.http.post<ApplicationDetail>(this.url(id, '/verify'), { sent });
  }

  correctStatus(id: string, status: ApplicationStatus, note: string): Observable<ApplicationDetail> {
    return this.http.post<ApplicationDetail>(this.url(id, '/status'), { status, note });
  }

  followUpDraft(id: string): Observable<FollowUpDraft> {
    return this.http.post<FollowUpDraft>(this.url(id, '/follow-up/draft'), null);
  }

  followUpSend(id: string, draft: FollowUpDraft, idempotencyKey: string): Observable<ApplicationDetail> {
    return this.http.post<ApplicationDetail>(this.url(id, '/follow-up/send'), draft, {
      headers: new HttpHeaders({ 'Idempotency-Key': idempotencyKey }),
    });
  }

  setInterview(id: string, at: string | null, note: string): Observable<ApplicationDetail> {
    return this.http.put<ApplicationDetail>(this.url(id, '/interview'), { at, note });
  }

  agenda(): Observable<AgendaItem[]> {
    return this.http.get<AgendaItem[]>('/api/agenda');
  }

  addMessage(id: string, body: ManualMessageRequest): Observable<Message> {
    return this.http.post<Message>(this.url(id, '/messages'), body);
  }

  classifyMessage(messageId: string, classification: MessageClassification): Observable<ApplicationDetail> {
    return this.http.post<ApplicationDetail>(`/api/messages/${encodeURIComponent(messageId)}/classification`, {
      classification,
    });
  }
}
