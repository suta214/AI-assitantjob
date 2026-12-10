import { fieldLabel } from '../http/error.interceptor';
import { cleanProfile, normalizeProfile } from './profile.service';

describe('cleanProfile', () => {
  it('retire les lignes vides et transforme les champs vidés en null', () => {
    const p = normalizeProfile(null, 'Test');
    p.country = '';
    p.email = '  ';
    p.languages.push({ code: '', name: '', level: null, certified: false, status: 'CONFIRMED' });
    p.languages.push({ code: 'fr', name: 'Français', level: 'C1', certified: false, status: 'CONFIRMED' });
    p.experiences.push({ title: '', company: '', location: '', startDate: '', endDate: '', description: '', status: 'UNKNOWN' });
    p.experiences.push({ title: 'Dev', company: 'X', location: '', startDate: '2022-03', endDate: '', description: '', status: 'UNKNOWN' });
    p.skills.push({ name: ' ', level: null, status: 'CONFIRMED' });
    p.education.push({ degree: 'Master', school: '', field: '', year: 1800, status: 'UNKNOWN' });

    const c = cleanProfile(p);
    expect(c.country).toBeNull();
    expect(c.email).toBeNull();
    expect(c.languages.map((l) => l.code)).toEqual(['fr']);
    expect(c.experiences).toHaveLength(1);
    expect(c.experiences[0].endDate).toBeNull();
    expect(c.skills).toHaveLength(0);
    expect(c.education[0].year).toBeNull();
  });
});

describe('fieldLabel', () => {
  it('traduit le chemin du champ', () => {
    expect(fieldLabel('experiences[1].title')).toBe('Expérience n°2 — intitulé');
    expect(fieldLabel('country')).toBe('Pays');
  });
});
