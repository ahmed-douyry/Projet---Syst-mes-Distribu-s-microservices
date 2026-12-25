import { registerLocaleData } from '@angular/common';
import localeFr from '@angular/common/locales/fr';
import { bootstrapApplication } from '@angular/platform-browser';
import { appConfig } from './app/app.config';
import { App } from './app/app';
import { AuthSession } from './app/services/auth-session';

registerLocaleData(localeFr);

const auth = new AuthSession();
auth
  .init()
  .then(() =>
    bootstrapApplication(App, {
      ...appConfig,
      providers: [...(appConfig.providers ?? []), { provide: AuthSession, useValue: auth }],
    }),
  )
  .catch((err) => console.error(err));
