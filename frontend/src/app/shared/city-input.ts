import { Component, inject, input, model, signal } from '@angular/core';
import { CityOption, GeoService } from '../core/geo';

let seq = 0;

/** Ville avec suggestions des villes réelles du pays sélectionné (GeoNames). La saisie libre reste possible. */
@Component({
  selector: 'app-city-input',
  template: `
    <div class="combo" (focusout)="onFocusOut($event)">
      <input
        [id]="inputId()"
        type="text"
        role="combobox"
        autocomplete="off"
        aria-autocomplete="list"
        [attr.aria-expanded]="open()"
        [attr.aria-controls]="listId"
        [attr.aria-activedescendant]="open() && results().length ? listId + '-' + active() : null"
        [placeholder]="country() ? 'Rechercher une ville…' : 'Choisissez d\\'abord un pays'"
        [value]="value() ?? ''"
        (focus)="search(value() ?? '')"
        (input)="onInput($any($event.target).value)"
        (keydown)="onKey($event)"
      />
      @if (open() && results().length) {
        <ul class="combo-list" role="listbox" [id]="listId">
          @for (c of results(); track c.id; let i = $index) {
            <li
              role="option"
              [id]="listId + '-' + i"
              [class.active]="i === active()"
              (mousedown)="$event.preventDefault(); choose(c)"
              (mouseenter)="active.set(i)"
            >
              <span>{{ c.name }}</span>
              <span class="muted combo-extra">{{ c.region }}</span>
            </li>
          }
        </ul>
      }
    </div>
  `,
})
export class CityInput {
  private readonly geo = inject(GeoService);
  readonly value = model<string | null>(null);
  /** Code pays ISO utilisé pour filtrer les villes. */
  readonly country = input<string | null>(null);
  readonly inputId = input(`city-${++seq}`);

  protected readonly listId = `city-list-${++seq}`;
  protected readonly open = signal(false);
  protected readonly results = signal<CityOption[]>([]);
  protected readonly active = signal(0);
  private timer: ReturnType<typeof setTimeout> | undefined;
  private requestId = 0;

  protected onInput(v: string): void {
    this.value.set(v);
    clearTimeout(this.timer);
    this.timer = setTimeout(() => this.search(v), 200);
  }

  protected search(q: string): void {
    const id = ++this.requestId;
    this.geo.cities(this.country(), q).subscribe({
      next: (list) => {
        if (id !== this.requestId) return;
        this.results.set(list);
        this.active.set(0);
        this.open.set(true);
      },
      error: () => this.results.set([]),
    });
  }

  protected onKey(e: KeyboardEvent): void {
    const n = this.results().length;
    if (!this.open() || !n) return;
    if (e.key === 'ArrowDown' || e.key === 'ArrowUp') {
      e.preventDefault();
      this.active.set((this.active() + (e.key === 'ArrowDown' ? 1 : n - 1)) % n);
    } else if (e.key === 'Enter') {
      e.preventDefault();
      this.choose(this.results()[this.active()]);
    } else if (e.key === 'Escape') {
      this.open.set(false);
    }
  }

  protected choose(c: CityOption): void {
    this.value.set(c.name);
    this.open.set(false);
  }

  protected onFocusOut(e: FocusEvent): void {
    const next = e.relatedTarget as Node | null;
    if (!next || !(e.currentTarget as HTMLElement).contains(next)) this.open.set(false);
  }
}
