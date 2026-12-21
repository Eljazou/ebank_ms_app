import { HttpErrorResponse } from '@angular/common/http';

/** Message lisible à partir d'une erreur d'API (ProblemDetail renvoyé par les services). */
export function apiError(err: unknown, fallback: string): string {
  if (err instanceof HttpErrorResponse) {
    if (err.status === 0) return 'Service injoignable. Vérifiez que le gateway et le service sont démarrés.';
    if (err.status === 403) return 'Accès refusé pour votre profil.';
    const detail = err.error?.detail;
    if (typeof detail === 'string' && detail) return detail;
  }
  return fallback;
}
