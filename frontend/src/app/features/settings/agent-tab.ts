import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AgentSettings } from '../../core/models';
import { AgentBar } from '../dashboard/agent-bar';

/** Ancienne validation des réglages globaux de l'agent (conservée pour compatibilité ; les réglages sont désormais par campagne). */
export function validateAgentSettings(s: AgentSettings): string {
  const int = (v: number, min: number, max: number) => Number.isInteger(v) && v >= min && v <= max;
  if (!int(s.dailySendQuota, 0, 20)) return "Le quota d'envois quotidien doit être un entier entre 0 et 20.";
  if (!int(s.searchHour, 0, 23)) return "L'heure de recherche doit être comprise entre 0 et 23.";
  if (!int(s.followUpDays, 3, 30)) return 'Le délai de relance doit être compris entre 3 et 30 jours.';
  if (!int(s.activeFrom, 0, 23) || !int(s.activeTo, 0, 23)) return "Les heures d'activité doivent être comprises entre 0 et 23.";
  if (!s.timezone?.trim()) return 'Le fuseau horaire est requis.';
  return '';
}

/**
 * Onglet « Agent » : la recherche automatique est pilotée par les campagnes.
 * Chaque campagne a ses propres horaires, son mode (recherche seule, assisté, automatique), son score minimum et ses quotas.
 */
@Component({
  selector: 'app-agent-tab',
  imports: [AgentBar, RouterLink],
  template: `
    <app-agent-bar />
    <section class="card" aria-labelledby="agent-how-title">
      <h2 id="agent-how-title">Comment fonctionne l'agent</h2>
      <ul>
        <li>L'agent vérifie toutes les 5 minutes quelles campagnes actives doivent lancer une recherche, selon leurs horaires et leur fuseau.</li>
        <li>Il interroge les sources actives du type de la campagne (emploi, études, bourses, formations), filtre selon vos critères et calcule un score de compatibilité.</li>
        <li>Les offres retenues apparaissent dans <a routerLink="/jobs">Offres</a> et une notification vous prévient.</li>
        <li>Les réglages (horaires, mode, score minimum, quotas, documents autorisés) se font <strong>par campagne</strong>.</li>
        <li>« Tout arrêter » met immédiatement toutes les campagnes en pause et annule les recherches en cours.</li>
      </ul>
      <p class="muted small">Aucune candidature n'est envoyée à ce stade : la préparation et l'envoi des dossiers arriveront aux étapes suivantes.</p>
      <a class="btn btn-primary" routerLink="/campaigns">Gérer mes campagnes</a>
    </section>
  `,
})
export class AgentTab {}
