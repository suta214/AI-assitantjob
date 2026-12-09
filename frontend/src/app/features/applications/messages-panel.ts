import { DatePipe } from '@angular/common';
import { Component, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApplicationsService } from '../../core/api/applications.service';
import { MESSAGE_CLASSIFICATION_LABELS } from '../../core/labels';
import { ApplicationDetail, Message, MessageClassification } from '../../core/models';
import { ToastService } from '../../core/toast.service';

@Component({
  selector: 'app-messages-panel',
  imports: [FormsModule, DatePipe],
  template: `
    <section class="card" aria-labelledby="msg-title">
      <h2 id="msg-title">Messages</h2>
      <ul class="list-plain">
        @for (m of application().messages; track m.id) {
          <li>
            <div class="row">
              <span class="badge" [class]="m.direction === 'INBOUND' ? 'badge badge-info' : 'badge badge-neutral'">
                {{ m.direction === 'INBOUND' ? 'Reçu' : 'Envoyé' }}
              </span>
              <strong>{{ m.subject }}</strong>
              <span class="spacer"></span>
              <span class="small muted">{{ m.receivedAt | date: 'dd/MM/yyyy HH:mm' }}</span>
            </div>
            <p class="plain-text small">{{ m.snippet }}</p>
            @if (m.direction === 'INBOUND') {
              @if (m.confirmed && m.classification) {
                <span class="badge badge-success">Classé : {{ labels[m.classification] }}</span>
              } @else {
                <div class="classify">
                  @if (m.suggestedClassification) {
                    <p class="small">
                      Classification suggérée : <strong>{{ labels[m.suggestedClassification] }}</strong>
                      <span class="muted">(à confirmer)</span>
                    </p>
                  }
                  <div class="row">
                    <label class="visually-hidden" [for]="'cls-' + m.id">Classification du message « {{ m.subject }} »</label>
                    <select [id]="'cls-' + m.id" [ngModel]="choice(m)" (ngModelChange)="setChoice(m.id, $event)">
                      @for (c of classifications; track c[0]) {
                        <option [value]="c[0]">{{ c[1] }}</option>
                      }
                    </select>
                    <button type="button" class="btn btn-sm btn-primary" (click)="confirm(m)" [disabled]="busy() === m.id">
                      Confirmer
                    </button>
                  </div>
                </div>
              }
            }
          </li>
        } @empty {
          <li class="muted">Aucun message pour le moment.</li>
        }
      </ul>

      <details class="mt-1">
        <summary>Ajouter une réponse reçue</summary>
        <form (ngSubmit)="add()" class="mt-1">
          <div class="field">
            <label for="mm-subject">Objet</label>
            <input id="mm-subject" name="subject" type="text" [(ngModel)]="manual.subject" required />
          </div>
          <div class="field">
            <label for="mm-date">Reçu le</label>
            <input id="mm-date" name="receivedAt" type="datetime-local" [(ngModel)]="manual.receivedAt" required />
          </div>
          <div class="field">
            <label for="mm-body">Contenu</label>
            <textarea id="mm-body" name="body" rows="5" [(ngModel)]="manual.body" required></textarea>
          </div>
          <button type="submit" class="btn btn-primary" [disabled]="busy() === 'manual' || !manual.subject.trim() || !manual.receivedAt">
            Ajouter la réponse
          </button>
        </form>
      </details>
    </section>
  `,
  styles: `.classify { background: #f8fafc; border: 1px dashed var(--border); border-radius: 6px; padding: 0.5rem; }`,
})
export class MessagesPanel {
  private readonly api = inject(ApplicationsService);
  private readonly toasts = inject(ToastService);

  readonly application = input.required<ApplicationDetail>();
  readonly updated = output<ApplicationDetail>();
  readonly messageAdded = output<Message>();

  protected readonly labels = MESSAGE_CLASSIFICATION_LABELS;
  protected readonly classifications = Object.entries(MESSAGE_CLASSIFICATION_LABELS) as [MessageClassification, string][];
  protected readonly busy = signal<string>('');
  private readonly choices = signal<Record<string, MessageClassification>>({});
  protected manual = { subject: '', body: '', receivedAt: '' };

  protected choice(m: Message): MessageClassification {
    return this.choices()[m.id] ?? m.suggestedClassification ?? 'OTHER';
  }

  protected setChoice(id: string, value: MessageClassification): void {
    this.choices.update((c) => ({ ...c, [id]: value }));
  }

  protected confirm(m: Message): void {
    this.busy.set(m.id);
    this.api.classifyMessage(m.id, this.choice(m)).subscribe({
      next: (detail) => {
        this.busy.set('');
        this.toasts.success('Classification confirmée', this.labels[this.choice(m)]);
        this.updated.emit(detail);
      },
      error: () => this.busy.set(''),
    });
  }

  protected add(): void {
    const { subject, body, receivedAt } = this.manual;
    if (!subject.trim() || !receivedAt) return;
    this.busy.set('manual');
    this.api
      .addMessage(this.application().id, { subject, body, receivedAt: new Date(receivedAt).toISOString() })
      .subscribe({
        next: (msg) => {
          this.busy.set('');
          this.manual = { subject: '', body: '', receivedAt: '' };
          this.toasts.success('Réponse ajoutée', 'Confirmez sa classification ci-dessus.');
          this.messageAdded.emit(msg);
        },
        error: () => this.busy.set(''),
      });
  }
}
