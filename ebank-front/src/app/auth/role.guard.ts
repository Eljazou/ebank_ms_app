import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService, Role } from './auth.service';

/** Masque les pages qui ne concernent pas le rôle connecté (l'API reste la vraie barrière). */
export const roleGuard = (role: Role): CanActivateFn => () => {
  const auth = inject(AuthService);
  return auth.hasRole(role) || inject(Router).createUrlTree(['/']);
};

/** Page d'accueil selon le rôle : espace client ou espace conseiller. */
export const homeRedirect: CanActivateFn = () => {
  const auth = inject(AuthService);
  const router = inject(Router);
  if (auth.hasRole('CONSEILLER')) return router.createUrlTree(['/advisor/credits']);
  if (auth.hasRole('CLIENT')) return router.createUrlTree(['/credits/mine']);
  return router.createUrlTree(['/no-access']);
};
