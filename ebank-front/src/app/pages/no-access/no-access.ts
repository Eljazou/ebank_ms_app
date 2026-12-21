import { Component, inject } from '@angular/core';
import { AuthService } from '../../auth/auth.service';

@Component({
  selector: 'app-no-access',
  template: `
    <div class="card empty">
      <p>Votre compte n'a ni le rôle CLIENT ni le rôle CONSEILLER.</p>
      <button class="btn btn-primary" (click)="auth.logout()">Se déconnecter</button>
    </div>`
})
export class NoAccess {
  auth = inject(AuthService);
}
