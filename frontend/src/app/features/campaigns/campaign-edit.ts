import { DatePipe } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { CampaignsService, newCampaign, toRequest } from '../../core/api/campaigns.service';
import { DocumentsService } from '../../core/api/documents.service';
import { PreferencesService } from '../../core/api/preferences.service';
import { ProfileService } from '../../core/api/profile.service';
import { prefillCampaign } from '../../core/campaign-suggest';
import { catchError, forkJoin, of } from 'rxjs';
import {
  CAMPAIGN_MODE_HINTS,
  CAMPAIGN_MODE_LABELS,
  CAMPAIGN_STATUS_LABELS,
  EXECUTION_STATUS_LABELS,
  CATEGORIES_BY_FAMILY,
  CATEGORY_LABELS,
  CONTINENT_LABELS,
  DAY_LABELS,
  FAMILY_ICONS,
  FAMILY_LABELS,
  FREQUENCY_LABELS,
  FUNDING_LABELS,
  INSTITUTION_TYPE_LABELS,
  LANGUAGE_CERTIFICATIONS,
  REMOTE_SCOPE_LABELS,
  VISA_REQUIREMENT_LABELS,
  WORK_MODE_LABELS,
} from '../../core/campaign-labels';
import { COMMON_LANGUAGES, CURRENCIES, DOCUMENT_TYPE_LABELS, LANGUAGE_LEVEL_LABELS } from '../../core/labels';
import {
  Campaign,
  CampaignExecution,
  CampaignMode,
  CampaignRequest,
  DayOfWeek,
  DocumentFile,
  DocumentType,
  OpportunityFamily,
  Preferences,
  Profile,
  WorkMode,
} from '../../core/models';
import { ToastService } from '../../core/toast.service';
import { ChipsInput } from '../../shared/chips-input';
import { CountryMultiPicker } from '../../shared/country-multi-picker';
import { ZonedDatePipe } from '../../shared/zoned-date.pipe';
import { categoriesSummary, geoSummary, scheduleSummary } from './campaign-summary';

const STEPS = ['Objectif', 'Zone géographique', 'Critères', 'Planification', 'Candidature et documents'] as const;

/** Documents conseillés selon le type de campagne. */
const RECOMMENDED_DOCS: Record<OpportunityFamily, DocumentType[]> = {
  JOB: ['CV', 'COVER_LETTER', 'DIPLOMA', 'RECOMMENDATION', 'PORTFOLIO'],
  ACADEMIC: ['CV_ACADEMIC', 'DIPLOMA', 'TRANSCRIPT', 'LANGUAGE_CERT', 'RECOMMENDATION', 'COVER_LETTER'],
  SCHOLARSHIP: ['CV_ACADEMIC', 'DIPLOMA', 'TRANSCRIPT', 'LANGUAGE_CERT', 'RECOMMENDATION'],
  TRAINING: ['CV', 'COVER_LETTER', 'DIPLOMA', 'TRANSCRIPT', 'LANGUAGE_CERT'],
};

/** Erreurs bloquantes, alignées sur les contrôles du serveur. */
export function campaignErrors(r: CampaignRequest): string[] {
  const e: string[] = [];
  if (!r.name.trim()) e.push('Donnez un nom à la campagne (étape 1).');
  const s = r.schedule;
  if (s.frequency !== 'MANUAL') {
    if (!s.times.length) e.push('Indiquez au moins un horaire de recherche (étape 4).');
    if (s.frequency === 'WEEKLY' && !s.days.length) e.push('Choisissez au moins un jour pour une recherche hebdomadaire (étape 4).');
    const mins = [...s.times].filter(Boolean).map((t) => +t.slice(0, 2) * 60 + +t.slice(3, 5)).sort((a, b) => a - b);
    if (mins.some((m, i) => i > 0 && m - mins[i - 1] < 60)) e.push('Laissez au moins une heure entre deux recherches (étape 4).');
  }
  if (r.startsOn && r.endsOn && r.endsOn < r.startsOn) e.push('La date de fin doit suivre la date de début (étape 4).');
  if (r.weeklyQuota < r.dailyQuota) e.push('Le quota hebdomadaire doit être au moins égal au quota quotidien (étape 5).');
  if (r.mode === 'AUTOMATIC' && r.minScore < 50) e.push('En mode automatique, le score minimum doit être d\'au moins 50 (étape 5).');
  const j = r.criteria.job;
  if (j && j.salaryMin != null && j.salaryMax != null && j.salaryMax < j.salaryMin) e.push('Le salaire maximum doit dépasser le minimum (étape 3).');
  return e;
}

