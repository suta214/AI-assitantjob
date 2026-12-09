import { DatePipe } from '@angular/common';
import { Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { normalizeProfile, ProfileService } from '../../core/api/profile.service';
import { AuthStore } from '../../core/auth.store';
import { DocumentFile, Profile } from '../../core/models';
import { ToastService } from '../../core/toast.service';
import { CvAutofill } from './cv-autofill';
import { DocumentsSection } from './documents-section';
import { ProfileForm } from './profile-form';

@Component({
  selector: 'app-profile-page',
  imports: [FormsModule, DatePipe, ProfileForm, DocumentsSection, CvAutofill],
  template: `
    <div class="page">
      <div class="page-header">
        <h1>Profil candidat</h1>
        @if (profile()?.updatedAt) {
          <span class="muted small">Dernière mise à jour : {{ profile()?.updatedAt | date: 'dd/MM/yyyy HH:mm' }}</span>
        }
      </div>
      <div aria-live="polite" class="visually-hidden">{{ status() }}</div>
      @if (profile(); as p) {
        <app-cv-autofill [profile]="p" [documents]="docs()" (applied)="refresh()" />
        <form class="card" (ngSubmit)="save()" aria-label="Formulaire du profil">
          <app-profile-form [profile]="p" />
          <div class="row end">
            <button type="submit" class="btn btn-primary" [disabled]="saving()">
              @if (saving()) {
                <span class="spinner" aria-hidden="true"></span>
              }
              Enregistrer le profil
            </button>
          </div>
        </form>
      } @else {
        <p class="card empty">Chargement du profil…</p>
      }
      <app-documents-section (changed)="docs.set($event)" />
    </div>
  `,
})
export class ProfilePage implements OnInit {
  private readonly api = inject(ProfileService);
  private readonly store = inject(AuthStore);
  private readonly toasts = inject(ToastService);

  protected readonly profile = signal<Profile | null>(null);
  protected readonly saving = signal(false);
  protected readonly status = signal('');
  protected readonly docs = signal<DocumentFile[] | null>(null);

  /** Nouvelle référence pour que le formulaire réaffiche les éléments ajoutés. */
  protected refresh(): void {
    const p = this.profile();
    if (p) this.profile.set({ ...p });
  }

  ngOnInit(): void {
    this.api.get().subscribe({
      next: (p) => this.profile.set(normalizeProfile(p, this.store.user()?.fullName)),
      error: () => this.profile.set(normalizeProfile(null, this.store.user()?.fullName)),
    });
  }

  protected save(): void {
    const p = this.profile();
    if (!p) return;
    this.saving.set(true);
    this.status.set('Enregistrement en cours…');
    this.api.update(p).subscribe({
      next: (saved) => {
        this.saving.set(false);
        this.profile.set(normalizeProfile(saved, p.fullName));
        this.status.set('Profil enregistré.');
        this.toasts.success('Profil enregistré');
      },
      error: () => {
        this.saving.set(false);
        this.status.set("Échec de l'enregistrement.");
      },
    });
  }
}
