import { Component, effect, ElementRef, input, output, viewChild } from '@angular/core';

let dialogSeq = 0;

/**
 * Boîte de dialogue modale basée sur l'élément natif <dialog> (piège du focus, touche Échap).
 * Ouverture contrôlée par l'entrée `open`; l'événement `closed` est émis à la fermeture.
 */
@Component({
  selector: 'app-dialog',
  template: `
    <dialog #dlg class="app-dialog" [attr.aria-labelledby]="titleId" (close)="onNativeClose()" (cancel)="onCancel($event)">
      <div class="dlg-head">
        <h2 [id]="titleId">{{ heading() }}</h2>
        <button type="button" class="dlg-close" (click)="closed.emit()" aria-label="Fermer la boîte de dialogue">
          <span aria-hidden="true">×</span>
        </button>
      </div>
      <div class="dlg-body">
        <ng-content />
      </div>
    </dialog>
  `,
  styles: `
    .dlg-head {
      display: flex; align-items: center; justify-content: space-between; gap: 1rem;
      background: var(--navy); color: #fff; padding: 0.75rem 1rem;
    }
    .dlg-head h2 { color: #fff; margin: 0; font-size: 1.1rem; }
    .dlg-close {
      background: none; border: none; color: #fff; font-size: 1.5rem; line-height: 1;
      cursor: pointer; padding: 0.1rem 0.5rem; border-radius: 4px;
    }
    .dlg-body { padding: 1rem; overflow: auto; }
  `,
})
export class Dialog {
  readonly heading = input.required<string>();
  readonly open = input(false);
  readonly closed = output<void>();

  protected readonly titleId = `dlg-title-${++dialogSeq}`;
  private readonly dlg = viewChild.required<ElementRef<HTMLDialogElement>>('dlg');

  constructor() {
    effect(() => {
      const el = this.dlg().nativeElement;
      if (this.open()) {
        if (!el.open) {
          if (typeof el.showModal === 'function') el.showModal();
          else el.setAttribute('open', '');
        }
      } else if (el.open) {
        if (typeof el.close === 'function') el.close();
        else el.removeAttribute('open');
      }
    });
  }

  protected onCancel(event: Event): void {
    event.preventDefault();
    this.closed.emit();
  }

  protected onNativeClose(): void {
    if (this.open()) this.closed.emit();
  }
}
