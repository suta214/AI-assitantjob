import { Component, computed, input } from '@angular/core';
import { Decision } from '../core/models';

export type ScoreTone = 'success' | 'warning' | 'neutral' | 'danger';

/** Couleur du score : vert >= 75, ambre 60–74, gris < 60 ou absent, rouge si décision BLOCKED. */
export function scoreTone(score: number | null | undefined, decision?: Decision | null): ScoreTone {
  if (decision === 'BLOCKED') return 'danger';
  if (score === null || score === undefined) return 'neutral';
  if (score >= 75) return 'success';
  if (score >= 60) return 'warning';
  return 'neutral';
}

@Component({
  selector: 'app-score-badge',
  template: `<span class="badge badge-{{ tone() }}" [attr.aria-label]="ariaLabel()" [attr.title]="ariaLabel()">
    <span aria-hidden="true">{{ text() }}</span>
  </span>`,
})
export class ScoreBadge {
  readonly score = input<number | null | undefined>(null);
  readonly decision = input<Decision | null | undefined>(null);

  readonly tone = computed(() => scoreTone(this.score(), this.decision()));
  readonly blocked = computed(() => this.decision() === 'BLOCKED');

  readonly text = computed(() => {
    const s = this.score();
    if (this.blocked()) return s === null || s === undefined ? 'Bloquée' : `${Math.round(s)} · Bloquée`;
    return s === null || s === undefined ? '—' : `${Math.round(s)}`;
  });

  readonly ariaLabel = computed(() => {
    const s = this.score();
    const base = s === null || s === undefined ? 'Score non calculé' : `Score ${Math.round(s)} sur 100`;
    return this.blocked() ? `${base}, offre bloquée` : base;
  });
}
