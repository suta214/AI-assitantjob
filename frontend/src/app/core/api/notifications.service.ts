import { HttpClient } from '@angular/common/http';
import { inject, Injectable, signal } from '@angular/core';
import { Observable, tap } from 'rxjs';
import { silent } from '../http/context';
import { AppNotification } from '../models';
import { toParams } from '../util';

@Injectable({ providedIn: 'root' })
export class NotificationsService {
  private readonly http = inject(HttpClient);

  /** Nombre de notifications non lues (affiché par la cloche de l'en-tête). */
  readonly unreadCount = signal(0);

  list(unreadOnly = false): Observable<AppNotification[]> {
    return this.http
      .get<AppNotification[]>('/api/notifications', { params: toParams({ unreadOnly: unreadOnly || null }) })
      .pipe(tap((list) => this.unreadCount.set(list.filter((n) => !n.read).length)));
  }

  /** Rafraîchit le compteur sans afficher d'erreur (appel d'arrière-plan). */
  refreshUnread(): void {
    this.http
      .get<AppNotification[]>('/api/notifications', { params: toParams({ unreadOnly: true }), context: silent() })
      .subscribe({ next: (list) => this.unreadCount.set(list.filter((n) => !n.read).length), error: () => undefined });
  }

  markRead(id: string): Observable<void> {
    return this.http
      .post<void>(`/api/notifications/${encodeURIComponent(id)}/read`, null)
      .pipe(tap(() => this.unreadCount.update((n) => Math.max(0, n - 1))));
  }

  markAllRead(): Observable<void> {
    return this.http.post<void>('/api/notifications/read-all', null).pipe(tap(() => this.unreadCount.set(0)));
  }
}
