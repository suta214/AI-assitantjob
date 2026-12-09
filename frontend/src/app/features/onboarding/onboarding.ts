import { Component, computed, ElementRef, inject, OnInit, signal, viewChild } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { forkJoin, of, switchMap } from 'rxjs';
import { catchError } from 'rxjs/operators';
import { AuthService } from '../../core/api/auth.service';
import { ConsentsService } from '../../core/api/consents.service';
import { DocumentsService } from '../../core/api/documents.service';
import { normalizePreferences, PreferencesService } from '../../core/api/preferences.service';
import { normalizeProfile, ProfileService } from '../../core/api/profile.service';
import { AuthStore } from '../../core/auth.store';
import { Consents, CvExtraction, DocumentFile, Preferences, Profile } from '../../core/models';
import { ToastService } from '../../core/toast.service';
import { DocumentsSection } from '../profile/documents-section';
import { ProfileForm } from '../profile/profile-form';
import { PreferencesForm, preferencesError } from '../preferences/preferences-form';
import { applyExtraction, ExtractionSelection } from './extraction';

const STEPS = ['Consentements', 'CV', 'Profil', 'Préférences'] as const;

@Component({
  selector: 'app-onboarding',
  imports: [FormsModule, ProfileForm, PreferencesForm, DocumentsSection],
  templateUrl: './onboarding.html',
  styleUrl: './onboarding.css',
})
export class OnboardingPage implements OnInit {
  private readonly auth = inject(AuthService);
  private readonly store = inject(AuthStore);
  private readonly consentsApi = inject(ConsentsService);
  private readonly docsApi = inject(DocumentsService);
  private readonly profileApi = inject(ProfileService);
  private readonly prefsApi = inject(PreferencesService);
  private readonly toasts = inject(ToastService);
  private readonly router = inject(Router);

  protected readonly steps = STEPS;
  protected readonly step = signal(0);
  protected readonly busy = signal(false);
  protected readonly status = signal('');
  private readonly heading = viewChild<ElementRef<HTMLElement>>('stepHeading');

  protected readonly consents = signal<Consents>({ dataProcessing: false, aiProcessing: false, mailboxReading: false });
  protected readonly profile = signal<Profile | null>(null);
  protected readonly prefs = signal<Preferences | null>(null);

  protected readonly cvs = signal<DocumentFile[]>([]);
  protected readonly selectedCvId = signal<string | null>(null);
  protected readonly extraction = signal<CvExtraction | null>(null);
  protected readonly selection = signal<ExtractionSelection>({ skills: [], languages: [], email: null, phone: null });
  protected readonly added = signal(false);

  protected readonly canLeaveConsents = computed(() => this.consents().dataProcessing);

  ngOnInit(): void {
    forkJoin({
      consents: this.consentsApi.get().pipe(catchError(() => of(null))),
      profile: this.profileApi.get().pipe(catchError(() => of(null))),
      prefs: this.prefsApi.get().pipe(catchError(() => of(null))),
    }).subscribe(({ consents, profile, prefs }) => {
      if (consents) this.consents.set({ ...consents });
      this.profile.set(normalizeProfile(profile, this.store.user()?.fullName));
      this.prefs.set(normalizePreferences(prefs));
    });
  }

  protected onDocuments(list: DocumentFile[]): void {
    const cvs = list.filter((d) => d.type === 'CV').sort((a, b) => b.version - a.version);
    this.cvs.set(cvs);
    if (cvs.length && !cvs.some((c) => c.id === this.selectedCvId())) {
      this.selectedCvId.set(cvs[0].id);
    }
  }

  protected setConsent(key: 'dataProcessing' | 'aiProcessing' | 'mailboxReading', value: boolean): void {
    this.consents.update((c) => ({ ...c, [key]: value }));
  }

  private goTo(index: number): void {
    this.step.set(index);
    this.status.set(`Étape ${index + 1} sur ${STEPS.length} : ${STEPS[index]}`);
    queueMicrotask(() => setTimeout(() => this.heading()?.nativeElement.focus(), 0));
  }

