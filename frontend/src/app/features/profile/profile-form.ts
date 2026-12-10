import { Component, input } from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  COMMON_COUNTRIES,
  CURRENCIES,
  LANGUAGE_LEVEL_LABELS,
  LANGUAGE_LEVELS,
  LANGUAGES,
  SKILL_LEVEL_LABELS,
  WORK_AUTH_LABELS,
} from '../../core/labels';
import { Language, Profile, SkillLevel, WorkAuthStatus } from '../../core/models';
import { CountryMultiPicker } from '../../shared/country-multi-picker';
import { CityInput } from '../../shared/city-input';
import { CountryPicker } from '../../shared/country-picker';
import { PhoneInput } from '../../shared/phone-input';
import { FactStatusToggle } from '../../shared/fact-status';

/**
 * Éditeur complet du profil candidat. Le profil passé en entrée est modifié en place :
 * la page parente se charge du chargement et de l'enregistrement.
 */
@Component({
  selector: 'app-profile-form',
  imports: [FormsModule, CountryMultiPicker, FactStatusToggle, CountryPicker, PhoneInput, CityInput],
  templateUrl: './profile-form.html',
  styles: `
    .item-head { display: flex; flex-wrap: wrap; gap: 0.5rem; align-items: center; justify-content: space-between; margin-bottom: 0.5rem; }
    .item-head h4 { margin: 0; font-size: 0.95rem; }
    .section-intro { margin-top: -0.25rem; }
  `,
})
export class ProfileForm {
  readonly profile = input.required<Profile>();

  protected readonly countries = COMMON_COUNTRIES;
  protected readonly currencies = CURRENCIES;
  protected readonly skillLevels = Object.entries(SKILL_LEVEL_LABELS) as [SkillLevel, string][];
  protected readonly languageLevels = LANGUAGE_LEVELS;
  protected readonly languageLevelLabels = LANGUAGE_LEVEL_LABELS;
  protected readonly workAuthStatuses = Object.entries(WORK_AUTH_LABELS) as [WorkAuthStatus, string][];
  protected readonly languageOptions = LANGUAGES;

  protected isKnownLanguage(code: string): boolean {
    return LANGUAGES.some((l) => l.code === code);
  }

  protected setLanguage(l: Language, code: string): void {
    l.code = code;
    l.name = LANGUAGES.find((x) => x.code === code)?.name ?? code;
  }

  protected addSkill(): void {
    this.profile().skills.push({ name: '', level: null, status: 'CONFIRMED' });
  }

  protected addLanguage(): void {
    this.profile().languages.push({ code: '', name: '', level: null, certified: false, status: 'CONFIRMED' });
  }

  protected addExperience(): void {
    this.profile().experiences.push({
      title: '',
      company: '',
      location: '',
      startDate: null,
      endDate: null,
      description: '',
      status: 'CONFIRMED',
    });
  }

  protected addEducation(): void {
    this.profile().education.push({ degree: '', school: '', field: '', year: null, status: 'CONFIRMED' });
  }

  protected addWorkAuth(): void {
    this.profile().workAuthorizations.push({ country: '', status: 'UNKNOWN', note: '' });
  }

  protected removeAt<T>(list: T[], index: number): void {
    list.splice(index, 1);
  }

  protected upper(value: string): string {
    return (value ?? '').toUpperCase().slice(0, 2);
  }
}
