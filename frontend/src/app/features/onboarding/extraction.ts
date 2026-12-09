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
