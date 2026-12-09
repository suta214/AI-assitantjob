import { HttpClient, HttpContext } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { catchError, firstValueFrom, Observable, of, tap } from 'rxjs';
import { AuthStore } from '../auth.store';
import { SKIP_AUTH_REDIRECT, SKIP_ERROR_TOAST } from '../http/context';
import { LoginRequest, RegisterRequest, User } from '../models';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly store = inject(AuthStore);

  readonly user = this.store.user;

  /** Pose le cookie XSRF-TOKEN. */
  csrf(): Observable<void> {
    return this.http.get<void>('/api/auth/csrf', {
      context: new HttpContext().set(SKIP_ERROR_TOAST, true).set(SKIP_AUTH_REDIRECT, true),
    });
  }

  /** Récupère l'utilisateur courant ; renvoie null si non authentifié (sans redirection). */
  me(): Observable<User | null> {
    return this.http
      .get<User>('/api/auth/me', {
        context: new HttpContext().set(SKIP_ERROR_TOAST, true).set(SKIP_AUTH_REDIRECT, true),
      })
      .pipe(
        tap((u) => this.store.set(u)),
        catchError(() => {
          this.store.clear();
          return of(null);
        }),
      );
  }

  /** Initialisation de l'application : CSRF puis session courante. Ne lève jamais. */
  async bootstrap(): Promise<void> {
    try {
      await firstValueFrom(this.csrf());
    } catch {
      // backend indisponible : l'utilisateur verra l'écran de connexion
    }
    await firstValueFrom(this.me());
  }

  login(body: LoginRequest): Observable<User> {
    return this.http
      .post<User>('/api/auth/login', body, { context: new HttpContext().set(SKIP_AUTH_REDIRECT, true) })
      .pipe(tap((u) => this.store.set(u)));
  }

  register(body: RegisterRequest): Observable<User> {
    return this.http.post<User>('/api/auth/register', body).pipe(tap((u) => this.store.set(u)));
  }

  logout(): Observable<void> {
    return this.http.post<void>('/api/auth/logout', null).pipe(
      tap(() => this.store.clear()),
      catchError(() => {
        this.store.clear();
        return of(undefined);
      }),
    );
  }

  forgotPassword(email: string): Observable<void> {
    return this.http.post<void>('/api/auth/password/forgot', { email });
  }

  resetPassword(token: string, newPassword: string): Observable<void> {
    return this.http.post<void>('/api/auth/password/reset', { token, newPassword });
  }
}
