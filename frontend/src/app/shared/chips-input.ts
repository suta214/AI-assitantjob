import { Component, computed, input, model, signal } from '@angular/core';

let chipsSeq = 0;

/**
 * Saisie de listes de valeurs sous forme de « puces ».
 * Entrée ou virgule pour ajouter ; bouton × (ou Retour arrière sur champ vide) pour retirer.
 */
@Component({
  selector: 'app-chips-input',
  template: `
    <div class="field">
      <label [for]="inputId">{{ label() }}</label>
      @if (hint()) {
        <span class="hint" [id]="inputId + '-hint'">{{ hint() }}</span>
      }
      <div class="chips" role="group" [attr.aria-label]="label()">
        <ul class="chip-list" [attr.aria-label]="'Valeurs : ' + label()">
          @for (v of values(); track v) {
            <li class="chip">
              <span>{{ display(v) }}</span>
              <button type="button" class="chip-remove" (click)="remove(v)" [attr.aria-label]="'Retirer ' + display(v)">
                <span aria-hidden="true">×</span>
              </button>
            </li>
          }
        </ul>
        <div class="chip-entry">
          <input
            type="text"
            [id]="inputId"
            [attr.list]="suggestions().length ? inputId + '-list' : null"
            [attr.aria-describedby]="hint() ? inputId + '-hint' : null"
            [attr.aria-invalid]="error() ? 'true' : null"
            [placeholder]="placeholder()"
            [value]="draft()"
            (input)="draft.set($any($event.target).value)"
            (keydown)="onKey($event)"
            (blur)="commit()"
          />
          <button type="button" class="btn btn-sm" (click)="commit()" [disabled]="!draft().trim()">Ajouter</button>
        </div>
        @if (suggestions().length) {
          <datalist [id]="inputId + '-list'">
            @for (s of suggestions(); track s.value) {
              <option [value]="s.value">{{ s.label }}</option>
            }
          </datalist>
        }
      </div>
      @if (error()) {
        <span class="field-error" role="alert">{{ error() }}</span>
      }
    </div>
  `,
  styles: `
    .chips { border: 1px solid #8a94a3; border-radius: 6px; padding: 0.4rem; background: #fff; }
    .chip-list { list-style: none; margin: 0; padding: 0; display: flex; flex-wrap: wrap; gap: 0.35rem; }
    .chip {
      display: inline-flex; align-items: center; gap: 0.25rem;
      background: var(--accent-soft); color: var(--navy); border: 1px solid #9fcfcf;
      border-radius: 999px; padding: 0.1rem 0.25rem 0.1rem 0.65rem; font-size: 0.875rem; font-weight: 600;
    }
    .chip-remove {
      border: none; background: none; cursor: pointer; font-size: 1.1rem; line-height: 1;
      color: var(--navy); border-radius: 50%; width: 1.6rem; height: 1.6rem;
    }
    .chip-remove:hover { background: #c9e6e6; }
    .chip-entry { display: flex; gap: 0.4rem; margin-top: 0.4rem; }
    .chip-entry input { border-color: var(--border); }
  `,
})
export class ChipsInput {
  readonly label = input.required<string>();
  readonly hint = input('');
  readonly placeholder = input('');
  readonly suggestions = input<{ value: string; label: string }[]>([]);
  /** `upper` / `lower` normalisent la casse (ex. codes pays ISO en majuscules). */
  readonly transform = input<'none' | 'upper' | 'lower'>('none');
  /** Expression régulière de validation optionnelle (ex. `^[A-Z]{2}$`). */
  readonly pattern = input<string | null>(null);
  readonly patternMessage = input('Valeur invalide.');

  readonly values = model<string[]>([]);

  protected readonly inputId = `chips-${++chipsSeq}`;
  protected readonly draft = signal('');
  protected readonly error = signal('');
  private readonly regex = computed(() => (this.pattern() ? new RegExp(this.pattern() as string) : null));

  protected display(v: string): string {
    const s = this.suggestions().find((x) => x.value === v);
    return s ? `${s.label} (${v})` : v;
  }

  protected onKey(event: KeyboardEvent): void {
    if (event.key === 'Enter' || event.key === ',') {
      event.preventDefault();
      this.commit();
    } else if (event.key === 'Backspace' && !this.draft() && this.values().length) {
      this.values.update((list) => list.slice(0, -1));
    }
  }

  commit(): void {
    const parts = this.draft()
      .split(',')
      .map((p) => p.trim())
      .filter(Boolean)
      .map((p) => (this.transform() === 'upper' ? p.toUpperCase() : this.transform() === 'lower' ? p.toLowerCase() : p));
    if (!parts.length) {
      this.error.set('');
      return;
    }
    const re = this.regex();
    const invalid = re ? parts.filter((p) => !re.test(p)) : [];
    if (invalid.length) {
      this.error.set(`${this.patternMessage()} (${invalid.join(', ')})`);
      return;
    }
    this.error.set('');
    const current = this.values() ?? [];
    const next = [...current];
    for (const p of parts) if (!next.includes(p)) next.push(p);
    this.values.set(next);
    this.draft.set('');
  }

  remove(v: string): void {
    this.values.update((list) => list.filter((x) => x !== v));
  }
}
