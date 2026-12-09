import { Component, input } from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  COMMON_COUNTRIES,
  COMMON_LANGUAGES,
  CONTRACT_TYPE_LABELS,
  CURRENCIES,
  REMOTE_POLICY_LABELS,
  SEARCH_FREQUENCY_LABELS,
} from '../../core/labels';
import { ContractType, Preferences, RemotePolicy, SearchFrequency } from '../../core/models';
import { ChipsInput } from '../../shared/chips-input';

/** Formulaire des préférences de recherche ; l'objet passé en entrée est modifié en place. */
@Component({
  selector: 'app-preferences-form',
  imports: [FormsModule, ChipsInput],
  template: `
    @let p = prefs();
    <fieldset>
      <legend>Postes et mots-clés</legend>
      <app-chips-input label="Postes recherchés" hint="Ex. Développeuse Java, Software Engineer" [(values)]="p.roles" />
      <app-chips-input label="Mots-clés" hint="Technologies ou domaines (ex. spring, angular)" [(values)]="p.keywords" transform="lower" />
      <app-chips-input label="Mots-clés exclus" hint="Les offres contenant ces mots sont écartées (ex. senior)" [(values)]="p.excludedKeywords" transform="lower" />
      <app-chips-input label="Entreprises exclues" [(values)]="p.excludedCompanies" />
    </fieldset>

    <fieldset>
      <legend>Localisation</legend>
      <app-chips-input
        label="Pays ciblés"
        hint="Codes ISO à deux lettres ; choisissez dans la liste ou saisissez un autre code."
        [(values)]="p.countries"
        [suggestions]="countrySuggestions"
        transform="upper"
        pattern="^[A-Z]{2}$"
        patternMessage="Code pays ISO à deux lettres attendu"
      />
      <app-chips-input label="Villes" [(values)]="p.cities" />
      <div class="field">
        <label for="pr-remote">Télétravail</label>
        <select id="pr-remote" [(ngModel)]="p.remotePolicy">
          @for (r of remotePolicies; track r[0]) {
            <option [ngValue]="r[0]">{{ r[1] }}</option>
          }
        </select>
      </div>
      <div class="check">
        <input id="pr-visa" type="checkbox" [(ngModel)]="p.needsVisaSponsorship" aria-describedby="pr-visa-hint" />
        <label for="pr-visa">J'ai besoin d'un parrainage de visa (sponsoring)</label>
      </div>
      <p class="hint" id="pr-visa-hint">
        Si coché, les offres excluant explicitement le sponsoring seront bloquées et celles qui ne le mentionnent pas seront signalées.
      </p>
    </fieldset>

    <fieldset>
      <legend>Types de contrat</legend>
      <div class="grid grid-2">
        @for (c of contractTypes; track c[0]) {
          <div class="check">
            <input type="checkbox" [id]="'ct-' + c[0]" [checked]="p.contractTypes.includes(c[0])" (change)="toggleContract(c[0], $any($event.target).checked)" />
            <label [for]="'ct-' + c[0]">{{ c[1] }}</label>
          </div>
        }
      </div>
    </fieldset>

    <fieldset>
      <legend>Langues et expérience</legend>
      <app-chips-input
        label="Langues de travail acceptées"
        hint="Codes ISO 639-1 (ex. fr, en, de)."
        [(values)]="p.languages"
        [suggestions]="languageSuggestions"
        transform="lower"
        pattern="^[a-z]{2,3}$"
        patternMessage="Code de langue attendu (2 ou 3 lettres)"
      />
      <div class="form-grid">
        <div class="field">
          <label for="pr-maxexp">Expérience maximale demandée (années)</label>
          <span class="hint" id="pr-maxexp-hint">Les offres exigeant davantage seront moins bien notées.</span>
          <input id="pr-maxexp" type="number" min="0" max="30" [(ngModel)]="p.maxExperienceYears" aria-describedby="pr-maxexp-hint" />
        </div>
      </div>
    </fieldset>

    <fieldset>
      <legend>Salaire</legend>
      <div class="form-grid">
        <div class="field">
          <label for="pr-minsal">Salaire minimum annuel brut</label>
          <input id="pr-minsal" type="number" min="0" step="500" [(ngModel)]="p.minSalary" />
        </div>
        <div class="field">
          <label for="pr-cur">Devise</label>
          <select id="pr-cur" [(ngModel)]="p.salaryCurrency">
            @for (c of currencies; track c) {
              <option [value]="c">{{ c }}</option>
            }
          </select>
        </div>
      </div>
    </fieldset>

    <fieldset>
      <legend>Recherche et seuils de décision</legend>
      <div class="form-grid cols-3">
        <div class="field">
          <label for="pr-freq">Fréquence de recherche</label>
          <select id="pr-freq" [(ngModel)]="p.searchFrequency">
            @for (f of frequencies; track f[0]) {
              <option [ngValue]="f[0]">{{ f[1] }}</option>
            }
          </select>
        </div>
        <div class="field">
          <label for="pr-prep">Seuil de préparation (score ≥)</label>
          <span class="hint" id="pr-prep-hint">Au-dessus : un dossier est préparé.</span>
          <input id="pr-prep" type="number" min="0" max="100" [(ngModel)]="p.prepareThreshold" aria-describedby="pr-prep-hint pr-thr-err" />
        </div>
        <div class="field">
          <label for="pr-rev">Seuil d'examen (score ≥)</label>
          <span class="hint" id="pr-rev-hint">Entre les deux seuils : offre à examiner ; en dessous : archivée.</span>
          <input id="pr-rev" type="number" min="0" max="100" [(ngModel)]="p.reviewThreshold" aria-describedby="pr-rev-hint pr-thr-err" />
        </div>
      </div>
      @if (thresholdError(p)) {
        <p id="pr-thr-err" class="field-error" role="alert">{{ thresholdError(p) }}</p>
      }
    </fieldset>
  `,
})
export class PreferencesForm {
  readonly prefs = input.required<Preferences>();

  protected readonly countrySuggestions = COMMON_COUNTRIES.map((c) => ({ value: c.code, label: c.name }));
  protected readonly languageSuggestions = COMMON_LANGUAGES.map((l) => ({ value: l.code, label: l.name }));
  protected readonly contractTypes = Object.entries(CONTRACT_TYPE_LABELS) as [ContractType, string][];
  protected readonly remotePolicies = Object.entries(REMOTE_POLICY_LABELS) as [RemotePolicy, string][];
  protected readonly frequencies = Object.entries(SEARCH_FREQUENCY_LABELS) as [SearchFrequency, string][];
  protected readonly currencies = CURRENCIES;

  protected toggleContract(type: ContractType, checked: boolean): void {
    const list = this.prefs().contractTypes;
    const idx = list.indexOf(type);
    if (checked && idx === -1) list.push(type);
    if (!checked && idx !== -1) list.splice(idx, 1);
  }

  thresholdError(p: Preferences): string {
    return preferencesError(p);
  }
}

/** Validation côté client des seuils (0–100, seuil d'examen <= seuil de préparation). */
export function preferencesError(p: Preferences): string {
  const inRange = (v: number) => typeof v === 'number' && v >= 0 && v <= 100;
  if (!inRange(p.prepareThreshold) || !inRange(p.reviewThreshold)) {
    return 'Les seuils doivent être compris entre 0 et 100.';
  }
  if (p.reviewThreshold > p.prepareThreshold) {
    return "Le seuil d'examen doit être inférieur ou égal au seuil de préparation.";
  }
  return '';
}
