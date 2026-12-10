import { formatInZone } from './zoned-date.pipe';

describe('formatInZone', () => {
  it('affiche l’heure dans le fuseau de la campagne, avec la ville', () => {
    // 09:00 UTC = 09:00 à Casablanca (UTC+0 depuis le 20/09/2026), 10:00 à Paris en hiver
    expect(formatInZone('2026-12-11T09:00:00Z', 'Europe/Paris')).toContain('10:00 (Paris)');
    expect(formatInZone('2026-12-11T09:00:00Z', 'Asia/Tokyo')).toContain('18:00 (Tokyo)');
  });

  it('gère les valeurs absentes ou invalides', () => {
    expect(formatInZone(null, 'Europe/Paris')).toBe('—');
    expect(formatInZone('pas une date', 'Europe/Paris')).toBe('—');
    expect(formatInZone('2026-12-11T09:00:00Z', 'Zone/Inexistante')).not.toBe('—');
  });
});
