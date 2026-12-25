import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';

@Component({
  selector: 'app-error-page',
  imports: [RouterLink],
  template: `<section class="feature-page error-page">
    <div class="panel error-card">
      <span class="error-icon"><i class="bi" [class.bi-signpost-split]="!forbidden" [class.bi-shield-lock]="forbidden" aria-hidden="true"></i></span>
      <p class="eyebrow">{{ forbidden ? 'ACCÈS RESTREINT' : 'PAGE INTROUVABLE' }}</p>
      <h1>{{ forbidden ? 'Cet espace est réservé.' : 'Cette page n’existe pas.' }}</h1>
      <p>{{ forbidden ? 'Votre compte ne dispose pas du rôle nécessaire pour consulter cette page.' : 'L’adresse demandée ne correspond à aucune page de l’application.' }}</p>
      <a routerLink="/accounts" class="button button-primary"><i class="bi bi-arrow-left" aria-hidden="true"></i>Retour à l’accueil</a>
    </div>
  </section>`,
  styles: `
    .error-page { min-height: 65vh; display: grid; place-items: center; }
    .error-card { width: min(530px, 100%); padding: 44px 30px; text-align: center; }
    .error-icon { width: 60px; height: 60px; display: grid; place-items: center; margin: 0 auto 22px; border-radius: 17px; color: var(--accent); background: var(--accent-soft); font-size: 25px; }
    .error-card h1 { margin: 0 0 10px; font-size: clamp(23px, 2.6vw, 32px); font-weight: 800; letter-spacing: -.05em; }
    .error-card > p:not(.eyebrow) { max-width: 390px; margin: 0 auto 23px; color: var(--muted); font-size: 12px; line-height: 1.7; }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ErrorPage {
  readonly forbidden = inject(ActivatedRoute).snapshot.data['status'] === 'forbidden';
}
