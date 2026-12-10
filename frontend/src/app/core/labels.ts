import { COUNTRIES } from './geo';
import {
  AgentMode,
  AgentStatus,
  ApplicationStatus,
  ConfirmationType,
  ContractType,
  CriterionStatus,
  Decision,
  DocumentType,
  Eligibility,
  FactStatus,
  LanguageLevel,
  MessageClassification,
  RemotePolicy,
  RemoteType,
  RunStatus,
  SearchFrequency,
  SkillLevel,
  SourceType,
  VisaStatus,
  WorkAuthStatus,
  Workflow,
} from './models';

/** Libellés français des énumérations de l'API. */

export const APPLICATION_STATUS_LABELS: Record<ApplicationStatus, string> = {
  SELECTED: 'Sélectionnée',
  GENERATING: 'Génération en cours',
  DRAFT: 'Brouillon',
  PENDING_APPROVAL: 'À valider',
  APPROVED: 'Approuvée',
  SENDING: "En cours d'envoi",
  SENT: 'Envoyée',
  REPLIED: 'Réponse',
  INTERVIEW: 'Entretien',
  REJECTED: 'Refus',
  CLOSED: 'Clôturée',
  BLOCKED: 'Bloquée',
  EXPIRED: 'Expirée',
  FAILED: 'Échec',
  TO_VERIFY: 'À vérifier',
};

export const ALL_APPLICATION_STATUSES = Object.keys(APPLICATION_STATUS_LABELS) as ApplicationStatus[];

export const CONTRACT_TYPE_LABELS: Record<ContractType, string> = {
  CDI: 'CDI',
  CDD: 'CDD',
  INTERNSHIP: 'Stage',
  GRADUATE: 'Programme jeune diplômé',
  AUSBILDUNG: 'Ausbildung (formation en alternance, Allemagne)',
  DUAL_STUDIUM: 'Dual Studium (études en alternance, Allemagne)',
  FREELANCE: 'Freelance',
  OTHER: 'Autre',
};

export const REMOTE_POLICY_LABELS: Record<RemotePolicy, string> = {
  ANY: 'Indifférent',
  REMOTE_ONLY: 'Télétravail uniquement',
  HYBRID_OK: 'Hybride accepté',
  ONSITE_ONLY: 'Sur site uniquement',
};

export const REMOTE_TYPE_LABELS: Record<RemoteType, string> = {
  REMOTE: 'Télétravail',
  HYBRID: 'Hybride',
  ONSITE: 'Sur site',
  UNKNOWN: 'Non précisé',
};

export const VISA_LABELS: Record<VisaStatus, string> = {
  CONFIRMED: 'Confirmé',
  REFUSED: 'Refusé',
  UNKNOWN: 'À vérifier',
};

export const DECISION_LABELS: Record<Decision, string> = {
  PREPARE: 'À préparer',
  REVIEW: 'À examiner',
  ARCHIVE: 'À archiver',
  BLOCKED: 'Bloquée',
};

export const ELIGIBILITY_LABELS: Record<Eligibility, string> = {
  ELIGIBLE: 'Éligible',
  NEEDS_CHECK: 'À vérifier',
  BLOCKED: 'Bloquée',
};

export const CRITERION_STATUS_LABELS: Record<CriterionStatus, string> = {
  MET: 'Satisfait',
  PARTIAL: 'Partiel',
  MISSING: 'Manquant',
  UNCERTAIN: 'Incertain',
};

export const CRITERION_STATUS_ICONS: Record<CriterionStatus, string> = {
  MET: '✔',
  PARTIAL: '◐',
  MISSING: '✘',
  UNCERTAIN: '?',
};

export const FACT_STATUS_LABELS: Record<FactStatus, string> = {
  CONFIRMED: 'Confirmé',
  UNKNOWN: 'À vérifier',
};

export const WORK_AUTH_LABELS: Record<WorkAuthStatus, string> = {
  AUTHORIZED: 'Autorisée',
  NOT_AUTHORIZED: 'Non autorisée',
  UNKNOWN: 'Inconnue',
};

export const SKILL_LEVEL_LABELS: Record<SkillLevel, string> = {
  BEGINNER: 'Débutant',
  INTERMEDIATE: 'Intermédiaire',
  ADVANCED: 'Avancé',
  EXPERT: 'Expert',
};

export const LANGUAGE_LEVELS: LanguageLevel[] = ['A1', 'A2', 'B1', 'B2', 'C1', 'C2', 'NATIVE'];
export const LANGUAGE_LEVEL_LABELS: Record<LanguageLevel, string> = {
  A1: 'A1',
  A2: 'A2',
  B1: 'B1',
  B2: 'B2',
  C1: 'C1',
  C2: 'C2',
  NATIVE: 'Langue maternelle',
};

export const CONFIRMATION_LABELS: Record<ConfirmationType, string> = {
  VISA: "Je confirme l'exactitude des déclarations concernant le visa / droit au travail.",
  SALARY: 'Je confirme les prétentions salariales indiquées dans ce dossier.',
  AVAILABILITY: 'Je confirme la date de disponibilité indiquée dans ce dossier.',
  CONSENT:
    'Je confirme les consentements déclarés dans ce dossier (par exemple le traitement de mes données par le recruteur).',
};

export const CONFIRMATION_SHORT_LABELS: Record<ConfirmationType, string> = {
  VISA: 'Visa / droit au travail',
  SALARY: 'Salaire',
  AVAILABILITY: 'Disponibilité',
  CONSENT: 'Consentement',
};

