import { Component, computed, effect, inject, input, output, signal, untracked } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { DocumentsService } from '../../core/api/documents.service';
import { languageName } from '../../core/labels';
import { DocumentFile, Profile } from '../../core/models';
import { ToastService } from '../../core/toast.service';
import { AutofillResult, autofillProfile } from '../onboarding/extraction';
import { validateUpload } from './documents-section';

/**
 * « Remplir depuis mon CV » : téléversement ou choix d'un CV, analyse locale (sans IA externe),
 * puis pré-remplissage du profil. Les éléments importés sont marqués « À vérifier ».
 */
@Component({
  selector: 'app-cv-autofill',
  imports: [FormsModule],
  template: `
    <section class="card autofill" aria-labelledby="af-title">
      <h2 id="af-title">Remplir automatiquement depuis mon CV</h2>
      <p class="muted">
        Analyse effectuée sur le serveur de l'application, sans service d'IA externe. Les champs déjà remplis ne sont jamais
        écrasés ; les éléments ajoutés sont marqués « À vérifier ».
      </p>

      <div class="row">
        <label class="btn btn-primary" [class.disabled]="busy()">
          @if (busy()) {
            <span class="spinner" aria-hidden="true"></span>
          }
          Téléverser mon CV (PDF ou DOCX)
          <input type="file" accept=".pdf,.docx" class="visually-hidden" [disabled]="busy()" (change)="onFile($event)" />
        </label>

        @if (cvs().length) {
          <span class="muted">ou</span>
          <select [ngModel]="selectedId()" (ngModelChange)="selectedId.set($event)" aria-label="CV déjà importé">
            @for (cv of cvs(); track cv.id) {
              <option [value]="cv.id">{{ cv.filename }} (v{{ cv.version }})</option>
            }
          </select>
          <button type="button" class="btn" [disabled]="busy() || !selectedId()" (click)="run(selectedId()!)">
            Remplir depuis ce CV
          </button>
        }
      </div>

      <div aria-live="polite">
        @if (result(); as r) {
          @if (r.total) {
            <div class="alert alert-success">
              <strong>{{ r.total }} élément(s) ajouté(s)</strong> :
              {{ r.identity }} coordonnée(s), {{ r.experiences }} expérience(s), {{ r.education }} formation(s),
              {{ r.skills }} compétence(s), {{ r.languages }} langue(s).
              Relisez-les ci-dessous, corrigez si besoin, puis <strong>enregistrez le profil</strong>.
              <div class="row">
                <button type="button" class="btn btn-sm" (click)="confirmImported()">
                  Marquer les éléments importés comme confirmés
                </button>
              </div>
            </div>
          } @else {
            <div class="alert alert-info">
              Aucune nouvelle information détectée (les éléments trouvés sont déjà dans votre profil, ou le CV est une image
              scannée : préférez un PDF texte ou un DOCX).
            </div>
          }
        }
      </div>
    </section>
  `,
  styles: `
    .autofill .row { flex-wrap: wrap; gap: 0.5rem; align-items: center; }
    label.btn { cursor: pointer; }
    label.btn.disabled { opacity: 0.6; pointer-events: none; }
  `,
})
export class CvAutofill {
  private readonly docsApi = inject(DocumentsService);
  private readonly toasts = inject(ToastService);

  /** Profil en cours d'édition (modifié en place). */
  readonly profile = input.required<Profile>();
  /** Liste des documents fournie par la section documents de la page (facultatif). */
  readonly documents = input<DocumentFile[] | null>(null);
  /** Émis après chaque modification du profil, pour que la page rafraîchisse l'affichage. */
  readonly applied = output<AutofillResult>();

  private readonly ownDocs = signal<DocumentFile[]>([]);
  protected readonly cvs = computed(() =>
    (this.documents() ?? this.ownDocs()).filter((d) => (d.type === 'CV' || d.type === 'CV_ACADEMIC')).sort((a, b) => b.createdAt.localeCompare(a.createdAt)),
  );
  protected readonly selectedId = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly result = signal<AutofillResult | null>(null);

  private imported: { status: string }[] = [];
  private knownCvIds: Set<string> | null = null;

  constructor() {
    this.docsApi.list().subscribe({ next: (l) => this.ownDocs.set(l), error: () => undefined });
    effect(() => {
      const cvs = this.cvs();
      untracked(() => {
        if (!this.selectedId() || !cvs.some((c) => c.id === this.selectedId())) this.selectedId.set(cvs[0]?.id ?? null);
        // Un nouveau CV téléversé ailleurs sur la page déclenche le remplissage automatique.
        if (this.documents() !== null) {
          if (this.knownCvIds === null) {
            this.knownCvIds = new Set(cvs.map((c) => c.id));
          } else {
            const fresh = cvs.find((c) => !this.knownCvIds!.has(c.id));
            cvs.forEach((c) => this.knownCvIds!.add(c.id));
            if (fresh && !this.busy()) this.run(fresh.id);
          }
        }
      });
    });
  }

  protected onFile(event: Event): void {
    const inputEl = event.target as HTMLInputElement;
    const file = inputEl.files?.[0];
    inputEl.value = '';
    if (!file) return;
    const err = validateUpload(file, 'CV');
    if (err) {
      this.toasts.error('Fichier refusé', err);
      return;
    }
    this.busy.set(true);
    this.docsApi.upload(file, 'CV').subscribe({
      next: (doc) => {
        this.knownCvIds?.add(doc.id);
        this.ownDocs.update((l) => [doc, ...l]);
        this.selectedId.set(doc.id);
        this.run(doc.id);
      },
      error: () => this.busy.set(false),
    });
  }

  protected run(id: string): void {
    this.busy.set(true);
    this.docsApi.extract(id).subscribe({
      next: (ex) => {
        const p = this.profile();
        const before = new Set<object>([...p.skills, ...p.languages, ...p.education, ...p.experiences]);
        const r = autofillProfile(p, ex, languageName);
        this.imported = [...p.skills, ...p.languages, ...p.education, ...p.experiences].filter((x) => !before.has(x));
        this.busy.set(false);
        this.result.set(r);
        this.applied.emit(r);
        if (r.total) this.toasts.success('Profil pré-rempli', `${r.total} élément(s) ajouté(s) depuis votre CV.`);
      },
      error: () => this.busy.set(false),
    });
  }

  protected confirmImported(): void {
    this.imported.forEach((x) => (x.status = 'CONFIRMED'));
    this.toasts.success('Éléments confirmés', "N'oubliez pas d'enregistrer le profil.");
    const r = this.result();
    if (r) this.applied.emit(r);
  }
}
