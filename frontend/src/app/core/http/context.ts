import { HttpContext, HttpContextToken } from '@angular/common/http';

/** Désactive le toast d'erreur global (l'appelant gère l'erreur lui-même). */
export const SKIP_ERROR_TOAST = new HttpContextToken<boolean>(() => false);

/** Désactive la redirection automatique vers /login sur 401. */
export const SKIP_AUTH_REDIRECT = new HttpContextToken<boolean>(() => false);

export function silent(): HttpContext {
  return new HttpContext().set(SKIP_ERROR_TOAST, true);
}
