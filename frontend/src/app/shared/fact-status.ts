import { Component, input, model } from '@angular/core';
import { FactStatus } from '../core/models';

let factSeq = 0;

/** Bascule accessible Confirmé / À vérifier pour un fait du profil (groupe de boutons radio). */
@Component({
  selector: 'app-fact-status',
  template: `
    <fieldset class="fact">
      <legend class="visually-hidden">Statut : {{ label() }}</legend>
      <span class="fact-title" aria-hidden="true">Statut</span>
      <label [class.on]="status() === 'CONFIRMED'">
        <input type="radio" [name]="name" value="CONFIRMED" [checked]="status() === 'CONFIRMED'" (change)="status.set('CONFIRMED')" />
        Confirmé
      </label>
      <label [class.on]="status() === 'UNKNOWN'">
        <input type="radio" [name]="name" value="UNKNOWN" [checked]="status() === 'UNKNOWN'" (change)="status.set('UNKNOWN')" />
        À vérifier
      </label>
    </fieldset>
  `,
  styles: `
    .fact { display: inline-flex; gap: 0.25rem; align-items: center; border: none; padding: 0; margin: 0; flex-wrap: wrap; }
    .fact-title { font-size: 0.8rem; color: var(--muted); font-weight: 600; margin-right: 0.25rem; }
    label {
      display: inline-flex; align-items: center; gap: 0.3rem; font-size: 0.85rem; font-weight: 600;
      border: 1px solid var(--border); border-radius: 999px; padding: 0.15rem 0.6rem; cursor: pointer; background: #fff;
    }
    label.on { background: var(--accent-soft); border-color: var(--accent); color: var(--navy); }
    input { margin: 0; width: 0.95rem; height: 0.95rem; }
  `,
})
export class FactStatusToggle {
  readonly label = input('');
  readonly status = model<FactStatus>('UNKNOWN');
  protected readonly name = `fact-${++factSeq}`;
}
