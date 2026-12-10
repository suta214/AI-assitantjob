/**
 * Modèles typés reflétant le contrat REST décrit dans docs/api.md (v1).
 * Toute évolution du contrat doit être répercutée ici.
 */

// ---------------------------------------------------------------- Énumérations
export type FactStatus = 'CONFIRMED' | 'UNKNOWN';
export type WorkAuthStatus = 'AUTHORIZED' | 'NOT_AUTHORIZED' | 'UNKNOWN';
export type VisaStatus = 'CONFIRMED' | 'REFUSED' | 'UNKNOWN';
export type ContractType =
  | 'CDI'
  | 'CDD'
  | 'INTERNSHIP'
  | 'GRADUATE'
  | 'AUSBILDUNG'
  | 'DUAL_STUDIUM'
  | 'FREELANCE'
  | 'OTHER';
export type RemotePolicy = 'ANY' | 'REMOTE_ONLY' | 'HYBRID_OK' | 'ONSITE_ONLY';
export type RemoteType = 'REMOTE' | 'HYBRID' | 'ONSITE' | 'UNKNOWN';
export type Decision = 'PREPARE' | 'REVIEW' | 'ARCHIVE' | 'BLOCKED';
export type Eligibility = 'ELIGIBLE' | 'NEEDS_CHECK' | 'BLOCKED';
export type CriterionStatus = 'MET' | 'PARTIAL' | 'MISSING' | 'UNCERTAIN';
export type ApplicationStatus =
  | 'SELECTED'
  | 'GENERATING'
  | 'DRAFT'
  | 'PENDING_APPROVAL'
  | 'APPROVED'
  | 'SENDING'
  | 'SENT'
  | 'REPLIED'
  | 'INTERVIEW'
  | 'REJECTED'
  | 'CLOSED'
  | 'BLOCKED'
  | 'EXPIRED'
  | 'FAILED'
  | 'TO_VERIFY';
export type Channel = 'EMAIL' | 'MANUAL';
export type ConfirmationType = 'VISA' | 'SALARY' | 'AVAILABILITY' | 'CONSENT';
export type MessageClassification =
  | 'ACKNOWLEDGEMENT'
  | 'REJECTION'
  | 'INTERVIEW'
  | 'INFO_REQUEST'
  | 'OTHER';
export type AgentStatus = 'ACTIVE' | 'PAUSED' | 'STOPPED';
export type AgentMode = 'OBSERVATION' | 'ASSISTED' | 'AUTO';
export type RunStatus = 'RUNNING' | 'SUCCESS' | 'PARTIAL' | 'FAILED' | 'TIMEOUT';
export type DocumentType =
  | 'CV'
  | 'CV_ACADEMIC'
  | 'COVER_LETTER'
  | 'DIPLOMA'
  | 'TRANSCRIPT'
  | 'LANGUAGE_CERT'
  | 'RECOMMENDATION'
  | 'PORTFOLIO'
  | 'CERTIFICATE'
  | 'OTHER';
export type Role = 'CANDIDATE' | 'ADMIN';
export type SkillLevel = 'BEGINNER' | 'INTERMEDIATE' | 'ADVANCED' | 'EXPERT';
export type LanguageLevel = 'A1' | 'A2' | 'B1' | 'B2' | 'C1' | 'C2' | 'NATIVE';
export type SearchFrequency = 'DAILY' | 'TWICE_DAILY' | 'WEEKLY';
export type Workflow = 'W01_SEARCH' | 'W02_PREPARE' | 'W03_SEND' | 'W04_FOLLOWUP' | 'MANUAL_SEARCH';
export type NotificationType =
  | 'DAILY_SUMMARY'
  | 'INTERVIEW'
  | 'CONNECTOR_ERROR'
  | 'TO_VALIDATE'
  | 'FOLLOW_UP'
  | 'REMINDER'
  | 'INFO';
export type SourceType = 'API' | 'RSS' | 'MANUAL' | 'PAGE';
export type MailMode = 'GMAIL' | 'DRY_RUN';

// ---------------------------------------------------------------- Transverse
export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface ProblemDetail {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  code?: string;
  correlationId?: string;
  errors?: Record<string, string>;
}

