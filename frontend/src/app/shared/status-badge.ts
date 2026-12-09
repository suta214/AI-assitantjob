import { Component, computed, input } from '@angular/core';
import { APPLICATION_STATUS_LABELS } from '../core/labels';
import { ApplicationStatus } from '../core/models';

@Component({
  selector: 'app-status-badge',
  template: `<span [class]="'badge ' + cls()">{{ label() }}</span>`,
})
export class StatusBadge {
  readonly status = input.required<ApplicationStatus>();
  readonly label = computed(() => APPLICATION_STATUS_LABELS[this.status()] ?? this.status());
  readonly cls = computed(() => {
    switch (this.status()) {
      case 'SENT':
      case 'REPLIED':
      case 'INTERVIEW':
      case 'APPROVED':
        return 'badge-success';
      case 'PENDING_APPROVAL':
      case 'DRAFT':
      case 'TO_VERIFY':
        return 'badge-warning';
      case 'REJECTED':
      case 'BLOCKED':
      case 'FAILED':
        return 'badge-danger';
      case 'GENERATING':
      case 'SENDING':
      case 'SELECTED':
        return 'badge-info';
      default:
        return 'badge-neutral';
    }
  });
}
