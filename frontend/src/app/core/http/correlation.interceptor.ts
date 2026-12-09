import { HttpInterceptorFn } from '@angular/common/http';
import { uuid } from '../util';

/** Ajoute un identifiant de corrélation unique à chaque requête vers l'API. */
export const correlationInterceptor: HttpInterceptorFn = (req, next) => {
  if (req.headers.has('X-Correlation-Id')) {
    return next(req);
  }
  return next(req.clone({ setHeaders: { 'X-Correlation-Id': uuid() } }));
};
