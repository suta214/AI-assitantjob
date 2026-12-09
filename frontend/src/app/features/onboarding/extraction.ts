import { CvExtraction, Profile } from '../../core/models';

export interface ExtractionSelection {
  skills: string[];
  /** Indices des langues retenues dans `CvExtraction.languages`. */
  languages: number[];
  email: string | null;
  phone: string | null;
}

/**
 * Ajoute au profil uniquement les éléments explicitement cochés par l'utilisatrice / l'utilisateur.
 * Les doublons (même nom de compétence, même code langue) sont ignorés. Renvoie le nombre d'éléments ajoutés.
 */
export function applyExtraction(profile: Profile, ex: CvExtraction, sel: ExtractionSelection): number {
  let count = 0;
  const knownSkills = new Set(profile.skills.map((s) => s.name.trim().toLowerCase()));
  for (const name of sel.skills) {
    const key = name.trim().toLowerCase();
    if (!key || knownSkills.has(key)) continue;
    profile.skills.push({ name: name.trim(), level: null, status: 'CONFIRMED' });
    knownSkills.add(key);
    count++;
  }
  const knownLangs = new Set(profile.languages.map((l) => (l.code || l.name).toLowerCase()));
  for (const index of sel.languages) {
    const l = ex.languages[index];
    if (!l) continue;
    const key = (l.code || l.name).toLowerCase();
    if (knownLangs.has(key)) continue;
    profile.languages.push({ code: l.code, name: l.name, level: l.level, certified: false, status: 'CONFIRMED' });
    knownLangs.add(key);
    count++;
  }
  if (sel.email) {
    profile.email = sel.email;
    count++;
  }
  if (sel.phone) {
    profile.phone = sel.phone;
    count++;
  }
  return count;
}

export interface AutofillResult {
  identity: number;
  skills: number;
  languages: number;
  education: number;
  experiences: number;
  total: number;
}

const norm = (s: string | null | undefined) => (s ?? '').trim().toLowerCase();

/**
 * Remplissage automatique du profil à partir d'un CV.
 * - Ne remplace jamais une information déjà saisie (seuls les champs vides sont complétés).
 * - N'ajoute pas de doublons.
 * - Tout élément importé est marqué « À vérifier » : il ne sert dans une candidature qu'après confirmation.
 * Le profil est modifié en place ; rien n'est enregistré tant que la personne ne clique pas sur « Enregistrer ».
 */
export function autofillProfile(profile: Profile, ex: CvExtraction, languageName: (code: string) => string): AutofillResult {
  const r: AutofillResult = { identity: 0, skills: 0, languages: 0, education: 0, experiences: 0, total: 0 };

  if (!profile.fullName?.trim() && ex.fullName) {
    profile.fullName = ex.fullName;
    r.identity++;
  }
  if (!profile.headline?.trim() && ex.headline) {
    profile.headline = ex.headline;
    r.identity++;
  }
  if (!profile.email?.trim() && ex.emails.length) {
    profile.email = ex.emails[0];
    r.identity++;
  }
  if (!profile.phone?.trim() && ex.phones.length) {
    profile.phone = ex.phones[0];
    r.identity++;
  }

  const skills = new Set(profile.skills.map((s) => norm(s.name)));
  for (const name of ex.skills) {
    if (!name.trim() || skills.has(norm(name))) continue;
    profile.skills.push({ name: name.trim(), level: null, status: 'UNKNOWN' });
    skills.add(norm(name));
    r.skills++;
  }

  const langs = new Set(profile.languages.map((l) => norm(l.code)));
  for (const l of ex.languages) {
    if (!l.code || langs.has(norm(l.code))) continue;
    profile.languages.push({ code: l.code, name: languageName(l.code), level: l.level, certified: false, status: 'UNKNOWN' });
    langs.add(norm(l.code));
    r.languages++;
  }

  const edu = new Set(profile.education.map((e) => norm(e.degree) + '|' + (e.year ?? '')));
  for (const e of ex.education) {
    const key = norm(e.degree) + '|' + (e.year ?? '');
    if (!e.degree || edu.has(key)) continue;
    profile.education.push({ degree: e.degree, school: e.school, field: e.field, year: e.year, status: 'UNKNOWN' });
    edu.add(key);
    r.education++;
  }

  const exps = new Set(profile.experiences.map((e) => norm(e.title) + '|' + (e.startDate ?? '')));
  for (const e of ex.experiences) {
    const key = norm(e.title) + '|' + (e.startDate ?? '');
    if (!e.title || exps.has(key)) continue;
    profile.experiences.push({
      title: e.title,
      company: e.company,
      location: e.location,
      startDate: e.startDate,
      endDate: e.endDate,
      description: e.description,
      status: 'UNKNOWN',
    });
    exps.add(key);
    r.experiences++;
  }

  r.total = r.identity + r.skills + r.languages + r.education + r.experiences;
  return r;
}
