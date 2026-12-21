import { Component, computed, input } from '@angular/core';
import { CreditRequest } from '../models';

const CLASSES = { EN_ATTENTE: 'badge-pending', ACCEPTEE: 'badge-accepted', REFUSEE: 'badge-refused' } as const;

@Component({
  selector: 'app-status-badge',
  template: `<span [class]="cssClass()">{{ request().statusLabel }}</span>`
})
export class StatusBadge {
  request = input.required<CreditRequest>();
  cssClass = computed(() => 'badge ' + CLASSES[this.request().status]);
}
