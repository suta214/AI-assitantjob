import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-not-found',
  imports: [RouterLink],
  template: `
    <main class="page">
      <div class="card empty">
        <h1>Page introuvable</h1>
        <p>L'adresse demandée n'existe pas ou n'est plus disponible.</p>
        <a class="btn btn-primary" routerLink="/dashboard">Retour au tableau de bord</a>
      </div>
    </main>
  `,
})
export class NotFoundPage {}
