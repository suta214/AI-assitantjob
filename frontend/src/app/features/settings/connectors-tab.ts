import { DatePipe } from '@angular/common';
import { Component, inject, OnInit, signal } from '@angular/core';
import { ConnectorsService } from '../../core/api/connectors.service';
import { SOURCE_TYPE_LABELS } from '../../core/labels';
import { Connectors, Source } from '../../core/models';
import { ToastService } from '../../core/toast.service';
import { Dialog } from '../../shared/dialog';
import { AiCard } from './ai-card';
import { SourcesCard } from './sources-card';

/** Seules les URL https sont suivies pour la redirection OAuth. */
export function isSafeAuthorizeUrl(url: string | null | undefined): boolean {
  if (!url) return false;
  try {
    return new URL(url).protocol === 'https:';
  } catch {
    return false;
  }
}

@Component({
  selector: 'app-connectors-tab',
  imports: [DatePipe, Dialog, SourcesCard, AiCard],
  template: `
    @if (connectors(); as c) {
      @if (c.mailMode === 'DRY_RUN') {
        <div class="alert alert-info" role="note">
          <strong>Mode simulation (DRY_RUN) :</strong> aucun e-mail n'est réellement envoyé. Les envois sont journalisés
          pour test ; connectez Gmail et passez le serveur en mode GMAIL pour des envois réels.
        </div>
      }

      <section class="card" aria-labelledby="gmail-title">
        <h2 id="gmail-title">Gmail</h2>
        @if (!c.gmail.available) {
          <p class="muted">Envoi réel désactivé : l'application est en mode test. Pour envoyer depuis votre Gmail, suivez le guide <code>docs/guide-gmail.md</code> du projet.</p>
        } @else if (c.gmail.connected) {
          <p>
            Connecté en tant que <strong>{{ c.gmail.email }}</strong>
            @if (c.gmail.connectedAt) {
              depuis le {{ c.gmail.connectedAt | date: 'dd/MM/yyyy' }}
            }
          </p>
          <p class="small">
            Lecture des réponses :
            @if (c.gmail.canRead) {
              <span class="badge badge-success">autorisée</span>
            } @else {
              <span class="badge badge-neutral">non autorisée</span>
              <span class="muted">(activez le consentement « Lecture de ma boîte Gmail » dans l’onglet « Compte et confidentialité »)</span>
            }
          </p>
          <button type="button" class="btn btn-danger" (click)="disconnectOpen.set(true)" [disabled]="busy()">Déconnecter Gmail</button>
        } @else {
          <p>Connectez votre compte Gmail pour envoyer vos candidatures depuis votre propre adresse et suivre les réponses.</p>
          <button type="button" class="btn btn-primary" (click)="connect()" [disabled]="busy()">
            @if (busy()) {
              <span class="spinner" aria-hidden="true"></span>
            }
            Connecter Gmail
          </button>
        }
      </section>

      <app-ai-card />
    } @else {
      <p class="card empty">Chargement…</p>
    }

    <app-sources-card />

    <app-dialog heading="Déconnecter Gmail" [open]="disconnectOpen()" (closed)="disconnectOpen.set(false)">
      <p>L'accès de OpportunityAI à votre compte Gmail sera révoqué. Les envois et le suivi des réponses ne seront plus possibles.</p>
      <div class="row end">
        <button type="button" class="btn" (click)="disconnectOpen.set(false)">Annuler</button>
        <button type="button" class="btn btn-danger" (click)="disconnect()">Déconnecter</button>
      </div>
    </app-dialog>
  `,
})
export class ConnectorsTab implements OnInit {
  private readonly api = inject(ConnectorsService);
  private readonly toasts = inject(ToastService);

  protected readonly connectors = signal<Connectors | null>(null);
  protected readonly sources = signal<Source[]>([]);
  protected readonly busy = signal(false);
  protected readonly disconnectOpen = signal(false);
  protected readonly typeLabels = SOURCE_TYPE_LABELS;

  /** Redirection navigateur (surchargée dans les tests). */
  redirect: (url: string) => void = (url) => window.location.assign(url);

  ngOnInit(): void {
    this.load();
    this.api.sources().subscribe({ next: (s) => this.sources.set(s), error: () => undefined });
  }

  private load(): void {
    this.api.get().subscribe({ next: (c) => this.connectors.set(c), error: () => undefined });
  }

  protected connect(): void {
    this.busy.set(true);
    this.api.gmailAuthorizeUrl().subscribe({
      next: ({ url }) => {
        if (isSafeAuthorizeUrl(url)) {
          this.redirect(url);
        } else {
          this.busy.set(false);
          this.toasts.error('Connexion Gmail impossible', "L'adresse d'autorisation reçue est invalide.");
        }
      },
      error: () => this.busy.set(false),
    });
  }

  protected disconnect(): void {
    this.disconnectOpen.set(false);
    this.busy.set(true);
    this.api.disconnectGmail().subscribe({
      next: () => {
        this.busy.set(false);
        this.toasts.success('Gmail déconnecté');
        this.load();
      },
      error: () => this.busy.set(false),
    });
  }
}
