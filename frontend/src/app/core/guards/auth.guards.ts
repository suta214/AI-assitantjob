import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthStore } from '../auth.store';

/** Exige une session ; sinon redirige vers /login en conservant l'URL demandée. */
export const authGuard: CanActivateFn = (_route, state) => {
  const auth = inject(AuthStore);
  const router = inject(Router);
  if (auth.isAuthenticated()) {
    return true;
  }
  return router.createUrlTree(['/login'], { queryParams: { returnUrl: state.url } });
};

/** Pages publiques (connexion, inscription) : un utilisateur connecté est renvoyé vers l'application. */
export const guestGuard: CanActivateFn = () => {
  const auth = inject(AuthStore);
  const router = inject(Router);
  if (!auth.isAuthenticated()) {
    return true;
  }
  return router.createUrlTree([auth.onboardingCompleted() ? '/dashboard' : '/onboarding']);
};

/** Tant que l'onboarding n'est pas terminé, l'utilisateur est renvoyé vers /onboarding. */
export const onboardingCompletedGuard: CanActivateFn = () => {
  const auth = inject(AuthStore);
  const router = inject(Router);
  if (!auth.isAuthenticated()) {
    return router.createUrlTree(['/login']);
  }
  return auth.onboardingCompleted() ? true : router.createUrlTree(['/onboarding']);
};

/** Réservé au rôle ADMIN. */
export const adminGuard: CanActivateFn = () => {
  const auth = inject(AuthStore);
  const router = inject(Router);
  return auth.isAdmin() ? true : router.createUrlTree(['/dashboard']);
};
