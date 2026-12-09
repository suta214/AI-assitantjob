import { HttpParams } from '@angular/common/http';

/** Génère un UUID v4 (crypto.randomUUID si disponible, sinon repli sur getRandomValues). */
export function uuid(): string {
  const c: Crypto | undefined = globalThis.crypto;
  if (c && typeof c.randomUUID === 'function') {
    return c.randomUUID();
  }
  const bytes = new Uint8Array(16);
  if (c && typeof c.getRandomValues === 'function') {
    c.getRandomValues(bytes);
  } else {
    for (let i = 0; i < 16; i++) bytes[i] = Math.floor(Math.random() * 256);
  }
  bytes[6] = (bytes[6] & 0x0f) | 0x40;
  bytes[8] = (bytes[8] & 0x3f) | 0x80;
  const hex = Array.from(bytes, (b) => b.toString(16).padStart(2, '0')).join('');
  return `${hex.slice(0, 8)}-${hex.slice(8, 12)}-${hex.slice(12, 16)}-${hex.slice(16, 20)}-${hex.slice(20)}`;
}

type ParamValue = string | number | boolean | null | undefined | readonly (string | number | boolean)[];

/** Construit des HttpParams en ignorant les valeurs vides ; les tableaux deviennent des paramètres répétés. */
export function toParams(source: object): HttpParams {
  let params = new HttpParams();
  for (const [key, raw] of Object.entries(source) as [string, ParamValue][]) {
    if (raw === null || raw === undefined || raw === '') continue;
    if (Array.isArray(raw)) {
      for (const v of raw) params = params.append(key, String(v));
    } else {
      params = params.set(key, String(raw));
    }
  }
  return params;
}

/** Déclenche le téléchargement d'un Blob côté navigateur. */
export function saveBlob(blob: Blob, filename: string): void {
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}

export function formatSize(bytes: number): string {
  if (bytes < 1024) return `${bytes} o`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(0)} Ko`;
  return `${(bytes / (1024 * 1024)).toFixed(1)} Mo`;
}

export function deepCopy<T>(value: T): T {
  return JSON.parse(JSON.stringify(value)) as T;
}

/** Limite de taille de fichier imposée par l'API (10 Mo). */
export const MAX_UPLOAD_BYTES = 10 * 1024 * 1024;
