import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

@Injectable({ providedIn: 'root' })
export class AccountService {
  private readonly http = inject(HttpClient);

  /** Export RGPD : JSON de toutes les données du compte. */
  export(): Observable<Blob> {
    return this.http.get('/api/account/export', { responseType: 'blob' });
  }

  delete(password: string): Observable<void> {
    return this.http.delete<void>('/api/account', { body: { password } });
  }
}
