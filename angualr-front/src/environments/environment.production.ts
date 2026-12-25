export const environment = {
  production: true,
  apiBaseUrl: 'http://localhost:9999',
  auth: { enabled: true, url: 'http://localhost:8181', realm: 'ebank', clientId: 'ebank-angular' },
} as const;
