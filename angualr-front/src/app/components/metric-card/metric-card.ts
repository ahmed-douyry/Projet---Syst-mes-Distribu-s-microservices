import { ChangeDetectionStrategy, Component, input } from '@angular/core';

@Component({
  selector: 'app-metric-card',
  template: `<article class="metric-card panel h-full" [class.metric-featured]="featured()">
    <div class="metric-top">
      <span class="metric-icon"><i [class]="'bi ' + icon()" aria-hidden="true"></i></span>
      <i class="bi bi-arrow-up-right metric-arrow" aria-hidden="true"></i>
    </div>
    <div>
      <h2>{{ label() }}</h2>
      @if (loading()) { <span class="skeleton metric-skeleton" role="status" [attr.aria-label]="'Chargement de ' + label()"></span> }
      @else { <p class="metric-value">{{ value() }}</p> }
      <p class="metric-description">{{ description() }}</p>
    </div>
  </article>`,
  styles: `
    :host { display: block; min-width: 0; }
    .metric-card { min-height: 208px; padding: 20px; display: flex; flex-direction: column; justify-content: space-between; transition: transform .2s, box-shadow .2s; }
    .metric-card:hover { transform: translateY(-3px); box-shadow: var(--shadow-md); }
    .metric-top { display: flex; align-items: start; justify-content: space-between; }
    .metric-icon { display: grid; place-items: center; width: 33px; height: 33px; border-radius: 10px; background: var(--accent-soft); color: var(--accent); font-size: 16px; }
    .metric-arrow { color: var(--border-strong); font-size: 13px; }
    h2 { margin: 0 0 6px; color: var(--muted); font-size: 11px; font-weight: 700; }
    .metric-value { font-size: clamp(22px, 2.1vw, 30px); font-weight: 800; letter-spacing: -.055em; line-height: 1.28; margin: 0 0 6px; overflow-wrap: anywhere; font-variant-numeric: tabular-nums; }
    .metric-description { font-size: 9px; line-height: 1.5; margin: 0; color: var(--muted); }
    .metric-skeleton { width: 70%; height: 28px; margin: 8px 0; }
    .metric-featured { background: var(--accent-soft); border-color: var(--accent-line); }
    @media (max-width: 1400px) { .metric-card { min-height: 160px; } }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class MetricCard {
  readonly label = input.required<string>();
  readonly value = input.required<string>();
  readonly description = input.required<string>();
  readonly icon = input.required<string>();
  readonly featured = input(false);
  readonly loading = input(false);
}
