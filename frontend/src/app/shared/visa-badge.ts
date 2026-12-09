import { Component, computed, input } from '@angular/core';
import { VISA_LABELS } from '../core/labels';
import { VisaStatus } from '../core/models';

@Component({
  selector: 'app-visa-badge',
  template: `<span [class]="'badge ' + cls()">Visa : {{ label() }}</span>`,
})
export class VisaBadge {
  readonly status = input<VisaStatus | null | undefined>('UNKNOWN');
  readonly label = computed(() => VISA_LABELS[this.status() ?? 'UNKNOWN']);
  readonly cls = computed(() => {
    switch (this.status()) {
      case 'CONFIRMED':
        return 'badge-success';
      case 'REFUSED':
        return 'badge-danger';
      default:
        return 'badge-neutral';
    }
  });
}
