import { Component, inject, signal } from '@angular/core';
import { AccountService } from '../../core/api/account.service';
import { ToastService } from '../../core/toast.service';
import { AgentTab } from './agent-tab';
import { ConnectorsTab } from './connectors-tab';
import { ConsentsCard } from './consents-card';

type Tab = 'agent' | 'connectors' | 'account';

@Component({
  selector: 'app-settings-page',
  imports: [AgentTab, ConnectorsTab, ConsentsCard],
  template: `
    <div class="page">
      <div class="page-header"><h1>Paramètres</h1></div>
      <div class="tabs" role="tablist" aria-label="Sections des paramètres">
        @for (t of tabs; track t.id) {
          <button type="button" role="tab" [attr.aria-selected]="tab() === t.id" [class.active]="tab() === t.id" (click)="tab.set(t.id)">
            {{ t.label }}
          </button>
        }
      </div>
      @switch (tab()) {
        @case ('agent') {
          <app-agent-tab />
        }
        @case ('connectors') {
          <app-connectors-tab />
        }
        @case ('account') {
          <app-consents-card />
          <section class="card" aria-labelledby="export-title">
            <h2 id="export-title">Mes données</h2>
            <p class="muted">Téléchargez l'ensemble des données de votre compte au format JSON.</p>
            <button type="button" class="btn" (click)="exportData()" [disabled]="busy()">Exporter mes données</button>
          </section>
          <section class="card" aria-labelledby="delete-title">
            <h2 id="delete-title">Supprimer mon compte</h2>
            <p class="muted">Suppression définitive du compte, des documents et de l'historique. Action irréversible.</p>
            <label class="field">
              <span class="field-label">Mot de passe</span>
              <input type="password" autocomplete="current-password" #pwd />
            </label>
            <button type="button" class="btn btn-danger" [disabled]="busy()" (click)="deleteAccount(pwd.value)">Supprimer définitivement</button>
          </section>
        }
      }
    </div>
  `,
})
export class SettingsPage {
  private readonly account = inject(AccountService);
  private readonly toasts = inject(ToastService);
  protected readonly tab = signal<Tab>('agent');
  protected readonly busy = signal(false);
  protected readonly tabs: { id: Tab; label: string }[] = [
    { id: 'agent', label: 'Agent' },
    { id: 'connectors', label: 'Connecteurs' },
    { id: 'account', label: 'Compte et confidentialité' },
  ];

  protected exportData(): void {
    this.busy.set(true);
    this.account.export().subscribe({
      next: (blob) => {
        this.busy.set(false);
        const url = URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = 'opportunityai-export.json';
        a.click();
        URL.revokeObjectURL(url);
      },
      error: () => this.busy.set(false),
    });
  }

  protected deleteAccount(password: string): void {
    if (!password) {
      this.toasts.error('Mot de passe requis', 'Saisissez votre mot de passe pour confirmer.');
      return;
    }
    if (!confirm('Supprimer définitivement votre compte et toutes vos données ?')) return;
    this.busy.set(true);
    this.account.delete(password).subscribe({
      next: () => (window.location.href = '/login'),
      error: () => this.busy.set(false),
    });
  }
}
