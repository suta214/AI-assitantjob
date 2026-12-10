import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { CvExtraction, DocumentFile, DocumentType } from '../models';

@Injectable({ providedIn: 'root' })
export class DocumentsService {
  private readonly http = inject(HttpClient);

  list(): Observable<DocumentFile[]> {
    return this.http.get<DocumentFile[]>('/api/documents');
  }

  upload(file: File, type: DocumentType): Observable<DocumentFile> {
    const form = new FormData();
    form.append('file', file, file.name);
    form.append('type', type);
    return this.http.post<DocumentFile>('/api/documents', form);
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`/api/documents/${encodeURIComponent(id)}`);
  }

  /** Langue du document (null pour l'effacer). */
  setLanguage(id: string, language: string | null): Observable<DocumentFile> {
    return this.http.patch<DocumentFile>(`/api/documents/${encodeURIComponent(id)}`, { language });
  }

  extract(id: string): Observable<CvExtraction> {
    return this.http.post<CvExtraction>(`/api/documents/${encodeURIComponent(id)}/extract`, null);
  }

  downloadUrl(id: string, inline = false): string {
    return `/api/documents/${encodeURIComponent(id)}/download${inline ? '?inline=true' : ''}`;
  }
}
