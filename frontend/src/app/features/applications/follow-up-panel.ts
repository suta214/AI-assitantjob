import { Component, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApplicationsService } from '../../core/api/applications.service';
import { ApplicationDetail, FollowUpDraft } from '../../core/models';
import { uuid } from '../../core/util';

/** Préparation et envoi d'une relance (clé d'idempotence générée à l'ouverture du brouillon). */
@Component({
  selector: 'app-follow-up-panel',
  imports: [FormsModule],
  template: `
    <section class="card" aria-labelledby="fu-title">
      <h2 id="fu-title">Relance</h2>
      <p class="alert alert-warning">Aucune réponse reçue depuis l'envoi : une relance est conseillée.</p>
      @if (!draft()) {
        <button type="button" class="btn btn-primary" (click)="prepare()" [disabled]="busy()">
          @if (busy()) {
            <span class="spinner" aria-hidden="true"></span>
          }
          Préparer une relance
        </button>
      } @else {
        @let d = draft()!;
        <form (ngSubmit)="send()">
          <div class="field">
            <label for="fu-subject">Objet</label>
            <input id="fu-subject" name="subject" type="text" [(ngModel)]="d.subject" required />
          </div>
          <div class="field">
            <label for="fu-body">Message</label>
            <textarea id="fu-body" name="body" rows="8" [(ngModel)]="d.body" required></textarea>
          </div>
          <div class="row end">
            <button type="button" class="btn" (click)="draft.set(null)" [disabled]="busy()">Annuler</button>
            <button type="submit" class="btn btn-primary" [disabled]="busy() || !d.subject.trim() || !d.body.trim()">
              Envoyer la relance
            </button>
          </div>
        </form>
      }
      <div aria-live="polite" class="visually-hidden">{{ status() }}</div>
    </section>
  `,
})
export class FollowUpPanel {
  private readonly api = inject(ApplicationsService);
  readonly application = input.required<ApplicationDetail>();
  readonly updated = output<ApplicationDetail>();

  protected readonly draft = signal<FollowUpDraft | null>(null);
  protected readonly busy = signal(false);
  protected readonly status = signal('');
  private key: string | null = null;

  protected prepare(): void {
    this.busy.set(true);
    this.api.followUpDraft(this.application().id).subscribe({
      next: (d) => {
        this.busy.set(false);
        this.key = uuid();
        this.draft.set({ ...d });
        this.status.set('Brouillon de relance prêt.');
      },
      error: () => this.busy.set(false),
    });
  }

  protected send(): void {
    const d = this.draft();
    if (!d || this.busy()) return;
    this.key ??= uuid();
    this.busy.set(true);
    this.api.followUpSend(this.application().id, d, this.key).subscribe({
      next: (detail) => {
        this.busy.set(false);
        this.draft.set(null);
        this.key = null;
        this.status.set('Relance envoyée.');
        this.updated.emit(detail);
      },
      error: () => this.busy.set(false),
    });
  }
}
