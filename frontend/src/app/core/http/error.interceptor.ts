import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { ProblemDetail } from '../models';
import { AuthStore } from '../auth.store';
import { ToastService } from '../toast.service';
import { SKIP_AUTH_REDIRECT, SKIP_ERROR_TOAST } from './context';

const STATUS_MESSAGES: Record<number, string> = {
  0: 'Le serveur est injoignable. Vérifiez votre connexion puis réessayez.',
  400: 'Certaines données sont invalides.',
  403: "Vous n'avez pas l'autorisation d'effectuer cette action.",
  404: 'Ressource introuvable.',
  409: "Conflit : l'état de la ressource a changé. Rechargez la page.",
  413: 'Le fichier est trop volumineux (10 Mo maximum).',
  415: 'Type de fichier non pris en charge.',
  422: 'Action refusée par une règle métier.',
  429: 'Trop de requêtes ou quota atteint. Réessayez plus tard.',
  500: 'Erreur interne du serveur. Réessayez plus tard.',
};

const STATUS_TITLES: Record<number, string> = {
  0: 'Connexion impossible',
  400: 'Données invalides',
  403: 'Accès refusé',
  404: 'Introuvable',
  409: 'Conflit',
  413: 'Fichier trop volumineux',
  415: 'Format non pris en charge',
  422: 'Action impossible',
  429: 'Limite atteinte',
};

/** Extrait un ProblemDetail (application/problem+json) d'une erreur HTTP, si présent. */
export function problemOf(error: unknown): ProblemDetail | null {
  if (!(error instanceof HttpErrorResponse)) return null;
  const body: unknown = error.error;
  if (body && typeof body === 'object' && ('detail' in body || 'title' in body || 'code' in body)) {
    return body as ProblemDetail;
  }
  if (typeof body === 'string' && body.trim().startsWith('{')) {
    try {
      return JSON.parse(body) as ProblemDetail;
    } catch {
      return null;
    }
  }
  return null;
}

const FIELD_LABELS: Record<string, string> = {
  fullName: 'Nom complet', headline: 'Titre', email: 'Email', phone: 'Téléphone', city: 'Ville',
  country: 'Pays', summary: 'Résumé', skills: 'Compétence', languages: 'Langue', experiences: 'Expérience',
  education: 'Formation', workAuthorizations: 'Autorisation de travail', title: 'intitulé', company: 'entreprise',
  location: 'lieu', startDate: 'date de début', endDate: 'date de fin', description: 'description',
  degree: 'diplôme', school: 'établissement', field: 'spécialité', year: 'année', name: 'nom', code: 'langue',
  level: 'niveau', status: 'statut', note: 'note', availability: 'Disponibilité', mobility: 'Mobilité',
  salaryExpectation: 'Salaire souhaité', experienceYears: "Années d'expérience", password: 'Mot de passe',
};

/** « experiences[1].title » → « Expérience n°2 — intitulé ». */
export function fieldLabel(path: string): string {
  return path
    .split('.')
    .map((part) => {
      const m = /^(\w+)(?:\[(\d+)\])?$/.exec(part);
      if (!m) return part;
      const label = FIELD_LABELS[m[1]] ?? m[1];
      return m[2] != null ? `${label} n°${Number(m[2]) + 1}` : label;
    })
    .join(' — ');
}

/** Message lisible pour une erreur HTTP : `detail` du ProblemDetail, sinon message générique. */
export function errorMessage(error: unknown): string {
  const problem = problemOf(error);
  if (problem?.errors && Object.keys(problem.errors).length) {
    const list = Object.entries(problem.errors).map(([k, v]) => `${fieldLabel(k)} : ${v}`);
    return `Champs à corriger : ${list.join(' ; ')}`;
  }
  if (problem?.detail) return problem.detail;
  if (error instanceof HttpErrorResponse) {
    return STATUS_MESSAGES[error.status] ?? `Erreur inattendue (${error.status}).`;
  }
  return 'Erreur inattendue.';
}

/**
 * - 401 : vide la session locale et redirige vers /login (sauf requêtes marquées SKIP_AUTH_REDIRECT).
 * - autres erreurs : affiche le `detail` du ProblemDetail dans un toast (sauf SKIP_ERROR_TOAST).
 */
export const errorInterceptor: HttpInterceptorFn = (req, next) => {
  const router = inject(Router);
  const toasts = inject(ToastService);
  const auth = inject(AuthStore);

  return next(req).pipe(
    catchError((error: unknown) => {
      if (error instanceof HttpErrorResponse) {
        if (error.status === 401) {
          if (!req.context.get(SKIP_AUTH_REDIRECT)) {
            auth.clear();
            const current = router.url;
            if (!current.startsWith('/login')) {
              void router.navigate(['/login'], {
                queryParams: current && current !== '/' ? { returnUrl: current } : {},
              });
            }
          }
        } else if (!req.context.get(SKIP_ERROR_TOAST)) {
          const problem = problemOf(error);
          const title = STATUS_TITLES[error.status] ?? 'Erreur';
          toasts.error(title, errorMessage(error), problem?.correlationId ?? error.headers?.get('X-Correlation-Id') ?? undefined);
        }
      }
      return throwError(() => error);
    }),
  );
};
