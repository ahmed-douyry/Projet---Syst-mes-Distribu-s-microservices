declare global {
  interface Window { __EBANK_CONFIG__?: { apiBaseUrl: string; authUrl: string; authRealm: string; authClientId: string } }
}
const config = window.__EBANK_CONFIG__;
export const environment = {
  production: true,
  apiBaseUrl: config?.apiBaseUrl ?? 'http://localhost:9999',
  auth: { enabled: true, url: config?.authUrl ?? 'http://localhost:8181', realm: config?.authRealm ?? 'ebank', clientId: config?.authClientId ?? 'ebank-angular' },
};
