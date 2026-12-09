import { Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { normalizePreferences, PreferencesService } from '../../core/api/preferences.service';
import { Preferences } from '../../core/models';
import { ToastService } from '../../core/toast.service';
import { PreferencesForm, preferencesError } from './preferences-form';

@Component({
  selector: 'app-preferences-page',
  imports: [FormsModule, PreferencesForm],
  template: `
    <div class="page">
      <div class="page-header"><h1>Préférences de recherche</h1></div>
      <div aria-live="polite" class="visually-hidden">{{ status() }}</div>
      @if (prefs(); as p) {
        <form class="card" (ngSubmit)="save()" aria-label="Préférences de recherche">
          <app-preferences-form [prefs]="p" />
          <div class="row end">
            <button type="submit" class="btn btn-primary" [disabled]="saving()">
              @if (saving()) {
                <span class="spinner" aria-hidden="true"></span>
              }
              Enregistrer les préférences
            </button>
          </div>
        </form>
      } @else {
        <p class="card empty">Chargement…</p>
      }
    </div>
  `,
})
export class PreferencesPage implements OnInit {
  private readonly api = inject(PreferencesService);
  private readonly toasts = inject(ToastService);
  protected readonly prefs = signal<Preferences | null>(null);
  protected readonly saving = signal(false);
  protected readonly status = signal('');

  ngOnInit(): void {
    this.api.get().subscribe({
      next: (p) => this.prefs.set(normalizePreferences(p)),
      error: () => this.prefs.set(normalizePreferences(null)),
    });
  }

  protected save(): void {
    const p = this.prefs();
    if (!p) return;
    const err = preferencesError(p);
    if (err) {
      this.toasts.error('Préférences invalides', err);
      return;
    }
    this.saving.set(true);
    this.api.update(p).subscribe({
      next: (saved) => {
        this.saving.set(false);
        this.prefs.set(normalizePreferences(saved));
        this.status.set('Préférences enregistrées.');
        this.toasts.success('Préférences enregistrées');
      },
      error: () => this.saving.set(false),
    });
  }
}
