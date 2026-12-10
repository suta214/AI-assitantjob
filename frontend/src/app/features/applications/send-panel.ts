import { Component, inject, input, output, signal } from '@angular/core';
import { ApplicationsService } from '../../core/api/applications.service';
import { errorMessage } from '../../core/http/error.interceptor';
import { ApplicationDetail } from '../../core/models';
import { uuid } from '../../core/util';
import { safeExternalUrl } from '../../shared/external-url';

/**
 * Panneau d'envoi d'un dossier approuvé.
 * L'en-tête Idempotency-Key est généré UNE fois à l'ouverture du panneau (création du composant)
 * et réutilisé pour toute nouvelle tentative ; un double clic n'émet qu'une requête.
 */
@Component({
  selector: 'app-send-panel',
  template: `
    @let a = application();
    <section class="card send" aria-labelledby="send-title">
      <h2 id="send-title">Envoi de la candidature</h2>
      @if (!a.recipient) {
        <div class="alert alert-info">
          <p><strong>Cette offre se postule sur le site de l'annonce</strong> : elle n'indique pas d'adresse e-mail.
            Votre dossier est prêt : ouvrez l'annonce, postulez avec votre CV et la lettre ci-dessous, puis revenez
            confirmer. Si vous connaissez l'e-mail du recruteur, indiquez-le dans « Destinataire » pour envoyer par e-mail.</p>
          <div class="row">
            @if (link(a); as u) {
              <a class="btn btn-primary" [href]="u" target="_blank" rel="noopener noreferrer nofollow">
                Ouvrir l'annonce pour postuler ↗<span class="visually-hidden"> (nouvel onglet)</span>
              </a>
            }
            <button type="button" class="btn" (click)="markApplied()" [disabled]="inFlight()">J'ai postulé sur le site</button>
          </div>
        </div>
      }
      <p>Vérifiez une dernière fois le récapitulatif ci-dessous avant l'envoi.</p>
      <dl class="meta">
        <dt>Offre</dt>
        <dd>{{ a.job.title }} — {{ a.job.company }}</dd>
        <dt>Destinataire</dt>
        <dd>{{ a.recipient || 'Aucun destinataire !' }}</dd>
        <dt>Objet</dt>
        <dd>{{ a.emailSubject }}</dd>
        <dt>Pièces jointes</dt>
        <dd>
          @if (a.attachments.length) {
            <ul class="att">
              @for (d of a.attachments; track d.id) {
                <li>{{ d.filename }} (v{{ d.version }})</li>
              }
            </ul>
          } @else {
            Aucune
          }
        </dd>
        <dt>Version approuvée</dt>
        <dd>v{{ a.approvedVersion }}</dd>
      </dl>
      <div aria-live="assertive" class="mt-1">
        @if (inFlight()) {
          <p role="status"><span class="spinner" aria-hidden="true"></span> Envoi en cours, veuillez patienter…</p>
        }
        @if (error()) {
          <div class="alert alert-danger" role="alert">
            <strong>L'envoi a échoué :</strong> {{ error() }}
            <p class="small">Vous pouvez réessayer : la même clé d'envoi sera réutilisée, ce qui évite tout doublon.</p>
          </div>
        }
      </div>
      <div class="row end">
        @if (a.recipient) {
        <button type="button" class="btn btn-primary" (click)="send()" [disabled]="inFlight() || !a.recipient"
          [attr.aria-busy]="inFlight()">
          {{ error() ? "Réessayer l'envoi" : 'Envoyer' }}
        </button>
        }
      </div>
    </section>
  `,
  styles: `
    .send { border-left: 5px solid var(--accent); }
    .att { margin: 0; padding-left: 1.1rem; }
  `,
})
export class SendPanel {
  private readonly api = inject(ApplicationsService);

  readonly application = input.required<ApplicationDetail>();
  readonly sent = output<ApplicationDetail>();

  /** Clé d'idempotence générée à l'ouverture du panneau, réutilisée sur les nouvelles tentatives. */
  readonly idempotencyKey = uuid();
  readonly inFlight = signal(false);
  readonly error = signal('');

  protected link(a: ApplicationDetail): string | null {
    return safeExternalUrl(a.job.canonicalUrl);
  }

  /** Candidature faite par l'utilisatrice sur le site de l'annonce : statut « Envoyée » avec une trace dans l historique. */
  markApplied(): void {
    if (this.inFlight()) return;
    this.inFlight.set(true);
    this.error.set("");
    this.api.correctStatus(this.application().id, "SENT", "Candidature déposée sur le site de l'annonce").subscribe({
      next: (detail) => {
        this.inFlight.set(false);
        this.sent.emit(detail);
      },
      error: (err: unknown) => {
        this.inFlight.set(false);
        this.error.set(errorMessage(err));
      },
    });
  }

  send(): void {
    if (this.inFlight()) return;
    this.inFlight.set(true);
    this.error.set('');
    this.api.send(this.application().id, this.idempotencyKey).subscribe({
      next: (detail) => {
        this.inFlight.set(false);
        this.sent.emit(detail);
      },
      error: (err: unknown) => {
        this.inFlight.set(false);
        this.error.set(errorMessage(err));
      },
    });
  }
}
