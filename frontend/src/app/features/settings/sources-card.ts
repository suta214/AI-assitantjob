import { DatePipe } from '@angular/common';
import { Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ConnectorsService } from '../../core/api/connectors.service';
import { AuthStore } from '../../core/auth.store';
import { FAMILY_SHORT } from '../../core/campaign-labels';
import { SOURCE_TYPE_LABELS } from '../../core/labels';
import { OpportunityFamily, Source, SourceCreateRequest, SourcePreviewItem } from '../../core/models';
import { ToastService } from '../../core/toast.service';

/** Sources d'opportunités : consultation pour tous, ajout et activation réservés à l'administrateur. */
@Component({
  selector: 'app-sources-card',
  imports: [DatePipe, FormsModule],
  template: `
    <section class="card" aria-labelledby="src-title">
      <h2 id="src-title">Sources d'opportunités</h2>
      <p class="muted small">Les campagnes cherchent uniquement dans les sources actives de leur type. Une source n'est
        activée qu'après vérification de ses conditions d'utilisation ; les sites qui interdisent la lecture automatique
        (LinkedIn, Indeed, Glassdoor) sont refusés.</p>
      <p class="muted small">Une « page officielle » est lue par l'IA, qui n'en garde que ce qui y est écrit : intitulé présent
        dans la page, lien présent dans la page, date limite seulement si elle y figure. Aucune donnée personnelle n'est
        envoyée. Utilisez « Tester » pour voir ce qu'une source trouve avant de l'activer.</p>
      <div class="table-wrap">
        <table class="responsive">
          <thead>
            <tr>
              <th scope="col">Nom</th>
              <th scope="col">Pour</th>
              <th scope="col">Type</th>
              <th scope="col">Active</th>
              <th scope="col">Dernière collecte</th>
              <th scope="col">Conditions d'utilisation</th>
              @if (isAdmin()) { <th scope="col"><span class="visually-hidden">Vérifier</span></th> }
            </tr>
          </thead>
          <tbody>
            @for (s of sources(); track s.id) {
              <tr>
                <td data-label="Nom">{{ s.name }}@if (s.official) { <span class="badge badge-info">officielle</span> }</td>
                <td data-label="Pour">{{ s.type === 'MANUAL' ? 'Tous' : familyShort[s.family] }}</td>
                <td data-label="Type">{{ typeLabels[s.type] ?? s.type }}</td>
                <td data-label="Active">
                  @if (isAdmin() && s.type !== 'MANUAL') {
                    <label class="switch">
                      <input type="checkbox" [checked]="s.enabled" (change)="toggle(s, $any($event.target).checked)"
                        [attr.aria-label]="'Activer la source ' + s.name" />
                      {{ s.enabled ? 'Oui' : 'Non' }}
                    </label>
                  } @else {
                    {{ s.enabled ? 'Oui' : 'Non' }}
                  }
                </td>
                <td data-label="Dernière collecte">
                  {{ s.lastSync ? (s.lastSync | date: 'dd/MM/yyyy HH:mm') : '—' }}
                  @if (s.lastError) { <br /><span class="small field-error">{{ s.lastError }}</span> }
                </td>
                <td data-label="Conditions d'utilisation" class="small">{{ s.termsNote ?? '' }}</td>
                @if (isAdmin()) {
                  <td data-label="Vérifier">
                    @if (s.type !== 'MANUAL') {
                      <button type="button" class="btn btn-sm" (click)="preview(s)" [disabled]="testing() === s.id">
                        {{ testing() === s.id ? 'Lecture…' : 'Tester' }}
                      </button>
                    }
                  </td>
                }
              </tr>
            } @empty {
              <tr><td colspan="7" class="empty">Aucune source.</td></tr>
            }
          </tbody>
        </table>
      </div>

      @if (previewed(); as p) {
        <div class="preview" role="region" aria-live="polite" [attr.aria-label]="'Aperçu de ' + p.name">
          <div class="row between">
            <h3>Aperçu : {{ p.name }} — {{ p.items.length }} {{ p.items.length > 1 ? 'opportunités trouvées' : 'opportunité trouvée' }}</h3>
            <button type="button" class="btn btn-sm" (click)="previewed.set(null)">Fermer l'aperçu</button>
          </div>
          <p class="hint">Rien n'a été enregistré. Vérifiez quelques liens avant d'activer la source.</p>
          <ul class="preview-list">
            @for (i of p.items; track $index) {
              <li>
                <a [href]="i.url" target="_blank" rel="noopener noreferrer">{{ i.title }}</a>
                <span class="small muted">
                  @if (i.organization) { {{ i.organization }} }
                  @if (i.location) { — {{ i.location }} }
                  @if (i.deadline) { — date limite {{ i.deadline | date: 'dd/MM/yyyy' }} }
                </span>
              </li>
            } @empty {
              <li class="muted">Aucune opportunité lisible sur cette page.</li>
            }
          </ul>
        </div>
      }

      @if (isAdmin()) {
        <details class="add">
          <summary>+ Ajouter une source (flux RSS ou page officielle)</summary>
          <form (ngSubmit)="create()" class="stack">
            <div class="form-grid">
              <div class="field"><label for="src-name">Nom</label>
                <input id="src-name" name="name" type="text" maxlength="100" [(ngModel)]="draft.name" required /></div>
              <div class="field"><label for="src-type">Type de source</label>
                <select id="src-type" name="type" [(ngModel)]="draft.type">
                  <option value="RSS">Flux RSS ou Atom</option>
                  <option value="PAGE">Page officielle (lue par l'IA)</option>
                </select></div>
              <div class="field"><label for="src-family">Type d'opportunités</label>
                <select id="src-family" name="family" [(ngModel)]="draft.family">
                  @for (f of families; track f) { <option [value]="f">{{ familyShort[f] }}</option> }
                </select></div>
            </div>
            <div class="field"><label for="src-url">{{ draft.type === 'PAGE' ? 'Adresse de la page officielle (liste des offres, formations ou bourses)' : 'Adresse du flux RSS ou Atom' }}</label>
              <input id="src-url" name="url" type="url" maxlength="500" placeholder="https://…" [(ngModel)]="draft.baseUrl" required /></div>
            <div class="field"><label for="src-terms">Conditions d'utilisation vérifiées</label>
              <span class="hint" id="src-terms-hint">Ex. « Flux RSS public proposé par le site pour être réutilisé, vérifié le 10/12/2026 ».</span>
              <input id="src-terms" name="terms" type="text" maxlength="1000" [(ngModel)]="draft.termsNote" aria-describedby="src-terms-hint" required /></div>
            <div class="check"><input id="src-official" name="official" type="checkbox" [(ngModel)]="draft.official" />
              <label for="src-official">Source officielle (université, organisme de bourses, administration)</label></div>
            <p class="hint">La source est créée désactivée : activez-la ensuite dans le tableau.</p>
            <div class="row end"><button type="submit" class="btn btn-primary" [disabled]="busy()">Ajouter la source</button></div>
          </form>
        </details>
      }
    </section>
  `,
  styles: `
    .switch { display: inline-flex; gap: 0.4rem; align-items: center; cursor: pointer; }
    .add { margin-top: 1rem; }
    .add summary { cursor: pointer; font-weight: 600; margin-bottom: 0.75rem; }
    td .badge { margin-left: 0.4rem; }
    .preview { margin-top: 1rem; padding: 1rem; border: 1px solid var(--line, #e3e1ef); border-radius: var(--radius, 12px); background: var(--plaster, #faf9f6); }
    .preview h3 { font-size: 1rem; margin: 0; }
    .row.between { display: flex; justify-content: space-between; align-items: center; gap: 0.75rem; flex-wrap: wrap; }
    .preview-list { margin: 0.5rem 0 0; padding-left: 1.1rem; display: grid; gap: 0.4rem; max-height: 22rem; overflow: auto; }
    .preview-list a { font-weight: 600; }
  `,
})
export class SourcesCard implements OnInit {
  private readonly api = inject(ConnectorsService);
  private readonly toasts = inject(ToastService);
  protected readonly isAdmin = inject(AuthStore).isAdmin;
  protected readonly sources = signal<Source[]>([]);
  protected readonly busy = signal(false);
  protected readonly testing = signal<string | null>(null);
  protected readonly previewed = signal<{ name: string; items: SourcePreviewItem[] } | null>(null);
  protected readonly typeLabels = SOURCE_TYPE_LABELS;
  protected readonly familyShort = FAMILY_SHORT;
  protected readonly families = Object.keys(FAMILY_SHORT) as OpportunityFamily[];
  protected draft: SourceCreateRequest = this.empty();

  ngOnInit(): void {
    this.load();
  }

  private load(): void {
    this.api.sources().subscribe({ next: (s) => this.sources.set(s), error: () => undefined });
  }

  private empty(): SourceCreateRequest {
    return { name: '', type: 'RSS', baseUrl: '', termsNote: '', family: 'JOB', official: false };
  }

  protected toggle(s: Source, enabled: boolean): void {
    this.api.toggleSource(s.id, enabled).subscribe({
      next: () => {
        this.toasts.success(enabled ? 'Source activée' : 'Source désactivée', s.name);
        this.load();
      },
      error: () => this.load(),
    });
  }

  protected preview(s: Source): void {
    this.testing.set(s.id);
    this.previewed.set(null);
    this.api.previewSource(s.id).subscribe({
      next: (items) => {
        this.testing.set(null);
        this.previewed.set({ name: s.name, items });
        this.load();
      },
      error: () => this.testing.set(null),
    });
  }

  protected create(): void {
    this.busy.set(true);
    this.api.createSource(this.draft).subscribe({
      next: (s) => {
        this.busy.set(false);
        this.toasts.success('Source ajoutée (désactivée)', s.name);
        this.draft = this.empty();
        this.load();
      },
      error: () => this.busy.set(false),
    });
  }
}
