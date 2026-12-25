import { computed, Injectable, signal } from '@angular/core';
import type Keycloak from 'keycloak-js';
import { environment } from '../../environments/environment';

export type BankRole = 'CLIENT' | 'CONSEILLER' | 'ADMIN';

@Injectable({ providedIn: 'root' })
export class AuthSession {
  private adapter?: Keycloak;
  readonly enabled = environment.auth.enabled;
  readonly authenticated = signal(false);
  readonly available = signal(true);
  readonly displayName = signal('');
  readonly roles = signal<readonly string[]>([]);
  readonly isClient = computed(() => this.roles().includes('CLIENT'));
  readonly isAdvisor = computed(() => this.roles().includes('CONSEILLER'));
  readonly isAdmin = computed(() => this.roles().includes('ADMIN'));

  async init(): Promise<void> {
    if (!this.enabled) return;
    try {
      const { default: KeycloakAdapter } = await import('keycloak-js');
      this.adapter = new KeycloakAdapter({
        url: environment.auth.url,
        realm: environment.auth.realm,
        clientId: environment.auth.clientId,
      });
      const authenticated = await this.adapter.init({
        onLoad: 'check-sso',
        scope: 'openid profile email',
        pkceMethod: 'S256',
        checkLoginIframe: false,
        messageReceiveTimeout: 3000,
      });
      this.authenticated.set(authenticated);
      this.syncIdentity();
    } catch {
      this.available.set(false);
      this.authenticated.set(false);
    }
  }

  async login(): Promise<void> {
    if (!this.enabled) return;
    await this.adapter?.login({ redirectUri: window.location.href });
  }

  async logout(): Promise<void> {
    if (!this.enabled) return;
    await this.adapter?.logout({ redirectUri: window.location.origin });
  }

  async token(): Promise<string | null> {
    if (!this.enabled || !this.authenticated() || !this.adapter) return null;
    try {
      await this.adapter.updateToken(30);
      this.syncIdentity();
      return this.adapter.token ?? null;
    } catch {
      this.authenticated.set(false);
      this.roles.set([]);
      return null;
    }
  }

  hasRole(role: BankRole): boolean {
    return this.roles().includes(role);
  }

  private syncIdentity(): void {
    const token = this.adapter?.tokenParsed;
    this.roles.set(token?.realm_access?.roles ?? []);
    this.displayName.set(
      typeof token?.['name'] === 'string'
        ? token['name']
        : typeof token?.['preferred_username'] === 'string'
          ? token['preferred_username']
          : '',
    );
  }
}
