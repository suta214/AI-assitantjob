import { CvExtraction, Profile } from '../../core/models';
import { normalizeProfile } from '../../core/api/profile.service';
import { autofillProfile } from './extraction';

const ex: CvExtraction = {
  fullName: 'Sara Exemple',
  headline: 'Développeuse Java',
  linkedin: null,
  skills: ['Java', 'Angular'],
  languages: [{ code: 'fr', name: 'Francais', level: 'C1' }],
  emails: ['sara@example.com'],
  phones: ['+212600000000'],
  education: [{ degree: 'Master', school: 'Université Fictive', field: 'Génie logiciel', year: 2021 }],
  experiences: [
    { title: 'Développeuse', company: 'Fictive SA', location: '', startDate: '2022-03', endDate: null, description: '' },
  ],
  textPreview: '',
};

describe('autofillProfile', () => {
  it('remplit un profil vide et marque tout « à vérifier »', () => {
    const p: Profile = normalizeProfile(null, '');
    const r = autofillProfile(p, ex, (c) => (c === 'fr' ? 'Français' : c));
    expect(r.total).toBe(9);
    expect(p.fullName).toBe('Sara Exemple');
    expect(p.languages[0].name).toBe('Français');
    expect(p.experiences[0].status).toBe('UNKNOWN');
    expect(p.education[0].year).toBe(2021);
  });

  it("n'écrase pas les champs déjà saisis et ignore les doublons", () => {
    const p: Profile = normalizeProfile(null, 'Nom Saisi');
    p.email = 'perso@example.com';
    p.skills.push({ name: 'java', level: null, status: 'CONFIRMED' });
    autofillProfile(p, ex, (c) => c);
    expect(p.fullName).toBe('Nom Saisi');
    expect(p.email).toBe('perso@example.com');
    expect(p.skills.map((s) => s.name)).toEqual(['java', 'Angular']);
    expect(autofillProfile(p, ex, (c) => c).total).toBe(0);
  });
});
