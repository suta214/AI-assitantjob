import { computed, Injectable, signal } from '@angular/core';
import { User } from './models';

/** État d'authentification partagé (signal), sans dépendance HTTP pour éviter les cycles avec les intercepteurs. */
@Injectable({ providedIn: 'root' })
export class AuthStore {
  readonly user = signal<User | null>(null);
  readonly isAuthenticated = computed(() => this.user() !== null);
  readonly isAdmin = computed(() => this.user()?.role === 'ADMIN');
  readonly onboardingCompleted = computed(() => this.user()?.onboardingCompleted ?? false);

  set(user: User | null): void {
    this.user.set(user);
  }

  clear(): void {
    this.user.set(null);
  }
}
