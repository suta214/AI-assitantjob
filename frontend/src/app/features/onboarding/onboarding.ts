import { Component, computed, ElementRef, inject, OnInit, signal, viewChild } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { forkJoin, of, switchMap } from 'rxjs';
import { catchError } from 'rxjs/operators';
import { AuthService } from '../../core/api/auth.service';
import { ConsentsService } from '../../core/api/consents.service';
import { normalizePreferences, PreferencesService } from '../../core/api/preferences.service';
import { normalizeProfile, ProfileService } from '../../core/api/profile.service';
import { AuthStore } from '../../core/auth.store';
import { Consents, DocumentFile, Preferences, Profile } from '../../core/models';
import { ToastService } from '../../core/toast.service';
import { DocumentsSection } from '../profile/documents-section';
import { CvAutofill } from '../profile/cv-autofill';
import { ProfileForm } from '../profile/profile-form';
import { BrandMark } from '../../shared/brand-mark';
import { PreferencesForm, preferencesError } from '../preferences/preferences-form';

const STEPS = ['Consentements', 'CV', 'Profil', 'Préférences'] as const;

@Component({
  selector: 'app-onboarding',
  imports: [FormsModule, ProfileForm, PreferencesForm, DocumentsSection, CvAutofill, BrandMark],
  templateUrl: './onboarding.html',
  styleUrl: './onboarding.css',
})
export class OnboardingPage implements OnInit {
  private readonly auth = inject(AuthService);
  private readonly store = inject(AuthStore);
  private readonly consentsApi = inject(ConsentsService);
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

  protected readonly cvDocs = signal<DocumentFile[] | null>(null);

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
    this.cvDocs.set(list);
  }

  /** Nouvelle référence du profil pour réafficher les éléments ajoutés depuis le CV. */
  protected onAutofill(): void {
    const p = this.profile();
    if (p) this.profile.set({ ...p });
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
            this.toasts.success('Bienvenue !', 'Votre espace OpportunityAI est prêt.');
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
