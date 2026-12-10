import { CATEGORIES_BY_FAMILY, FAMILY_SHORT } from './campaign-labels';
import { countryName, fold } from './geo';
import {
  CampaignRequest,
  ContractType,
  DocumentFile,
  DocumentType,
  OpportunityFamily,
  Preferences,
  Profile,
  WorkMode,
} from './models';

/**
 * Pré-remplissage d'une campagne à partir du profil, du CV importé et des préférences.
 * Règles transparentes, calculées dans le navigateur : aucune donnée n'est envoyée à un service extérieur.
 * Seuls les champs encore vides sont remplis ; ce que l'utilisateur a saisi n'est jamais écrasé.
 * Renvoie la liste lisible des champs remplis.
 */
export function prefillCampaign(
  r: CampaignRequest,
  profile: Profile | null,
  prefs: Preferences | null,
  docs: DocumentFile[],
): string[] {
  const filled: string[] = [];
  const c = r.criteria;
  const family = r.family;
  const isJob = family === 'JOB';
  const academicLike = family === 'ACADEMIC' || family === 'SCHOLARSHIP';

  const setList = (label: string, target: string[], values: (string | null | undefined)[], max = 20) => {
    if (target.length) return;
    const seen = new Set<string>();
    for (const v of values) {
      const t = (v ?? '').trim();
      if (t && !seen.has(fold(t)) && target.length < max) {
        seen.add(fold(t));
        target.push(t);
      }
    }
    if (target.length) filled.push(label);
  };

  // --- Zone : pays souhaités, pays de mobilité, sinon pays de résidence
  const residence = profile?.country ?? null;
  const countries = [...(prefs?.countries ?? []), ...(profile?.mobility?.countries ?? [])];
  if (!countries.length && residence) countries.push(residence);
  if (!c.geo.worldwide && !c.geo.continents.length) setList('pays', c.geo.countries, countries, 40);
  setList('villes', c.geo.cities, prefs?.cities ?? []);
  if (!c.geo.workModes.length && prefs) {
    const modes: Record<string, WorkMode[]> = { REMOTE_ONLY: ['REMOTE'], ONSITE_ONLY: ['ONSITE'], HYBRID_OK: ['HYBRID', 'REMOTE'] };
    const m = modes[prefs.remotePolicy];
    if (m) {
      c.geo.workModes.push(...m);
      filled.push('mode de travail');
    }
  }

  // --- Catégories
  if (!c.categories.length) {
    const cats = suggestedCategories(family, profile, prefs?.contractTypes ?? []);
    if (cats.length) {
      c.categories.push(...cats);
      filled.push('catégories');
    }
  }

  // --- Métiers, compétences, domaines
  const recentTitles = [...(profile?.experiences ?? [])]
    .sort((a, b) => (b.startDate ?? '').localeCompare(a.startDate ?? ''))
    .map((e) => e.title);
  const fields = (profile?.education ?? []).map((e) => e.field);
  if (isJob || family === 'TRAINING') {
    setList('intitulés de postes', c.titles, [...(prefs?.roles ?? []), profile?.headline, ...recentTitles.slice(0, 3)], 8);
    const skills = [...(profile?.skills ?? [])].sort((a, b) => rank(a.status) - rank(b.status)).map((s) => s.name);
    setList('compétences', c.skills, [...skills, ...(prefs?.keywords ?? [])], 20);
  }
  setList('domaines', c.domains, fields, 6);
  setList('mots-clés exclus', c.excludedKeywords, prefs?.excludedKeywords ?? []);
  setList(isJob ? 'entreprises exclues' : 'établissements exclus', c.excludedOrganizations, prefs?.excludedCompanies ?? []);

  // --- Langues parlées (code et niveau)
  if (!c.languages.length && profile?.languages?.length) {
    for (const l of profile.languages) if (l.code) c.languages.push({ code: l.code, level: l.level });
    if (c.languages.length) filled.push('langues');
  }

  // --- Conditions d'emploi
  if (c.job && (isJob || family === 'TRAINING')) {
    const j = c.job;
    const before = JSON.stringify(j);
    if (j.experienceMax == null && prefs?.maxExperienceYears != null) j.experienceMax = prefs.maxExperienceYears;
    if (j.salaryMin == null && prefs?.minSalary != null) {
      j.salaryMin = prefs.minSalary;
      j.currency ??= prefs.salaryCurrency || null;
    }
    if (j.educationLevel == null) j.educationLevel = highestEducation(profile)?.degree?.slice(0, 60) || null;
    if (j.availableFrom == null && profile?.availability?.date) j.availableFrom = profile.availability.date;
    if (j.visa == null && prefs?.needsVisaSponsorship && r.criteria.geo.countries.length && residence
      && !r.criteria.geo.countries.includes(residence)) {
      j.visa = 'REQUIRED';
    }
    if (JSON.stringify(j) !== before) filled.push(isJob ? 'conditions du poste' : 'conditions de la formation');
  }

  // --- Critères académiques
  if (c.academic && family !== 'JOB') {
    const a = c.academic;
    const before = JSON.stringify(a);
    if (!a.speciality) a.speciality = highestEducation(profile)?.field?.slice(0, 100) || null;
    if (!a.teachingLanguages.length) {
      a.teachingLanguages.push(
        ...(profile?.languages ?? [])
          .filter((l) => l.code && (l.level === 'B2' || l.level === 'C1' || l.level === 'C2' || l.level === 'NATIVE'))
          .map((l) => l.code),
      );
    }
    if (!a.acceptedDiplomas.length) {
      a.acceptedDiplomas.push(...(profile?.education ?? []).map((e) => [e.degree, e.field].filter(Boolean).join(' ')).filter(Boolean).slice(0, 10));
    }
    if (family === 'SCHOLARSHIP' && !a.scholarshipRequired) a.scholarshipRequired = true;
    if (JSON.stringify(a) !== before) filled.push('critères académiques');
  }

  // --- Planification et seuil selon les préférences
  if (prefs) {
    if (r.minScore === 60 && prefs.reviewThreshold && prefs.reviewThreshold !== 60) {
      r.minScore = prefs.reviewThreshold;
      filled.push('score minimum');
    }
  }

  // --- Documents : dernière version de chaque pièce utile
  if (!r.documentIds.length && docs.length) {
    const wanted: DocumentType[] = isJob
      ? ['CV', 'COVER_LETTER', 'DIPLOMA', 'RECOMMENDATION', 'PORTFOLIO']
      : family === 'TRAINING'
        ? ['CV', 'COVER_LETTER', 'DIPLOMA', 'TRANSCRIPT', 'LANGUAGE_CERT']
        : ['CV_ACADEMIC', 'DIPLOMA', 'TRANSCRIPT', 'LANGUAGE_CERT', 'RECOMMENDATION', 'COVER_LETTER'];
    const hasAcademicCv = docs.some((d) => d.type === 'CV_ACADEMIC');
    if (academicLike && !hasAcademicCv) wanted.push('CV');
    for (const t of wanted) {
      const latest = docs.filter((d) => d.type === t).sort((a, b) => b.version - a.version)[0];
      if (latest) r.documentIds.push(latest.id);
    }
    if (r.documentIds.length) filled.push('documents');
  }

  // --- Nom proposé
  if (!r.name.trim()) {
    const what = isJob ? (c.titles[0] ?? FAMILY_SHORT[family]) : labelForAcademic(family, c.categories);
    const where = c.geo.countries.slice(0, 3).map((x) => countryName(x)).join(', ');
    r.name = (where ? `${what} — ${where}` : what).slice(0, 120);
    filled.push('nom');
  }
  return filled;
}

