import { Component, effect, input, model, signal, untracked } from '@angular/core';
import { countryByCode, countryOfPhone } from '../core/geo';
import { CountryPicker } from './country-picker';

/** Téléphone international : indicatif choisi dans la liste des pays (avec drapeau) + numéro. Valeur « +212 600000000 ». */
@Component({
  selector: 'app-phone-input',
  imports: [CountryPicker],
  template: `
    <div class="phone-input">
      <app-country-picker
        class="phone-dial"
        [value]="dial()"
        (valueChange)="setDial($event)"
        [phoneMode]="true"
        [inputId]="inputId() + '-dial'"
        placeholder="Indicatif"
      />
      <input
        [id]="inputId()"
        type="tel"
        autocomplete="tel-national"
        inputmode="tel"
        [value]="local()"
        (input)="setLocal($any($event.target).value)"
        placeholder="6 12 34 56 78"
      />
    </div>
  `,
})
export class PhoneInput {
  readonly value = model<string | null>(null);
  /** Pays proposé par défaut (pays de résidence). */
  readonly defaultCountry = input<string | null>(null);
  readonly inputId = input('phone');

  protected readonly dial = signal<string | null>(null);
  protected readonly local = signal('');
  private lastEmitted: string | null | undefined;

  constructor() {
    effect(() => {
      const v = this.value();
      const def = this.defaultCountry();
      untracked(() => {
        if (v === this.lastEmitted) {
          if (!this.dial() && def) this.dial.set(def);
          return;
        }
        const raw = (v ?? '').trim();
        const c = countryOfPhone(raw, def);
        if (c) {
          this.dial.set(c.code);
          this.local.set(raw.replace(/\s+/g, ' ').replace(new RegExp(`^\\+\\s*${c.phone}\\s*`), ''));
        } else {
          this.dial.set(this.dial() ?? def);
          // Numéro national : on retire le 0 initial lorsqu'un indicatif sera ajouté.
          this.local.set(raw);
        }
      });
    });
  }

  protected setDial(code: string | null): void {
    this.dial.set(code);
    this.emit();
  }

  protected setLocal(v: string): void {
    this.local.set(v);
    this.emit();
  }

  private emit(): void {
    const local = this.local().trim();
    const c = countryByCode(this.dial());
    let out: string | null;
    if (!local) out = null;
    else if (local.startsWith('+') || !c?.phone) out = local;
    else out = `+${c.phone} ${local.replace(/^0+/, '')}`;
    this.lastEmitted = out;
    this.value.set(out);
  }
}
