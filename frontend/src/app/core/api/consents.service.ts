import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { Consents } from '../models';

@Injectable({ providedIn: 'root' })
export class ConsentsService {
  private readonly http = inject(HttpClient);

  get(): Observable<Consents> {
    return this.http.get<Consents>('/api/consents');
  }

  update(consents: Consents): Observable<Consents> {
    const { dataProcessing, aiProcessing, mailboxReading } = consents;
    return this.http.put<Consents>('/api/consents', { dataProcessing, aiProcessing, mailboxReading });
  }
}
