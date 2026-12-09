import { Injectable, signal } from '@angular/core';

export type ToastKind = 'error' | 'success' | 'info' | 'warning';

export interface Toast {
  id: number;
  kind: ToastKind;
  title: string;
  message: string;
  correlationId?: string;
}

/** File de messages affichés par le composant ToastContainer (région aria-live). */
@Injectable({ providedIn: 'root' })
export class ToastService {
  private nextId = 1;
  readonly toasts = signal<Toast[]>([]);

  show(kind: ToastKind, title: string, message = '', correlationId?: string, durationMs?: number): number {
    const id = this.nextId++;
    this.toasts.update((list) => [...list.slice(-4), { id, kind, title, message, correlationId }]);
    const ttl = durationMs ?? (kind === 'error' ? 10000 : 5000);
    if (ttl > 0) {
      setTimeout(() => this.dismiss(id), ttl);
    }
    return id;
  }

  success(title: string, message = ''): number {
    return this.show('success', title, message);
  }

  info(title: string, message = ''): number {
    return this.show('info', title, message);
  }

  warning(title: string, message = ''): number {
    return this.show('warning', title, message);
  }

  error(title: string, message = '', correlationId?: string): number {
    return this.show('error', title, message, correlationId);
  }

  dismiss(id: number): void {
    this.toasts.update((list) => list.filter((t) => t.id !== id));
  }

  clear(): void {
    this.toasts.set([]);
  }
}