@Component({
  selector: 'app-campaign-edit',
  imports: [FormsModule, DatePipe, RouterLink, ChipsInput, CountryMultiPicker, ZonedDatePipe],
  templateUrl: './campaign-edit.html',
  styleUrl: './campaign-edit.css',
})
export class CampaignEditPage implements OnInit {
  private readonly api = inject(CampaignsService);
  private readonly docsApi = inject(DocumentsService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly toasts = inject(ToastService);
  private readonly profileApi = inject(ProfileService);
  private readonly prefsApi = inject(PreferencesService);
  private profile: Profile | null = null;
  private prefs: Preferences | null = null;
  private autoName = '';
  /** Champs remplis automatiquement depuis le profil et le CV (affichés à l'utilisateur). */
  protected readonly prefilled = signal<string[]>([]);

  protected readonly steps = STEPS;
  protected readonly step = signal(0);
  protected readonly id = signal<string | null>(null);
  protected readonly campaign = signal<Campaign | null>(null);
  protected readonly form = signal<CampaignRequest | null>(null);
  protected readonly documents = signal<DocumentFile[]>([]);
  protected readonly executions = signal<CampaignExecution[]>([]);
  protected readonly saving = signal(false);
  protected readonly errors = signal<string[]>([]);
  /** Incrémenté à chaque modification pour recalculer les résumés. */
  protected readonly rev = signal(0);

  protected readonly familyLabels = FAMILY_LABELS;
  protected readonly familyIcons = FAMILY_ICONS;
  protected readonly families = Object.keys(FAMILY_LABELS) as OpportunityFamily[];
  protected readonly categoryLabels = CATEGORY_LABELS;
  protected readonly modes = Object.keys(CAMPAIGN_MODE_LABELS) as CampaignMode[];
  protected readonly modeLabels = CAMPAIGN_MODE_LABELS;
  protected readonly modeHints = CAMPAIGN_MODE_HINTS;
  protected readonly statusLabels = CAMPAIGN_STATUS_LABELS;
  protected readonly execLabels = EXECUTION_STATUS_LABELS;
  protected readonly continents = Object.entries(CONTINENT_LABELS).filter(([c]) => c !== 'AN');
  protected readonly workModes = Object.entries(WORK_MODE_LABELS) as [WorkMode, string][];
  protected readonly remoteScopes = Object.entries(REMOTE_SCOPE_LABELS);
  protected readonly visaOptions = Object.entries(VISA_REQUIREMENT_LABELS);
  protected readonly institutionTypes = Object.entries(INSTITUTION_TYPE_LABELS);
  protected readonly fundings = Object.entries(FUNDING_LABELS);
  protected readonly frequencies = Object.entries(FREQUENCY_LABELS);
  protected readonly days = Object.entries(DAY_LABELS) as [DayOfWeek, string][];
  protected readonly languages = COMMON_LANGUAGES;
  protected readonly levels = Object.entries(LANGUAGE_LEVEL_LABELS);
  protected readonly currencies = CURRENCIES;
  protected readonly certSuggestions = LANGUAGE_CERTIFICATIONS.map((c) => ({ value: c, label: c }));
  protected readonly langSuggestions = COMMON_LANGUAGES.map((l) => ({ value: l.code, label: l.name }));
  protected readonly docTypeLabels = DOCUMENT_TYPE_LABELS;
  protected readonly timezones = supportedTimezones();

  protected readonly categories = computed(() => CATEGORIES_BY_FAMILY[this.form()?.family ?? 'JOB']);
  protected readonly isJob = computed(() => this.form()?.family === 'JOB');
  protected readonly isAcademic = computed(() => this.form()?.family !== 'JOB');
  protected readonly recommended = computed(() => RECOMMENDED_DOCS[this.form()?.family ?? 'JOB']);
  protected readonly missingRecommended = computed(() => {
    const have = new Set(this.documents().map((d) => d.type));
    return this.recommended().filter((t) => !have.has(t));
  });
  protected readonly missingRecommendedLabels = computed(() => this.missingRecommended().map((t) => this.docTypeLabels[t]).join(", "));
  protected readonly summary = computed(() => {
    this.rev();
    const f = this.form();
    return f ? { geo: geoSummary(f), categories: categoriesSummary(f), schedule: scheduleSummary(f) } : null;
  });

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id');
    const family = this.route.snapshot.queryParamMap.get('family') as OpportunityFamily | null;
    const sources$ = forkJoin({
      docs: this.docsApi.list().pipe(catchError(() => of([] as DocumentFile[]))),
      profile: this.profileApi.get().pipe(catchError(() => of(null))),
      prefs: this.prefsApi.get().pipe(catchError(() => of(null))),
    });
    if (!id || id === 'new') {
      sources$.subscribe(({ docs, profile, prefs }) => {
        this.documents.set(docs);
        this.profile = profile;
        this.prefs = prefs;
        const r = newCampaign(family && family in FAMILY_LABELS ? family : 'JOB');
        this.prefilled.set(prefillCampaign(r, profile, prefs, docs));
        this.autoName = r.name;
        this.form.set(r);
      });
      return;
    }
    sources$.subscribe(({ docs, profile, prefs }) => {
      this.documents.set(docs);
      this.profile = profile;
      this.prefs = prefs;
    });
    this.id.set(id);
    this.api.get(id).subscribe({
      next: (c) => {
        this.campaign.set(c);
        this.form.set(toRequest(c));
      },
      error: () => void this.router.navigate(['/campaigns']),
    });
    this.api.executions(id).subscribe({ next: (p) => this.executions.set(p.content) });
  }

