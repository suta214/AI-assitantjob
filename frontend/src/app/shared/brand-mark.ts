import { Component, input } from '@angular/core';

/** Points de l'étoile à 8 branches (khatam) inscrite dans un carré de 24 × 24. */
export const STAR_POINTS = '12.00,1.00 15.22,4.22 19.78,4.22 19.78,8.78 23.00,12.00 19.78,15.22 19.78,19.78 15.22,19.78 12.00,23.00 8.78,19.78 4.22,19.78 4.22,15.22 1.00,12.00 4.22,8.78 4.22,4.22 8.78,4.22';

/** Logo OpportunityAI : étoile de zellige (khatam) safran et nom de l'application. */
@Component({
  selector: 'app-brand-mark',
  template: `
    <span class="bm" [class.bm-light]="tone() === 'light'">
      <svg class="bm-star" viewBox="0 0 24 24" aria-hidden="true" focusable="false">
        <polygon [attr.points]="star" />
      </svg>
      @if (withName()) {
        <span class="bm-name">Opportunity<span class="bm-ai">AI</span></span>
      }
    </span>
  `,
  styles: `
    .bm { display: inline-flex; align-items: center; gap: 0.55rem; color: var(--ink); }
    .bm-light { color: #fff; }
    .bm-star { width: 1.9em; height: 1.9em; flex: none; }
    .bm-star polygon { fill: var(--saffron); }
    .bm-name { font-family: var(--font-display); font-weight: 800; font-size: 1.2em; letter-spacing: -0.02em; line-height: 1; }
    .bm-ai { font-weight: 500; opacity: 0.8; margin-left: 0.08em; }
  `,
})
export class BrandMark {
  readonly tone = input<'light' | 'dark'>('dark');
  readonly withName = input(true);
  protected readonly star = STAR_POINTS;
}