export const MESSAGE_CLASSIFICATION_LABELS: Record<MessageClassification, string> = {
  ACKNOWLEDGEMENT: 'Accusé de réception',
  REJECTION: 'Refus',
  INTERVIEW: "Invitation à l'entretien",
  INFO_REQUEST: "Demande d'informations",
  OTHER: 'Autre',
};

export const AGENT_STATUS_LABELS: Record<AgentStatus, string> = {
  ACTIVE: 'Actif',
  PAUSED: 'Suspendu',
  STOPPED: 'Arrêté',
};

export const AGENT_MODE_LABELS: Record<AgentMode, string> = {
  OBSERVATION: 'Observation',
  ASSISTED: 'Assisté',
  AUTO: 'Automatique encadré',
};

export const RUN_STATUS_LABELS: Record<RunStatus, string> = {
  RUNNING: 'En cours',
  SUCCESS: 'Réussie',
  PARTIAL: 'Partielle',
  FAILED: 'Échec',
  TIMEOUT: 'Délai dépassé',
};

export const WORKFLOW_LABELS: Record<Workflow, string> = {
  W01_SEARCH: 'Recherche d’offres',
  W02_PREPARE: 'Préparation des dossiers',
  W03_SEND: 'Envoi automatique',
  W04_FOLLOWUP: 'Suivi et relances',
  MANUAL_SEARCH: 'Recherche manuelle',
};

export const DOCUMENT_TYPE_LABELS: Record<DocumentType, string> = {
  CV: 'CV professionnel',
  CV_ACADEMIC: 'CV académique',
  COVER_LETTER: 'Lettre de motivation',
  DIPLOMA: 'Diplôme',
  TRANSCRIPT: 'Relevé de notes',
  LANGUAGE_CERT: 'Certificat de langue',
  RECOMMENDATION: 'Lettre de recommandation',
  PORTFOLIO: 'Portfolio',
  CERTIFICATE: 'Attestation',
  OTHER: 'Autre',
};

export const SEARCH_FREQUENCY_LABELS: Record<SearchFrequency, string> = {
  DAILY: 'Une fois par jour',
  TWICE_DAILY: 'Deux fois par jour',
  WEEKLY: 'Une fois par semaine',
};

/** Langues proposées pour un document (CV dans la langue de l'offre). */
export const DOCUMENT_LANGUAGE_LABELS: Record<string, string> = {
  fr: 'Français',
  en: 'Anglais',
  de: 'Allemand',
  es: 'Espagnol',
  it: 'Italien',
  ar: 'Arabe',
};

export const SOURCE_TYPE_LABELS: Record<SourceType, string> = {
  API: 'API',
  RSS: 'Flux RSS',
  MANUAL: 'Manuelle',
  PAGE: 'Page officielle (lue par l\'IA)',
};

/** Petite liste de pays courants (codes ISO 3166-1 alpha-2) ; la saisie libre reste possible. */
/** Tous les pays du monde (GeoNames, noms français). */
export const COMMON_COUNTRIES: { code: string; name: string }[] = COUNTRIES.map((c) => ({ code: c.code, name: c.name }));

export function countryName(code: string | null | undefined): string {
  if (!code) return '—';
  const found = COMMON_COUNTRIES.find((c) => c.code === code.toUpperCase());
  return found ? found.name : code.toUpperCase();
}

export const LANGUAGES: { code: string; name: string }[] = [
  { code: 'fr', name: 'Français' },
  { code: 'en', name: 'Anglais' },
  { code: 'ar', name: 'Arabe' },
  { code: 'zgh', name: 'Amazighe' },
  { code: 'de', name: 'Allemand' },
  { code: 'es', name: 'Espagnol' },
  { code: 'it', name: 'Italien' },
  { code: 'pt', name: 'Portugais' },
  { code: 'nl', name: 'Néerlandais' },
  { code: 'tr', name: 'Turc' },
  { code: 'ru', name: 'Russe' },
  { code: 'zh', name: 'Chinois' },
  { code: 'ja', name: 'Japonais' },
  { code: 'ko', name: 'Coréen' },
  { code: 'hi', name: 'Hindi' },
  { code: 'pl', name: 'Polonais' },
  { code: 'ro', name: 'Roumain' },
  { code: 'sv', name: 'Suédois' },
  { code: 'no', name: 'Norvégien' },
  { code: 'da', name: 'Danois' },
  { code: 'fi', name: 'Finnois' },
  { code: 'el', name: 'Grec' },
  { code: 'cs', name: 'Tchèque' },
  { code: 'hu', name: 'Hongrois' },
  { code: 'uk', name: 'Ukrainien' },
  { code: 'he', name: 'Hébreu' },
  { code: 'fa', name: 'Persan' },
  { code: 'ur', name: 'Ourdou' },
  { code: 'id', name: 'Indonésien' },
  { code: 'ms', name: 'Malais' },
  { code: 'th', name: 'Thaï' },
  { code: 'vi', name: 'Vietnamien' },
  { code: 'sw', name: 'Swahili' },
];

/** Alias conservé pour les écrans existants. */
export const COMMON_LANGUAGES = LANGUAGES;

export function languageName(code: string): string {
  return LANGUAGES.find((l) => l.code === code)?.name ?? code;
}

export const COMMON_TIMEZONES = [
  'Africa/Casablanca',
  'Europe/Paris',
  'Europe/Berlin',
  'Europe/Brussels',
  'Europe/Zurich',
  'Europe/Amsterdam',
  'Europe/Luxembourg',
  'Europe/Madrid',
  'Europe/Dublin',
  'Europe/London',
  'America/Toronto',
  'America/Montreal',
  'America/New_York',
  'Asia/Dubai',
  'UTC',
];

export const CURRENCIES = ['MAD', 'EUR', 'CHF', 'GBP', 'CAD', 'USD', 'AED'];