// ---------------------------------------------------------------- Auth
export interface User {
  id: string;
  email: string;
  fullName: string;
  role: Role;
  onboardingCompleted: boolean;
  createdAt: string;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface RegisterRequest {
  email: string;
  password: string;
  fullName: string;
}

// ---------------------------------------------------------------- Profil
export interface Skill {
  name: string;
  level: SkillLevel | null;
  status: FactStatus;
}

export interface Language {
  code: string;
  name: string;
  level: LanguageLevel | null;
  certified: boolean;
  status: FactStatus;
}

export interface Experience {
  title: string;
  company: string;
  location: string;
  /** Mois `YYYY-MM`. */
  startDate: string | null;
  endDate: string | null;
  description: string;
  status: FactStatus;
}

export interface Education {
  degree: string;
  school: string;
  field: string;
  year: number | null;
  status: FactStatus;
}

export interface Availability {
  date: string | null;
  noticeWeeks: number | null;
  status: FactStatus;
}

export interface Mobility {
  countries: string[];
  willingToRelocate: boolean;
  status: FactStatus;
}

export interface WorkAuthorization {
  country: string;
  status: WorkAuthStatus;
  note: string;
}

export interface SalaryExpectation {
  min: number | null;
  currency: string;
  status: FactStatus;
}

export interface Profile {
  fullName: string;
  headline: string | null;
  email: string | null;
  phone: string | null;
  city: string | null;
  country: string | null;
  summary: string | null;
  skills: Skill[];
  languages: Language[];
  experiences: Experience[];
  education: Education[];
  experienceYears: number | null;
  experienceStatus: FactStatus;
  availability: Availability;
  mobility: Mobility;
  workAuthorizations: WorkAuthorization[];
  salaryExpectation: SalaryExpectation;
  updatedAt?: string | null;
}

// ---------------------------------------------------------------- Documents
export interface DocumentFile {
  id: string;
  type: DocumentType;
  filename: string;
  mimeType: string;
  size: number;
  version: number;
  checksum: string;
  createdAt: string;
  /** Langue du document (fr, en, de, es, it, ar), détectée à l'import ; null si inconnue. */
  language: string | null;
}

export interface CvExtraction {
  fullName: string | null;
  headline: string | null;
  linkedin: string | null;
  skills: string[];
  languages: { code: string; name: string; level: LanguageLevel | null }[];
  emails: string[];
  phones: string[];
  education: { degree: string; school: string; field: string; year: number | null }[];
  experiences: { title: string; company: string; location: string; startDate: string | null; endDate: string | null; description: string }[];
  textPreview: string;
}

// ---------------------------------------------------------------- Préférences / consentements
export interface Preferences {
  roles: string[];
  keywords: string[];
  countries: string[];
  cities: string[];
  remotePolicy: RemotePolicy;
  contractTypes: ContractType[];
  minSalary: number | null;
  salaryCurrency: string;
  languages: string[];
  maxExperienceYears: number | null;
  needsVisaSponsorship: boolean;
  excludedCompanies: string[];
  excludedKeywords: string[];
  searchFrequency: SearchFrequency;
  prepareThreshold: number;
  reviewThreshold: number;
}

export interface Consents {
  dataProcessing: boolean;
  aiProcessing: boolean;
  mailboxReading: boolean;
  updatedAt?: string | null;
}

// ---------------------------------------------------------------- Offres
export interface JobListItem {
  id: string;
  title: string;
  company: string;
  location: string;
  country: string;
  remoteType: RemoteType;
  contractType: ContractType | null;
  sourceName: string;
  canonicalUrl: string;
  publishedAt: string | null;
  expired: boolean;
  visaStatus: VisaStatus;
  score: number | null;
  decision: Decision | null;
  saved: boolean;
  archived: boolean;
  applicationId: string | null;
  applicationStatus: ApplicationStatus | null;
  family: OpportunityFamily;
  availability: OfferAvailability;
  deadlineAt: string | null;
  collectedAt: string | null;
  lastVerifiedAt: string | null;
}

/** Statut des candidatures d'une opportunité : jamais « ouverte » sans source fiable. */
export type OfferAvailability = 'OPEN' | 'CLOSED' | 'TO_VERIFY';

export interface Criterion {
  key: string;
  label: string;
  weight: number;
  coefficient: number;
  points: number;
  status: CriterionStatus;
  detail: string;
}

export interface Match {
  score: number;
  decision: Decision;
  eligibility: Eligibility;
  criteria: Criterion[];
  blockers: string[];
  unknowns: string[];
  modelVersion: string;
  computedAt: string;
}

export interface JobDetail extends JobListItem {
  description: string;
  recipientEmail: string | null;
  languageRequirements: string[];
  match: Match | null;
}

export interface JobSearchParams {
  q?: string;
  country?: string;
  family?: OpportunityFamily;
  minScore?: number;
  visa?: VisaStatus;
  decision?: Decision;
  saved?: boolean;
  includeExpired?: boolean;
  sort?: 'score' | 'date';
  page?: number;
  size?: number;
}

export interface JobImportRequest {
  url: string;
  title: string;
  company: string | null;
  location: string | null;
  country: string | null;
  description: string;
  recipientEmail?: string | null;
  contractType?: ContractType | null;
  remoteType?: RemoteType | null;
}

/** Champs lus sur la page de l'annonce (à relire avant import). */
export interface JobPreview {
  url: string;
  title: string | null;
  company: string | null;
  location: string | null;
  country: string | null;
  description: string | null;
  contractType: ContractType | null;
  remoteType: RemoteType | null;
  method: "JOB_POSTING" | "PAGE_TEXT";
  warnings: string[];
}

// ---------------------------------------------------------------- Candidatures
export interface ApplicationListItem {
  id: string;
  jobId: string;
  jobTitle: string;
  company: string;
  country: string;
  status: ApplicationStatus;
  channel: Channel;
  recipient: string | null;
  score: number | null;
  createdAt: string;
  sentAt: string | null;
  lastMessageAt: string | null;
  followUpDue: boolean;
}

export interface ApplicationAnswer {
  question: string;
  answer: string;
  category: ConfirmationType | null;
}

export interface HistoryEntry {
  at: string;
  action: string;
  fromStatus: ApplicationStatus | '' | null;
  toStatus: ApplicationStatus | '' | null;
  detail: string | null;
}

export interface Message {
  id: string;
  direction: 'INBOUND' | 'OUTBOUND';
  subject: string;
  snippet: string;
  receivedAt: string;
  classification: MessageClassification | null;
  suggestedClassification: MessageClassification | null;
  confirmed: boolean;
}

export interface ApplicationDetail extends ApplicationListItem {
  job: JobDetail;
  coverLetter: string;
  emailSubject: string;
  emailBody: string;
  cvVariant: string;
  answers: ApplicationAnswer[];
  baseCv: DocumentFile | null;
  attachments: DocumentFile[];
  warnings: string[];
  violations: string[];
  factsUsed: string[];
  requiredConfirmations: ConfirmationType[];
  contentVersion: number;
  approvedVersion: number | null;
  approvedAt: string | null;
  modelVersion: string | null;
  notes: string | null;
  history: HistoryEntry[];
  messages: Message[];
  sendError: string | null;
  externalId: string | null;
  interviewAt: string | null;
  interviewNote: string | null;
}

export type AgendaType = 'INTERVIEW' | 'DEADLINE' | 'FOLLOW_UP';

export interface AgendaItem {
  type: AgendaType;
  at: string;
  title: string;
  detail: string;
  link: string;
  overdue: boolean;
}

export interface ApplicationUpdateRequest {
  coverLetter: string;
  emailSubject: string;
  emailBody: string;
  answers: ApplicationAnswer[];
  cvVariant: string;
  recipient: string | null;
  attachmentIds: string[];
}

export interface ApplicationSearchParams {
  status?: ApplicationStatus[];
  page?: number;
  size?: number;
}

export interface FollowUpDraft {
  subject: string;
  body: string;
}

export interface ManualMessageRequest {
  subject: string;
  body: string;
  receivedAt: string;
}

// ---------------------------------------------------------------- Agent
export interface AgentRun {
  id: string;
  workflow: Workflow;
  status: RunStatus;
  startedAt: string;
  endedAt: string | null;
  errorCode: string | null;
  summary: string | null;
}

export interface AgentState {
  status: AgentStatus;
  mode: AgentMode;
  dailySendQuota: number;
  sentToday: number;
  searchHour: number;
  timezone: string;
  followUpDays: number;
  activeFrom: number;
  activeTo: number;
  lastRun: AgentRun | null;
  nextRunAt: string | null;
  lastError: string | null;
}

export interface AgentSettings {
  mode: AgentMode;
  dailySendQuota: number;
  searchHour: number;
  timezone: string;
  followUpDays: number;
  activeFrom: number;
  activeTo: number;
}

// ---------------------------------------------------------------- Tableau de bord / notifications
export interface Dashboard {
  offersDetected: number;
  offersNew24h: number;
  toValidate: number;
  sent: number;
  interviews: number;
  replies: number;
  responseRate: number;
  agent: AgentState;
  recentJobs: JobListItem[];
  pendingApplications: ApplicationListItem[];
}

export interface AppNotification {
  id: string;
  type: NotificationType;
  title: string;
  body: string;
  link: string | null;
  read: boolean;
  createdAt: string;
}

// ---------------------------------------------------------------- Connecteurs / sources / admin
export interface Connectors {
  gmail: {
    available: boolean;
    connected: boolean;
    email: string | null;
    connectedAt: string | null;
    canRead: boolean;
  };
  llm: { provider: string; model: string; configured: boolean };
  mailMode: MailMode;
}

export interface SourcePreviewItem {
  title: string;
  url: string;
  organization: string | null;
  location: string | null;
  deadline: string | null;
}

export interface Source {
  id: string;
  name: string;
  type: SourceType;
  baseUrl: string;
  enabled: boolean;
  lastSync: string | null;
  termsNote: string | null;
  lastError?: string | null;
  family: OpportunityFamily;
  official: boolean;
}

export interface SourceCreateRequest {
  name: string;
  type: SourceType;
  baseUrl: string;
  termsNote: string;
  family: OpportunityFamily;
  official: boolean;
}

export interface SourceUpdateRequest {
  enabled: boolean;
  termsNote: string;
}

export interface AdminRun {
  id: string;
  userId: string;
  workflow: Workflow;
  status: RunStatus;
  startedAt: string;
  endedAt: string | null;
  errorCode: string | null;
}

export interface AdminStats {
  users: number;
  activeAgents: number;
  runs24h: number;
  failedRuns24h: number;
  sends24h: number;
  aiCalls24h: number;
  aiTokens24h: number;
}

// --- Campagnes (OpportunityAI, étape S1/S2) ---
export type OpportunityFamily = 'JOB' | 'ACADEMIC' | 'SCHOLARSHIP' | 'TRAINING';
export type CampaignStatus = 'DRAFT' | 'ACTIVE' | 'PAUSED' | 'ENDED' | 'ARCHIVED';
export type CampaignMode = 'SEARCH_ONLY' | 'ASSISTED' | 'AUTOMATIC';
export type WorkMode = 'ONSITE' | 'HYBRID' | 'REMOTE';
export type RemoteScope = 'ANYWHERE' | 'FROM_RESIDENCE';
export type VisaRequirement = 'REQUIRED' | 'OPTIONAL' | 'NOT_NEEDED';
export type InstitutionType = 'ANY' | 'PUBLIC' | 'PRIVATE';
export type Funding = 'ANY' | 'PARTIAL' | 'FULL';
export type ScheduleFrequency = 'MANUAL' | 'DAILY' | 'WEEKLY';
export type DayOfWeek = 'MONDAY' | 'TUESDAY' | 'WEDNESDAY' | 'THURSDAY' | 'FRIDAY' | 'SATURDAY' | 'SUNDAY';

export interface CampaignGeo {
  worldwide: boolean;
  continents: string[];
  countries: string[];
  regions: string[];
  cities: string[];
  excludedCountries: string[];
  excludedCities: string[];
  workModes: WorkMode[];
  remoteScope: RemoteScope;
}

export interface LanguageRequirement {
  code: string;
  level: LanguageLevel | null;
}

export interface JobCriteria {
  experienceMin: number | null;
  experienceMax: number | null;
  educationLevel: string | null;
  salaryMin: number | null;
  salaryMax: number | null;
  currency: string | null;
  visa: VisaRequirement | null;
  availableFrom: string | null;
}

export interface AcademicCriteria {
  speciality: string | null;
  institutionType: InstitutionType | null;
  teachingLanguages: string[];
  certifications: string[];
  maxTuition: number | null;
  maxApplicationFee: number | null;
  monthlyBudget: number | null;
  currency: string | null;
  scholarshipRequired: boolean;
  funding: Funding | null;
  acceptedDiplomas: string[];
  minGrade: number | null;
  intake: string | null;
  deadlineAfter: string | null;
  withoutGreGmat: boolean;
  conditionalAdmission: boolean;
  workWhileStudying: boolean;
}

export interface CampaignCriteria {
  geo: CampaignGeo;
  categories: string[];
  customCategories: string[];
  titles: string[];
  domains: string[];
  skills: string[];
  sectors: string[];
  requiredKeywords: string[];
  excludedKeywords: string[];
  targetOrganizations: string[];
  excludedOrganizations: string[];
  languages: LanguageRequirement[];
  publishedWithinDays: number | null;
  job: JobCriteria | null;
  academic: AcademicCriteria | null;
}

export interface CampaignSchedule {
  frequency: ScheduleFrequency;
  times: string[];
  days: DayOfWeek[];
  timezone: string;
}

export interface CampaignRequest {
  name: string;
  family: OpportunityFamily;
  mode: CampaignMode;
  criteria: CampaignCriteria;
  schedule: CampaignSchedule;
  minScore: number;
  dailyQuota: number;
  weeklyQuota: number;
  documentIds: string[];
  startsOn: string | null;
  endsOn: string | null;
  version?: number | null;
}

export interface Campaign extends CampaignRequest {
  id: string;
  status: CampaignStatus;
  criteriaVersion: number;
  nextRunAt: string | null;
  lastRunAt: string | null;
  createdAt: string;
  updatedAt: string;
  version: number;
  lastExecution: CampaignExecution | null;
}

export interface CampaignExecution {
  id: string;
  trigger: 'MANUAL' | 'SCHEDULED';
  status: 'PENDING' | 'RUNNING' | 'SUCCEEDED' | 'FAILED' | 'CANCELLED';
  criteriaVersion: number;
  startedAt: string;
  endedAt: string | null;
  foundCount: number;
  newCount: number;
  errorCode: string | null;
  summary: string | null;
}