  protected changed(): void {
    this.rev.update((v) => v + 1);
    if (this.errors().length) this.errors.set(campaignErrors(this.form()!));
  }

  protected setFamily(f: OpportunityFamily): void {
    const r = this.form()!;
    r.family = f;
    const allowed = CATEGORIES_BY_FAMILY[f];
    r.criteria.categories = r.criteria.categories.filter((c) => allowed.includes(c));
    if (!this.id()) {
      // Nouvelle campagne : on complète les champs propres au nouveau type (le nom proposé suit le type).
      if (r.name === this.autoName) r.name = '';
      prefillCampaign(r, this.profile, this.prefs, this.documents());
      this.autoName = r.name;
    }
    this.form.set({ ...r });
    this.changed();
  }

  /** Complète les champs encore vides à partir du profil, du CV importé et des préférences. */
  protected fillFromProfile(): void {
    const r = this.form();
    if (!r) return;
    const filled = prefillCampaign(r, this.profile, this.prefs, this.documents());
    this.form.set({ ...r });
    this.changed();
    if (filled.length) {
      this.prefilled.set(filled);
      this.toasts.success('Campagne complétée', 'Rempli depuis votre profil : ' + filled.join(', ') + '.');
    } else {
      this.toasts.info('Rien à compléter', 'Les champs sont déjà remplis, ou votre profil ne contient pas ces informations.');
    }
  }

  protected toggle<T>(list: T[], value: T, on: boolean): void {
    const i = list.indexOf(value);
    if (on && i < 0) list.push(value);
    if (!on && i >= 0) list.splice(i, 1);
    this.changed();
  }

  protected addTime(): void {
    const t = this.form()!.schedule.times;
    if (t.length < 6) t.push(t.length ? '18:00' : '09:00');
    this.changed();
  }

  protected removeAt<T>(list: T[], i: number): void {
    list.splice(i, 1);
    this.changed();
  }

  protected addLanguage(): void {
    this.form()!.criteria.languages.push({ code: '', level: null });
    this.changed();
  }

  protected docLabel(d: DocumentFile): string {
    return `${this.docTypeLabels[d.type]} — ${d.filename} (v${d.version})`;
  }

  protected go(i: number): void {
    this.step.set(Math.max(0, Math.min(STEPS.length - 1, i)));
    queueMicrotask(() => document.getElementById('ce-step-title')?.focus());
  }

  protected save(activate: boolean): void {
    const r = this.form();
    if (!r) return;
    const errs = campaignErrors(r);
    this.errors.set(errs);
    if (errs.length) {
      this.toasts.error('Campagne incomplète', errs[0]);
      return;
    }
    this.saving.set(true);
    const id = this.id();
    const req$ = id ? this.api.update(id, r) : this.api.create(r);
    req$.subscribe({
      next: (saved) => {
        if (activate && saved.status !== 'ACTIVE') {
          this.api.action(saved.id, saved.status === 'PAUSED' ? 'resume' : 'activate').subscribe({
            next: () => this.done('Campagne enregistrée et activée'),
            error: () => this.saving.set(false),
          });
          return;
        }
        this.done(id ? 'Campagne enregistrée' : 'Campagne créée (brouillon)');
      },
      error: () => this.saving.set(false),
    });
  }

  private done(message: string): void {
    this.saving.set(false);
    this.toasts.success(message);
    void this.router.navigate(['/campaigns']);
  }
}

function supportedTimezones(): string[] {
  try {
    const fn = (Intl as unknown as { supportedValuesOf?: (k: string) => string[] }).supportedValuesOf;
    return fn ? fn('timeZone') : [];
  } catch {
    return [];
  }
}
