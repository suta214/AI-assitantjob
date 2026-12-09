import { Component, input, output } from '@angular/core';

@Component({
  selector: 'app-pager',
  template: `
    @if (totalPages() > 1) {
      <nav class="pager" aria-label="Pagination">
        <button type="button" class="btn btn-sm" [disabled]="page() <= 0" (click)="pageChange.emit(page() - 1)">
          ‹ Précédent
        </button>
        <span aria-live="polite">Page {{ page() + 1 }} sur {{ totalPages() }} · {{ totalElements() }} résultat(s)</span>
        <button type="button" class="btn btn-sm" [disabled]="page() >= totalPages() - 1" (click)="pageChange.emit(page() + 1)">
          Suivant ›
        </button>
      </nav>
    }
  `,
})
export class Pager {
  readonly page = input(0);
  readonly totalPages = input(0);
  readonly totalElements = input(0);
  readonly pageChange = output<number>();
}
