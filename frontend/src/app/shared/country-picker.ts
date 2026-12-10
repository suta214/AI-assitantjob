import { Component, computed, input, model, signal } from '@angular/core';
import { COUNTRIES, CountryOption, countryByCode, searchCountries } from '../core/geo';

let seq = 0;

/** Liste déroulante de tous les pays du monde, avec drapeaux et recherche (clavier et souris). */
@Component({
  selector: 'app-country-picker',
  template: `
    <div class="combo" (focusout)="onFocusOut($event)">
      @if (selected(); as s) {
        <img class="flag combo-flag" [src]="flag(s.code)" alt="" width="20" height="15" />
      }
      <input
        [id]="inputId()"
        type="text"
        role="combobox"
        autocomplete="off"
        aria-autocomplete="list"
        [class.with-flag]="!!selected()"
        [attr.aria-expanded]="open()"
        [attr.aria-controls]="listId"
        [attr.aria-activedescendant]="open() && filtered().length ? listId + '-' + active() : null"
        [placeholder]="open() && selected() ? display(selected()) : placeholder()"
        [value]="open() ? query() : display(selected())"
        (focus)="openList($event)"
        (click)="openList($event)"
        (input)="onInput($any($event.target).value)"
        (keydown)="onKey($event)"
      />
      @if (open()) {
        <ul class="combo-list" role="listbox" [id]="listId">
          @if (allowEmpty()) {
            <li role="option" class="muted" (mousedown)="$event.preventDefault(); choose(null)">— Aucun —</li>
          }
          @for (c of filtered(); track c.code; let i = $index) {
            <li
              role="option"
              [id]="listId + '-' + i"
              [class.active]="i === active()"
              [attr.aria-selected]="c.code === value()"
              (mousedown)="$event.preventDefault(); choose(c)"
              (mouseenter)="active.set(i)"
            >
              <img class="flag" [src]="flag(c.code)" alt="" width="20" height="15" loading="lazy" />
              <span>{{ c.name }}</span>
              @if (phoneMode() && c.phone) {
                <span class="muted combo-extra">+{{ c.phone }}</span>
              }
            </li>
          } @empty {
            <li class="muted">Aucun pays trouvé</li>
          }
        </ul>
      }
    </div>
  `,
})
export class CountryPicker {
  /** Code ISO 3166-1 alpha-2 (ex. « MA »). */
  readonly value = model<string | null>(null);
  readonly inputId = input(`country-${++seq}`);
  readonly placeholder = input('Rechercher un pays…');
  /** Affiche l'indicatif téléphonique (+212) et ne propose que les pays qui en ont un. */
  readonly phoneMode = input(false);
  readonly allowEmpty = input(false);

  protected readonly listId = `country-list-${++seq}`;
  protected readonly open = signal(false);
  protected readonly query = signal('');
  protected readonly active = signal(0);
  protected readonly selected = computed(() => countryByCode(this.value()));
  protected readonly filtered = computed(() =>
    searchCountries(this.query(), this.phoneMode() ? COUNTRIES.filter((c) => c.phone) : COUNTRIES),
  );

  protected flag(code: string): string {
    return `/flags/${code.toLowerCase()}.svg`;
  }

  protected display(c: CountryOption | undefined): string {
    if (!c) return '';
    return this.phoneMode() ? `+${c.phone}` : c.name;
  }

  protected openList(event?: Event): void {
    if (this.open()) return;
    // Vide le champ tout de suite (sans attendre le rafraichissement) pour que la frappe remplace la valeur.
    const el = event?.target as HTMLInputElement | undefined;
    if (el) el.value = '';
    this.query.set('');
    const i = this.filtered().findIndex((c) => c.code === this.value());
    this.active.set(Math.max(0, i));
    this.open.set(true);
    if (i > 0) queueMicrotask(() => document.getElementById(`${this.listId}-${i}`)?.scrollIntoView({ block: 'center' }));
  }

  protected onInput(v: string): void {
    this.query.set(v);
    this.active.set(0);
    this.open.set(true);
  }

  protected onKey(e: KeyboardEvent): void {
    const n = this.filtered().length;
    if (e.key === 'ArrowDown' || e.key === 'ArrowUp') {
      e.preventDefault();
      if (!this.open()) return this.openList(e);
      this.active.set((this.active() + (e.key === 'ArrowDown' ? 1 : n - 1)) % Math.max(n, 1));
      document.getElementById(`${this.listId}-${this.active()}`)?.scrollIntoView({ block: 'nearest' });
    } else if (e.key === 'Enter' && this.open()) {
      e.preventDefault();
      const c = this.filtered()[this.active()];
      if (c) this.choose(c);
    } else if (e.key === 'Escape') {
      this.open.set(false);
    }
  }

  protected choose(c: CountryOption | null): void {
    this.value.set(c?.code ?? null);
    this.open.set(false);
  }

  protected onFocusOut(e: FocusEvent): void {
    const next = e.relatedTarget as Node | null;
    if (!next || !(e.currentTarget as HTMLElement).contains(next)) this.open.set(false);
  }
}
