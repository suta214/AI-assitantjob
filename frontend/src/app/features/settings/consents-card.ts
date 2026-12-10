import { Component, inject, OnInit, signal } from '@angular/core';
import { ConsentsService } from '../../core/api/consents.service';
import { Consents } from '../../core/models';
import { ToastService } from '../../core/toast.service';

type Key = 'aiProcessing' | 'mailboxReading';

/** Modification des consentements après l'assistant de démarrage. */
@Component({
  selector: 'app-consents-card',
  template: `
    <section class="card" aria-labelledby="consents-title">
      <h2 id="consents-title">Mes consentements</h2>
      @if (consents(); as c) {
        <div class="consent">
          <div class="check">
            <input id="s-c-data" type="checkbox" [checked]="c.dataProcessing" disabled aria-describedby="s-c-data-d" />
            <label for="s-c-data"><strong>Traitement de mes données (obligatoire)</strong></label>
          </div>
          <p id="s-c-data-d" class="muted">
            Nécessaire au fonctionnement du service. Pour le retirer, supprimez votre compte ci-dessous.
          </p>
        </div>
        <div class="consent">
          <div class="check">
            <input id="s-c-ai" type="checkbox" [checked]="c.aiProcessing" (change)="set('aiProcessing', $any($event.target).checked)" />
            <label for="s-c-ai"><strong>Traitement par intelligence artificielle</strong></label>
          </div>
          <p class="muted">Transmettre les éléments confirmés du profil et le texte des offres à un fournisseur d'IA pour rédiger des brouillons.</p>
        </div>
        <div class="consent">
          <div class="check">
            <input id="s-c-mail" type="checkbox" [checked]="c.mailboxReading" (change)="set('mailboxReading', $any($event.target).checked)" />
            <label for="s-c-mail"><strong>Lecture de ma boîte Gmail</strong></label>
          </div>
          <p class="muted">Lire uniquement les réponses aux candidatures envoyées depuis la plateforme.</p>
        </div>
        <button type="button" class="btn btn-primary" (click)="save()" [disabled]="busy() || !dirty()">Enregistrer mes consentements</button>
      } @else {
        <p class="muted">Chargement…</p>
      }
    </section>
  `,
  styles: `
    .consent { border: 1px solid var(--border); border-radius: var(--radius); padding: 0.75rem 1rem; margin-bottom: 0.75rem; background: #fbfcfd; }
    .consent p { margin: 0.25rem 0 0 1.65rem; font-size: 0.9rem; }
  `,
})
export class ConsentsCard implements OnInit {
  private readonly api = inject(ConsentsService);
  private readonly toasts = inject(ToastService);
  protected readonly consents = signal<Consents | null>(null);
  protected readonly busy = signal(false);
  protected readonly dirty = signal(false);

  ngOnInit(): void {
    this.api.get().subscribe((c) => this.consents.set({ ...c }));
  }

  protected set(key: Key, value: boolean): void {
    const c = this.consents();
    if (!c) return;
    this.consents.set({ ...c, [key]: value });
    this.dirty.set(true);
  }

  protected save(): void {
    const c = this.consents();
    if (!c) return;
    this.busy.set(true);
    this.api.update(c).subscribe({
      next: (saved) => {
        this.consents.set({ ...saved });
        this.busy.set(false);
        this.dirty.set(false);
        this.toasts.success('Consentements enregistrés', 'Vos choix ont été mis à jour.');
      },
      error: () => this.busy.set(false),
    });
  }
}
