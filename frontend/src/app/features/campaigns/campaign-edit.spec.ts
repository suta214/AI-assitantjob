import { cleanRequest, newCampaign } from '../../core/api/campaigns.service';
import { campaignErrors } from './campaign-edit';
import { geoSummary, scheduleSummary } from './campaign-summary';

describe('Campagnes', () => {
  it('une nouvelle campagne est en mode assisté et demande seulement un nom', () => {
    const c = newCampaign();
    expect(c.mode).toBe('ASSISTED');
    expect(campaignErrors(c)).toEqual(['Donnez un nom à la campagne (étape 1).']);
    c.name = 'Informatique au Maroc';
    expect(campaignErrors(c)).toEqual([]);
  });

  it('contrôle la planification, les dates, les quotas et le mode automatique', () => {
    const c = newCampaign();
    c.name = 'Test';
    c.schedule = { frequency: 'WEEKLY', times: ['09:00', '09:30'], days: [], timezone: 'UTC' };
    c.startsOn = '2027-02-01';
    c.endsOn = '2027-01-01';
    c.dailyQuota = 10;
    c.weeklyQuota = 5;
    c.mode = 'AUTOMATIC';
    c.minScore = 20;
    const errs = campaignErrors(c).join(' ');
    expect(errs).toContain('jour');
    expect(errs).toContain('une heure');
    expect(errs).toContain('date de fin');
    expect(errs).toContain('quota');
    expect(errs).toContain('automatique');
  });

  it("n'envoie que les critères utiles à la famille", () => {
    const job = newCampaign('JOB');
    job.name = ' Emploi ';
    const sent = cleanRequest(job);
    expect(sent.name).toBe('Emploi');
    expect(sent.criteria.academic).toBeNull();
    expect(sent.criteria.job).not.toBeNull();
    const master = cleanRequest({ ...newCampaign('ACADEMIC'), name: 'Master' });
    expect(master.criteria.job).toBeNull();
    expect(master.criteria.academic).not.toBeNull();
  });

  it('résume la zone et les horaires en français', () => {
    const c = newCampaign();
    c.criteria.geo.countries = ['MA', 'DE'];
    c.criteria.geo.excludedCountries = ['IT'];
    c.schedule = { frequency: 'DAILY', times: ['09:00', '18:00'], days: [], timezone: 'UTC' };
    expect(geoSummary(c)).toBe('Maroc, Allemagne — sauf Italie');
    expect(scheduleSummary(c)).toBe('Chaque jour à 09 h 00, 18 h 00');
  });
});