function rank(status: string): number {
  return status === 'CONFIRMED' ? 0 : status === 'UNKNOWN' ? 1 : 2;
}

/** Diplôme le plus récent (année la plus élevée). */
function highestEducation(profile: Profile | null) {
  return [...(profile?.education ?? [])].sort((a, b) => (b.year ?? 0) - (a.year ?? 0))[0];
}

/** Niveau académique déduit du diplôme le plus élevé : licence → master ; master → doctorat. */
export function suggestedCategories(family: OpportunityFamily, profile: Profile | null, contracts: ContractType[]): string[] {
  const allowed = CATEGORIES_BY_FAMILY[family];
  if (family === 'JOB') {
    return contracts.filter((t) => allowed.includes(t));
  }
  if (family === 'TRAINING') {
    const t = contracts.filter((x) => x === 'AUSBILDUNG' || x === 'DUAL_STUDIUM');
    return t.length ? t : ['AUSBILDUNG', 'DUAL_STUDIUM'];
  }
  if (family === 'SCHOLARSHIP') return ['SCHOLARSHIP'];
  const degrees = fold((profile?.education ?? []).map((e) => e.degree).join(' '));
  if (/(master|mastere|msc|m\.sc|ingenieur|engineer|bac\s*\+\s*5)/.test(degrees)) return ['PHD', 'FUNDED_PHD'];
  if (/(licence|bachelor|bsc|b\.sc|bac\s*\+\s*3|dut|bts|deug)/.test(degrees)) return ['MASTER'];
  return degrees ? ['BACHELOR'] : ['MASTER'];
}

function labelForAcademic(family: OpportunityFamily, cats: string[]): string {
  if (family === 'SCHOLARSHIP') return "Bourses d'études";
  if (family === 'TRAINING') return 'Ausbildung et Dual Studium';
  if (cats.includes('PHD') || cats.includes('FUNDED_PHD')) return 'Doctorats';
  if (cats.includes('MASTER')) return 'Masters';
  return 'Études';
}
