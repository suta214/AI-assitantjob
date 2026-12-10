import {
  CampaignMode,
  CampaignStatus,
  DayOfWeek,
  Funding,
  InstitutionType,
  OpportunityFamily,
  RemoteScope,
  ScheduleFrequency,
  VisaRequirement,
  WorkMode,
} from './models';

export const FAMILY_LABELS: Record<OpportunityFamily, string> = {
  JOB: 'Emploi',
  ACADEMIC: 'Études (licence, master, doctorat…)',
  SCHOLARSHIP: "Bourses d'études",
  TRAINING: 'Ausbildung, Dual Studium et formations',
};

export const FAMILY_SHORT: Record<OpportunityFamily, string> = {
  JOB: 'Emploi',
  ACADEMIC: 'Études',
  SCHOLARSHIP: 'Bourses',
  TRAINING: 'Formation',
};

export const FAMILY_ICONS: Record<OpportunityFamily, string> = {
  JOB: '💼',
  ACADEMIC: '🎓',
  SCHOLARSHIP: '🏅',
  TRAINING: '🛠',
};

/** Catégories proposées par famille (doivent correspondre au serveur, CampaignCategories). */
export const CATEGORIES_BY_FAMILY: Record<OpportunityFamily, string[]> = {
  JOB: ['CDI', 'CDD', 'INTERNSHIP', 'JUNIOR', 'SENIOR', 'GRADUATE', 'FREELANCE', 'APPRENTICESHIP', 'SPONTANEOUS'],
  ACADEMIC: ['BACHELOR', 'MASTER', 'MBA', 'PHD', 'FUNDED_PHD', 'ENGINEERING_SCHOOL', 'LANGUAGE_COURSE', 'EXCHANGE', 'MOBILITY'],
  SCHOLARSHIP: ['SCHOLARSHIP', 'FUNDED_PHD', 'MOBILITY', 'EXCHANGE'],
  TRAINING: ['AUSBILDUNG', 'DUAL_STUDIUM', 'PROFESSIONAL_TRAINING', 'LANGUAGE_COURSE'],
};

export const CATEGORY_LABELS: Record<string, string> = {
  CDI: 'CDI',
  CDD: 'CDD',
  INTERNSHIP: 'Stage',
  JUNIOR: 'Junior',
  SENIOR: 'Senior',
  GRADUATE: 'Graduate Program',
  FREELANCE: 'Freelance',
  APPRENTICESHIP: 'Alternance',
  SPONTANEOUS: 'Candidature spontanée',
  BACHELOR: 'Licence / Bachelor',
  MASTER: 'Master',
  MBA: 'MBA',
  PHD: 'Doctorat',
  FUNDED_PHD: 'Doctorat financé',
  ENGINEERING_SCHOOL: "École d'ingénieurs",
  LANGUAGE_COURSE: 'Cours de langue',
  EXCHANGE: "Programme d'échange",
  MOBILITY: 'Programme de mobilité',
  SCHOLARSHIP: "Bourse d'études",
  AUSBILDUNG: 'Ausbildung',
  DUAL_STUDIUM: 'Dual Studium',
  PROFESSIONAL_TRAINING: 'Formation professionnelle',
};

export const CAMPAIGN_STATUS_LABELS: Record<CampaignStatus, string> = {
  DRAFT: 'Brouillon',
  ACTIVE: 'Active',
  PAUSED: 'En pause',
  ENDED: 'Terminée',
  ARCHIVED: 'Archivée',
};

export const CAMPAIGN_MODE_LABELS: Record<CampaignMode, string> = {
  SEARCH_ONLY: 'Recherche uniquement',
  ASSISTED: 'Candidature assistée (recommandé)',
  AUTOMATIC: 'Candidature automatique',
};

export const CAMPAIGN_MODE_HINTS: Record<CampaignMode, string> = {
  SEARCH_ONLY: "L'agent cherche, analyse et vous présente les opportunités. Aucune candidature n'est préparée.",
  ASSISTED: "L'agent prépare le dossier complet (CV adapté, lettre, message) et attend votre validation avant tout envoi.",
  AUTOMATIC:
    "L'agent envoie lui-même les candidatures par email, selon vos règles (score minimum, quotas). Jamais de paiement, de CAPTCHA ni de déclaration officielle sans vous.",
};

export const CONTINENT_LABELS: Record<string, string> = {
  AF: 'Afrique',
  EU: 'Europe',
  AS: 'Asie',
  NA: 'Amérique du Nord',
  SA: 'Amérique du Sud',
  OC: 'Océanie',
  AN: 'Antarctique',
};

export const WORK_MODE_LABELS: Record<WorkMode, string> = {
  ONSITE: 'Sur site',
  HYBRID: 'Hybride',
  REMOTE: 'Télétravail',
};

export const REMOTE_SCOPE_LABELS: Record<RemoteScope, string> = {
  ANYWHERE: 'Télétravail sans restriction géographique',
  FROM_RESIDENCE: 'Télétravail accessible depuis mon pays de résidence',
};

export const VISA_REQUIREMENT_LABELS: Record<VisaRequirement, string> = {
  REQUIRED: 'Sponsoring de visa obligatoire',
  OPTIONAL: 'Sponsoring souhaité mais facultatif',
  NOT_NEEDED: "Pas besoin de visa",
};

export const INSTITUTION_TYPE_LABELS: Record<InstitutionType, string> = {
  ANY: 'Publiques et privées',
  PUBLIC: 'Publiques uniquement',
  PRIVATE: 'Privées uniquement',
};

export const FUNDING_LABELS: Record<Funding, string> = {
  ANY: 'Peu importe',
  PARTIAL: 'Financement partiel ou total',
  FULL: 'Financement total uniquement',
};

export const FREQUENCY_LABELS: Record<ScheduleFrequency, string> = {
  MANUAL: 'Manuelle (je lance moi-même)',
  DAILY: 'Tous les jours (ou certains jours)',
  WEEKLY: 'Chaque semaine',
};

export const DAY_LABELS: Record<DayOfWeek, string> = {
  MONDAY: 'Lun',
  TUESDAY: 'Mar',
  WEDNESDAY: 'Mer',
  THURSDAY: 'Jeu',
  FRIDAY: 'Ven',
  SATURDAY: 'Sam',
  SUNDAY: 'Dim',
};

export const EXECUTION_STATUS_LABELS: Record<string, string> = {
  PENDING: 'En attente',
  RUNNING: 'En cours…',
  SUCCEEDED: 'Terminée',
  FAILED: 'Échec',
  CANCELLED: 'Annulée',
};

export const LANGUAGE_CERTIFICATIONS = ['IELTS', 'TOEFL', 'TOEIC', 'Cambridge', 'TCF', 'TEF', 'DELF', 'DALF', 'Goethe', 'TestDaF', 'DSH', 'DELE', 'CILS', 'CELI', 'HSK', 'JLPT'];