  protected back(): void {
    if (this.step() > 0) this.goTo(this.step() - 1);
  }

  protected saveConsents(): void {
    if (!this.canLeaveConsents()) return;
    this.busy.set(true);
    this.consentsApi.update(this.consents()).subscribe({
      next: (c) => {
        this.busy.set(false);
        this.consents.set({ ...c });
        this.goTo(1);
      },
      error: () => this.busy.set(false),
    });
  }

  protected extract(): void {
    const id = this.selectedCvId();
    if (!id) return;
    this.busy.set(true);
    this.status.set('Extraction du CV en cours…');
    this.added.set(false);
    this.docsApi.extract(id).subscribe({
      next: (ex) => {
        this.busy.set(false);
        this.extraction.set(ex);
        this.selection.set({ skills: [], languages: [], email: null, phone: null });
        this.status.set(
          `Extraction terminée : ${ex.skills.length} compétence(s), ${ex.languages.length} langue(s) proposée(s). Rien n'a encore été ajouté.`,
        );
      },
      error: () => {
        this.busy.set(false);
        this.status.set("L'extraction a échoué.");
      },
    });
  }

  protected toggleSkill(skill: string, checked: boolean): void {
    this.selection.update((s) => ({
      ...s,
      skills: checked ? [...s.skills, skill] : s.skills.filter((x) => x !== skill),
    }));
  }

  protected toggleLanguage(index: number, checked: boolean): void {
    this.selection.update((s) => ({
      ...s,
      languages: checked ? [...s.languages, index] : s.languages.filter((x) => x !== index),
    }));
  }

  protected setEmail(email: string | null): void {
    this.selection.update((s) => ({ ...s, email }));
  }

  protected setPhone(phone: string | null): void {
    this.selection.update((s) => ({ ...s, phone }));
  }

  protected selectAllSkills(ex: CvExtraction): void {
    this.selection.update((s) => ({ ...s, skills: [...ex.skills] }));
  }

  protected addSelection(): void {
    const ex = this.extraction();
    const p = this.profile();
    if (!ex || !p) return;
    const count = applyExtraction(p, ex, this.selection());
    this.added.set(true);
    this.status.set(`${count} élément(s) ajouté(s) au profil. Vérifiez-les à l'étape suivante.`);
    this.toasts.success('Éléments ajoutés au profil', `${count} élément(s) — vous pourrez les modifier à l'étape suivante.`);
  }

  protected skipCv(): void {
    this.goTo(2);
  }

  protected saveProfile(): void {
    const p = this.profile();
    if (!p) return;
    if (!p.fullName?.trim()) {
      this.toasts.error('Profil incomplet', 'Le nom complet est requis.');
      return;
    }
    this.busy.set(true);
    this.profileApi
      .update(p)
      .pipe(switchMap((saved) => this.auth.me().pipe(switchMap(() => of(saved)))))
      .subscribe({
        next: (saved) => {
          this.busy.set(false);
          this.profile.set(normalizeProfile(saved, p.fullName));
          this.goTo(3);
        },
        error: () => this.busy.set(false),
      });
  }

  protected finish(): void {
    const prefs = this.prefs();
    if (!prefs) return;
    const err = preferencesError(prefs);
    if (err) {
      this.toasts.error('Préférences invalides', err);
      return;
    }
    this.busy.set(true);
    this.prefsApi
      .update(prefs)
      .pipe(switchMap(() => this.auth.me()))
      .subscribe({
        next: (user) => {
          this.busy.set(false);
          if (user?.onboardingCompleted) {
            this.toasts.success('Bienvenue !', 'Votre espace JobAgent AI est prêt.');
            void this.router.navigateByUrl('/dashboard');
          } else {
            this.toasts.warning(
              'Onboarding incomplet',
              "Le consentement au traitement des données et l'enregistrement du profil sont nécessaires.",
            );
          }
        },
        error: () => this.busy.set(false),
      });
  }

  protected logout(): void {
    this.auth.logout().subscribe(() => {
      this.auth.csrf().subscribe({ error: () => undefined });
      void this.router.navigateByUrl('/login');
    });
  }

}
