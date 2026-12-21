import { Injectable, computed, signal } from '@angular/core';
import Keycloak from 'keycloak-js';
import { KEYCLOAK_CONFIG } from './keycloak.config';

export type Role = 'CLIENT' | 'CONSEILLER';

export interface CurrentUser {
  username: string;
  name: string;
  roles: Role[];
}

/**
 * Connexion Keycloak (OpenID Connect, code + PKCE).
 * L'utilisateur est redirigé vers la page de connexion Keycloak au démarrage de l'application.
 * Les rôles affichés ici ne servent qu'à adapter l'interface : les droits sont appliqués par les API.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly keycloak = new Keycloak(KEYCLOAK_CONFIG);
  readonly user = signal<CurrentUser | null>(null);
  readonly isClient = computed(() => this.hasRole('CLIENT'));
  readonly isAdvisor = computed(() => this.hasRole('CONSEILLER'));

  async init(): Promise<void> {
    await this.keycloak.init({ onLoad: 'login-required', pkceMethod: 'S256', checkLoginIframe: false });
    const token = this.keycloak.tokenParsed ?? {};
    const roles = ((token['realm_access']?.roles ?? []) as string[])
      .filter((r): r is Role => r === 'CLIENT' || r === 'CONSEILLER');
    this.user.set({
      username: token['preferred_username'] ?? '',
      name: token['name'] ?? token['preferred_username'] ?? '',
      roles
    });
  }

  hasRole(role: Role): boolean {
    return this.user()?.roles.includes(role) ?? false;
  }

  /** Jeton d'accès valide (renouvelé s'il expire dans moins de 30 s). */
  async getToken(): Promise<string> {
    try {
      await this.keycloak.updateToken(30);
    } catch {
      await this.keycloak.login();
    }
    return this.keycloak.token ?? '';
  }

  logout(): Promise<void> {
    return this.keycloak.logout({ redirectUri: window.location.origin });
  }
}
