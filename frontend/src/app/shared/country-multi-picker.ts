import { Component, computed, input, model, signal } from '@angular/core';
import { COUNTRIES, CountryOption, countryByCode, searchCountries } from '../core/geo';

let seq = 0;

/**
 * Sélection multiple de pays parmi tous les pays du monde, avec drapeaux et recherche.
 * Les pays choisis s'affichent en puces (×  pour retirer) ; la liste se filtre en tapant.
 */
@Component({
  selector: 'app-country-multi-picker',
  template: `
    <div class="field">
      <label [for]="inputId()">{{ label() }}</label>
      @if (hint()) {
        <span class="hint" [id]="inputId() + '-hint'">{{ hint() }}</span>
      }
      <div class="cmp-box">
        @if (chosen().length) {
          <ul class="cmp-chips" [attr.aria-label]="'Pays choisis : ' + label()">
            @for (c of chosen(); track c.code) {
              <li class="cmp-chip">
                <img class="flag" [src]="flag(c.code)" alt="" width="20" height="15" />
                <span>{{ c.name }}</span>
                <button type="button" class="cmp-remove" (click)="remove(c.code)" [attr.aria-label]="'Retirer ' + c.name">
                  <span aria-hidden="true">×</span>
                </button>
              </li>
            }
          </ul>
        }
        <div class="combo" (focusout)="onFocusOut($event)">
          <input
            [id]="inputId()"
            type="text"
            role="combobox"
            autocomplete="off"
            aria-autocomplete="list"
            [attr.aria-describedby]="hint() ? inputId() + '-hint' : null"
            [attr.aria-expanded]="open()"
            [attr.aria-controls]="listId"
            [attr.aria-activedescendant]="open() && filtered().length ? listId + '-' + active() : null"
            [placeholder]="placeholder()"
            [value]="query()"
            (focus)="open.set(true)"
            (click)="open.set(true)"
            (input)="onInput($any($event.target).value)"
            (keydown)="onKey($event)"
          />
          @if (open()) {
            <ul class="combo-list" role="listbox" [id]="listId" aria-multiselectable="true">
              @for (c of filtered(); track c.code; let i = $index) {
                <li
                  role="option"
                  [id]="listId + '-' + i"
                  [class.active]="i === active()"
                  aria-selected="false"
                  (mousedown)="$event.preventDefault(); add(c)"
                  (mouseenter)="active.set(i)"
                >
                  <img class="flag" [src]="flag(c.code)" alt="" width="20" height="15" loading="lazy" />
                  <span>{{ c.name }}</span>
                </li>
              } @empty {
                <li class="muted">Aucun pays trouvé</li>
              }
            </ul>
          }
        </div>
      </div>
    </div>
  `,
  styles: `
    .cmp-box { border: 1px solid #8a94a3; border-radius: 6px; padding: 0.4rem; background: #fff; }
    .cmp-chips { list-style: none; margin: 0 0 0.4rem; padding: 0; display: flex; flex-wrap: wrap; gap: 0.35rem; }
    .cmp-chip {
      display: inline-flex; align-items: center; gap: 0.35rem;
      background: var(--accent-soft); color: var(--navy); border: 1px solid #9fcfcf;
      border-radius: 999px; padding: 0.1rem 0.25rem 0.1rem 0.5rem; font-size: 0.875rem; font-weight: 600;
    }
    .cmp-chip .flag { border-radius: 2px; }
    .cmp-remove {
      border: none; background: none; cursor: pointer; font-size: 1.1rem; line-height: 1;
      color: var(--navy); border-radius: 50%; width: 1.6rem; height: 1.6rem;
    }
    .cmp-remove:hover { background: #c9e6e6; }
    .combo input { border-color: var(--border); }
  `,
})
export class CountryMultiPicker {
  readonly label = input.required<string>();
  readonly hint = input('');
  readonly placeholder = input('Rechercher et ajouter un pays…');
  readonly inputId = input(`country-multi-${++seq}`);
  /** Codes ISO 3166-1 alpha-2 (ex. ["MA", "DE"]). */
  readonly values = model<string[]>([]);

  protected readonly listId = `country-multi-list-${++seq}`;
  protected readonly open = signal(false);
  protected readonly query = signal('');
  protected readonly active = signal(0);

  /** Pays choisis ; un code inconnu reste affiché (avec son code) pour ne rien perdre. */
  protected readonly chosen = computed(() =>
    (this.values() ?? []).map((code) => countryByCode(code) ?? ({ code, name: code } as CountryOption)),
  );
  protected readonly filtered = computed(() => {
    const taken = new Set(this.values() ?? []);
    return searchCountries(this.query(), COUNTRIES).filter((c) => !taken.has(c.code));
  });

  protected flag(code: string): string {
    return `/flags/${code.toLowerCase()}.svg`;
  }

  protected onInput(v: string): void {
    this.query.set(v);
    this.active.set(0);
    this.open.set(true);
  }

  protected add(c: CountryOption): void {
    const current = this.values() ?? [];
    if (!current.includes(c.code)) this.values.set([...current, c.code]);
    this.query.set('');
    this.active.set(0);
  }

  protected remove(code: string): void {
    this.values.set((this.values() ?? []).filter((v) => v !== code));
  }

  protected onKey(e: KeyboardEvent): void {
    const n = this.filtered().length;
    if (e.key === 'ArrowDown' || e.key === 'ArrowUp') {
      e.preventDefault();
      if (!this.open()) return this.open.set(true);
      this.active.set((this.active() + (e.key === 'ArrowDown' ? 1 : n - 1)) % Math.max(n, 1));
      document.getElementById(`${this.listId}-${this.active()}`)?.scrollIntoView({ block: 'nearest' });
    } else if (e.key === 'Enter') {
      e.preventDefault();
      const c = this.open() ? this.filtered()[this.active()] : undefined;
      if (c) this.add(c);
    } else if (e.key === 'Backspace' && !this.query() && this.values()?.length) {
      this.values.set(this.values().slice(0, -1));
    } else if (e.key === 'Escape') {
      this.open.set(false);
    }
  }

  protected onFocusOut(e: FocusEvent): void {
    const next = e.relatedTarget as Node | null;
    if (!next || !(e.currentTarget as HTMLElement).contains(next)) {
      this.open.set(false);
      this.query.set('');
    }
  }
}
