import { Component } from '@angular/core';
import { BrandMark, STAR_POINTS } from '../../shared/brand-mark';

/** Panneau d'accueil des pages de connexion : identité Majorelle et promesse du service. */
@Component({
  selector: 'app-auth-aside',
  imports: [BrandMark],
  template: `
    <aside class="aside">
      <app-brand-mark tone="light" />
      <div class="pitch">
        <p class="headline">Vos candidatures, au Maroc comme à l'étranger.</p>
        <p class="lede">
          OpportunityAI cherche les offres d'emploi, les masters et les bourses qui correspondent à votre profil,
          prépare vos dossiers et suit les réponses. Vous validez chaque envoi.
        </p>
      </div>
      <svg class="star" viewBox="0 0 24 24" aria-hidden="true" focusable="false"><polygon [attr.points]="star" /></svg>
    </aside>
  `,
  styles: `
    :host { display: contents; }
    .aside {
      position: relative;
      overflow: hidden;
      display: flex;
      flex-direction: column;
      gap: 2rem;
      padding: 1.5rem 1.25rem 2rem;
      background: var(--majorelle) var(--zellige);
      color: #fff;
      font-size: 1.05rem;
    }
    .pitch { position: relative; z-index: 1; max-width: 30rem; }
    .headline {
      font-family: var(--font-display);
      font-weight: 800;
      font-size: clamp(1.7rem, 1.1rem + 2.6vw, 3.1rem);
      line-height: 1.02;
      letter-spacing: -0.035em;
      margin: 0 0 1rem;
      text-wrap: balance;
    }
    .lede { margin: 0; color: #e6e3ff; max-width: 34ch; line-height: 1.55; }
    /* Grande étoile safran coupée par le bord : l'unique ornement de la page */
    .star {
      position: absolute;
      right: -7rem;
      bottom: -7rem;
      width: 20rem;
      height: 20rem;
      opacity: 0.9;
    }
    .star polygon { fill: none; stroke: var(--saffron); stroke-width: 0.45; }
    @media (max-width: 899px) {
      .lede, .star { display: none; }
      .aside { gap: 1rem; padding-bottom: 1.5rem; }
      .headline { margin: 0; }
    }
    @media (min-width: 900px) {
      .aside { justify-content: space-between; padding: 2.5rem 3rem; min-height: 100vh; position: sticky; top: 0; }
      .star { width: 26rem; height: 26rem; right: -8rem; bottom: -8rem; }
    }
  `,
})
export class AuthAside {
  protected readonly star = STAR_POINTS;
}
