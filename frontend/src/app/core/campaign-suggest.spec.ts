import { newCampaign } from './api/campaigns.service';
import { prefillCampaign, suggestedCategories } from './campaign-suggest';
import { DocumentFile, Preferences, Profile } from './models';

const profile = {
  fullName: 'Sara Exemple',
  headline: 'Développeuse Java',
  country: 'MA',
  skills: [
    { name: 'Java', level: null, status: 'CONFIRMED' },
    { name: 'Angular', level: null, status: 'UNKNOWN' },
  ],
  languages: [
    { code: 'fr', name: 'Français', level: 'C1', certified: false, status: 'UNKNOWN' },
    { code: 'en', name: 'Anglais', level: 'B2', certified: false, status: 'UNKNOWN' },
    { code: 'de', name: 'Allemand', level: 'A2', certified: false, status: 'UNKNOWN' },
  ],
  experiences: [{ title: 'Stagiaire développement', company: 'X', location: '', startDate: '2021-02', endDate: '2021-08', description: '', status: 'UNKNOWN' }],
  education: [
    { degree: 'Licence Informatique', school: 'U', field: 'Informatique', year: 2019, status: 'UNKNOWN' },
    { degree: 'Master Génie Logiciel', school: 'U', field: 'Génie logiciel', year: 2021, status: 'UNKNOWN' },
  ],
  availability: { date: null, noticeWeeks: null, status: 'UNKNOWN' },
  mobility: { countries: ['DE'], willingToRelocate: true, status: 'UNKNOWN' },
} as unknown as Profile;

const prefs = {
  roles: ['Développeuse Full Stack'],
  keywords: ['spring'],
  countries: [],
  cities: ['Casablanca'],
  remotePolicy: 'HYBRID_OK',
  contractTypes: ['CDI', 'INTERNSHIP'],
  minSalary: 120000,
  salaryCurrency: 'MAD',
  languages: [],
  maxExperienceYears: 3,
  needsVisaSponsorship: false,
  excludedCompanies: ['Société Exclue'],
  excludedKeywords: ['senior'],
  searchFrequency: 'DAILY',
  prepareThreshold: 75,
  reviewThreshold: 60,
} as unknown as Preferences;

const docs = [
  { id: 'cv1', type: 'CV', version: 1 },
  { id: 'cv2', type: 'CV', version: 2 },
  { id: 'dip', type: 'DIPLOMA', version: 1 },
  { id: 'acad', type: 'CV_ACADEMIC', version: 1 },
] as DocumentFile[];

describe('Pré-remplissage des campagnes', () => {
  it("remplit une campagne d'emploi depuis le CV, le profil et les préférences", () => {
    const r = newCampaign('JOB');
    const filled = prefillCampaign(r, profile, prefs, docs);
    expect(r.criteria.geo.countries).toEqual(['DE']);
    expect(r.criteria.geo.cities).toEqual(['Casablanca']);
    expect(r.criteria.geo.workModes).toEqual(['HYBRID', 'REMOTE']);
    expect(r.criteria.categories).toEqual(['CDI', 'INTERNSHIP']);
    expect(r.criteria.titles).toEqual(['Développeuse Full Stack', 'Développeuse Java', 'Stagiaire développement']);
    expect(r.criteria.skills).toEqual(['Java', 'Angular', 'spring']);
    expect(r.criteria.languages.map((l) => l.code)).toEqual(['fr', 'en', 'de']);
    expect(r.criteria.job?.salaryMin).toBe(120000);
    expect(r.criteria.job?.educationLevel).toBe('Master Génie Logiciel');
    expect(r.criteria.excludedOrganizations).toEqual(['Société Exclue']);
    expect(r.documentIds).toEqual(['cv2', 'dip']);
    expect(r.name).toBe('Développeuse Full Stack — Allemagne');
    expect(filled).toContain('compétences');
  });

  it('propose le niveau suivant pour les études et le CV académique', () => {
    const r = newCampaign('ACADEMIC');
    prefillCampaign(r, profile, prefs, docs);
    expect(r.criteria.categories).toEqual(['PHD', 'FUNDED_PHD']);
    expect(r.criteria.academic?.speciality).toBe('Génie logiciel');
    expect(r.criteria.academic?.teachingLanguages).toEqual(['fr', 'en']);
    expect(r.documentIds).toEqual(['acad', 'dip']);
    expect(r.name).toBe('Doctorats — Allemagne');
    expect(suggestedCategories('ACADEMIC', { education: [{ degree: 'Licence Économie' }] } as unknown as Profile, [])).toEqual(['MASTER']);
  });

  it("n'écrase jamais ce que l'utilisateur a saisi et se replie sur le pays de résidence", () => {
    const r = newCampaign('JOB');
    r.name = 'Ma campagne';
    r.criteria.skills = ['Python'];
    prefillCampaign(r, { ...profile, mobility: { countries: [], willingToRelocate: false, status: 'UNKNOWN' } } as Profile, null, []);
    expect(r.name).toBe('Ma campagne');
    expect(r.criteria.skills).toEqual(['Python']);
    expect(r.criteria.geo.countries).toEqual(['MA']);
  });
});
