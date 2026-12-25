export const environment = {
  production: false,
  apiBaseUrl: 'http://localhost:9999',
  auth: { enabled: false, url: 'http://localhost:8181', realm: 'ebank', clientId: 'ebank-angular' },
} as const;
