import { Component, inject } from '@angular/core';
import { ToastService } from '../core/toast.service';

@Component({
  selector: 'app-toast-container',
  template: `
    <div class="toasts" aria-live="polite" aria-relevant="additions">
      @for (t of toasts.toasts(); track t.id) {
        <div class="toast toast-{{ t.kind }}" [attr.role]="t.kind === 'error' ? 'alert' : 'status'">
          <div class="toast-body">
            <strong>{{ t.title }}</strong>
            @if (t.message) {
              <span class="plain-text">{{ t.message }}</span>
            }
            @if (t.correlationId) {
              <span class="small">Référence : {{ t.correlationId }}</span>
            }
          </div>
          <button type="button" class="toast-close" (click)="toasts.dismiss(t.id)" aria-label="Fermer le message">
            <span aria-hidden="true">×</span>
          </button>
        </div>
      }
    </div>
  `,
  styles: `
    .toasts {
      position: fixed;
      z-index: 2000;
      right: 1rem;
      bottom: 1rem;
      left: 1rem;
      display: flex;
      flex-direction: column;
      gap: 0.5rem;
      pointer-events: none;
    }
    @media (min-width: 640px) {
      .toasts { left: auto; width: 26rem; }
    }
    .toast {
      pointer-events: auto;
      display: flex;
      gap: 0.75rem;
      align-items: flex-start;
      background: #fff;
      border: 1px solid var(--border);
      border-left: 6px solid var(--info);
      border-radius: var(--radius);
      padding: 0.75rem 0.75rem 0.75rem 1rem;
      box-shadow: 0 6px 20px rgba(0, 0, 0, 0.15);
    }
    .toast-error { border-left-color: var(--danger); }
    .toast-success { border-left-color: var(--success); }
    .toast-warning { border-left-color: var(--warning-border); }
    .toast-body { flex: 1; display: flex; flex-direction: column; gap: 0.2rem; }
    .toast-close {
      background: none; border: none; font-size: 1.4rem; line-height: 1;
      cursor: pointer; color: var(--muted); padding: 0.1rem 0.4rem; border-radius: 4px;
    }
  `,
})
export class ToastContainer {
  protected readonly toasts = inject(ToastService);
}
