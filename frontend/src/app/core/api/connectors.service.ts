import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { Connectors, Source } from '../models';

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
}
