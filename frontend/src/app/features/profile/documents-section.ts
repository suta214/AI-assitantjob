import { DatePipe } from '@angular/common';
import { Component, computed, inject, OnInit, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { DocumentsService } from '../../core/api/documents.service';
import { DOCUMENT_LANGUAGE_LABELS, DOCUMENT_TYPE_LABELS } from '../../core/labels';
import { DocumentFile, DocumentType } from '../../core/models';
import { ToastService } from '../../core/toast.service';
import { formatSize, MAX_UPLOAD_BYTES } from '../../core/util';
import { Dialog } from '../../shared/dialog';

const CV_ACCEPT = '.pdf,.docx';
const OTHER_ACCEPT = '.pdf,.docx,.png,.jpg,.jpeg';
const CV_MIME = ['application/pdf', 'application/vnd.openxmlformats-officedocument.wordprocessingml.document'];
const OTHER_MIME = [...CV_MIME, 'image/png', 'image/jpeg'];

/** Vérifie un fichier avant envoi (taille 10 Mo, extension / type MIME). Renvoie un message d'erreur ou null. */
export const isCvType = (t: DocumentType) => t === 'CV' || t === 'CV_ACADEMIC';

export function validateUpload(file: File, type: DocumentType): string | null {
  if (file.size > MAX_UPLOAD_BYTES) {
    return `Le fichier « ${file.name} » dépasse la taille maximale de 10 Mo (${formatSize(file.size)}).`;
  }
  const ext = file.name.toLowerCase().slice(file.name.lastIndexOf('.'));
  const allowedExt = (isCvType(type) ? CV_ACCEPT : OTHER_ACCEPT).split(',');
  const allowedMime = isCvType(type) ? CV_MIME : OTHER_MIME;
  if (!allowedExt.includes(ext) || (file.type && !allowedMime.includes(file.type))) {
    return isCvType(type)
      ? 'Le CV doit être au format PDF ou DOCX.'
      : 'Formats acceptés : PDF, DOCX, PNG ou JPEG.';
  }
  return null;
}

@Component({
  selector: 'app-documents-section',
  imports: [FormsModule, DatePipe, Dialog],
  template: `
    <section class="card" aria-labelledby="docs-title">
      <h2 id="docs-title">Mes documents</h2>
      <form class="upload" (ngSubmit)="upload()">
        <div class="form-grid">
          <div class="field">
            <label for="doc-type">Type de document</label>
            <select id="doc-type" name="type" [ngModel]="type()" (ngModelChange)="type.set($event); file.set(null)">
              @for (t of types; track t[0]) {
                <option [value]="t[0]">{{ t[1] }}</option>
              }
            </select>
          </div>
          <div class="field">
            <label for="doc-file">Fichier</label>
            <span class="hint" id="doc-file-hint">{{ isCv() ? 'PDF ou DOCX' : 'PDF, DOCX, PNG ou JPEG' }}, 10 Mo maximum.</span>
            <input #fileInput id="doc-file" type="file" [accept]="accept()" (change)="onFile(fileInput)"
              aria-describedby="doc-file-hint doc-file-err" [attr.aria-invalid]="fileError() ? true : null" />
            @if (fileError()) {
              <span id="doc-file-err" class="field-error" role="alert">{{ fileError() }}</span>
            }
          </div>
        </div>
        <button type="submit" class="btn btn-primary" [disabled]="!file() || uploading()">
          @if (uploading()) {
            <span class="spinner" aria-hidden="true"></span>
          }
          Téléverser
        </button>
      </form>

      <div aria-live="polite" class="visually-hidden">{{ status() }}</div>

      <div class="table-wrap">
        <table class="responsive">
          <caption class="visually-hidden">Liste de mes documents</caption>
          <thead>
            <tr>
              <th scope="col">Fichier</th>
              <th scope="col">Type</th>
              <th scope="col">Langue</th>
              <th scope="col">Version</th>
              <th scope="col">Taille</th>
              <th scope="col">Ajouté le</th>
              <th scope="col">Actions</th>
            </tr>
          </thead>
          <tbody>
            @for (d of documents(); track d.id) {
              <tr>
                <td data-label="Fichier">{{ d.filename }}</td>
                <td data-label="Type">{{ typeLabel(d.type) }}</td>
                <td data-label="Langue">
                  @if (d.type === 'CV' || d.type === 'CV_ACADEMIC') {
                    <select class="lang-select" [ngModel]="d.language ?? ''" (ngModelChange)="setLanguage(d, $event)"
                      [attr.aria-label]="'Langue du CV ' + d.filename">
                      <option value="">À préciser</option>
                      @for (l of languages; track l[0]) { <option [value]="l[0]">{{ l[1] }}</option> }
                    </select>
                  } @else {
                    <span class="muted">—</span>
                  }
                </td>
                <td data-label="Version">v{{ d.version }}</td>
                <td data-label="Taille">{{ size(d.size) }}</td>
                <td data-label="Ajouté le">{{ d.createdAt | date: 'dd/MM/yyyy' }}</td>
                <td data-label="Actions">
                  <div class="row">
                    <a class="btn btn-sm" [href]="docs.downloadUrl(d.id, true)" target="_blank" rel="noopener"
                      [attr.aria-label]="'Prévisualiser ' + d.filename + ' (nouvel onglet)'">Aperçu</a>
                    <a class="btn btn-sm" [href]="docs.downloadUrl(d.id)" download
                      [attr.aria-label]="'Télécharger ' + d.filename">Télécharger</a>
                    <button type="button" class="btn btn-sm" (click)="toDelete.set(d)"
                      [attr.aria-label]="'Supprimer ' + d.filename">Supprimer</button>
                  </div>
                </td>
              </tr>
            } @empty {
              <tr>
                <td colspan="7" class="empty">{{ loading() ? 'Chargement…' : 'Aucun document pour le moment.' }}</td>
              </tr>
            }
          </tbody>
        </table>
      </div>
    </section>

    <app-dialog heading="Supprimer le document" [open]="!!toDelete()" (closed)="toDelete.set(null)">
      <p>Supprimer définitivement « {{ toDelete()?.filename }} » ? Cette action est irréversible.</p>
      <div class="row end">
        <button type="button" class="btn" (click)="toDelete.set(null)">Annuler</button>
        <button type="button" class="btn btn-danger" (click)="confirmDelete()" [disabled]="deleting()">Supprimer</button>
      </div>
    </app-dialog>
  `,
  styles: `.upload { margin-bottom: 1rem; padding-bottom: 1rem; border-bottom: 1px solid var(--border); }
    .lang-select { min-width: 8.5rem; padding: 0.3rem 0.5rem; }`,
})
export class DocumentsSection implements OnInit {
  protected readonly docs = inject(DocumentsService);
  private readonly toasts = inject(ToastService);

  readonly changed = output<DocumentFile[]>();

  protected readonly types = Object.entries(DOCUMENT_TYPE_LABELS) as [DocumentType, string][];
  protected readonly documents = signal<DocumentFile[]>([]);
  protected readonly languages = Object.entries(DOCUMENT_LANGUAGE_LABELS);
  protected readonly loading = signal(true);
  protected readonly type = signal<DocumentType>('CV');
  protected readonly file = signal<File | null>(null);
  protected readonly fileError = signal('');
  protected readonly uploading = signal(false);
  protected readonly deleting = signal(false);
  protected readonly toDelete = signal<DocumentFile | null>(null);
  protected readonly status = signal('');
  protected readonly isCv = computed(() => isCvType(this.type()));
  protected readonly accept = computed(() => (this.isCv() ? CV_ACCEPT : OTHER_ACCEPT));

  ngOnInit(): void {
    this.reload();
  }

  reload(): void {
    this.loading.set(true);
    this.docs.list().subscribe({
      next: (list) => {
        this.documents.set(list);
        this.loading.set(false);
        this.changed.emit(list);
      },
      error: () => this.loading.set(false),
    });
  }

  protected typeLabel(t: DocumentType): string {
    return DOCUMENT_TYPE_LABELS[t] ?? t;
  }

  protected size(bytes: number): string {
    return formatSize(bytes);
  }

  protected onFile(input: HTMLInputElement): void {
    const f = input.files?.[0] ?? null;
    this.fileError.set('');
    if (!f) {
      this.file.set(null);
      return;
    }
    const err = validateUpload(f, this.type());
    if (err) {
      this.fileError.set(err);
      this.file.set(null);
      input.value = '';
      return;
    }
    this.file.set(f);
  }

  protected upload(): void {
    const f = this.file();
    if (!f) return;
    this.uploading.set(true);
    this.status.set('Téléversement en cours…');
    this.docs.upload(f, this.type()).subscribe({
      next: (doc) => {
        this.uploading.set(false);
        this.file.set(null);
        this.status.set(`Document ${doc.filename} ajouté (version ${doc.version}).`);
        this.toasts.success('Document ajouté', `${doc.filename} — version ${doc.version}`);
        const input = document.getElementById('doc-file') as HTMLInputElement | null;
        if (input) input.value = '';
        this.reload();
      },
      error: () => {
        this.uploading.set(false);
        this.status.set('Échec du téléversement.');
      },
    });
  }

  protected setLanguage(d: DocumentFile, language: string): void {
    this.docs.setLanguage(d.id, language || null).subscribe({
      next: (updated) => {
        this.documents.update((list) => list.map((x) => (x.id === updated.id ? updated : x)));
        this.toasts.success("Langue du CV enregistrée", updated.filename);
      },
      error: () => undefined,
    });
  }

  protected confirmDelete(): void {
    const d = this.toDelete();
    if (!d) return;
    this.deleting.set(true);
    this.docs.delete(d.id).subscribe({
      next: () => {
        this.deleting.set(false);
        this.toDelete.set(null);
        this.status.set(`Document ${d.filename} supprimé.`);
        this.reload();
      },
      error: () => this.deleting.set(false),
    });
  }
}
