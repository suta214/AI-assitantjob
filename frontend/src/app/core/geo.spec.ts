import { COUNTRIES, countryName, countryOfPhone, searchCountries } from './geo';

describe('référentiel des pays', () => {
  it('contient tous les pays du monde avec noms français', () => {
    expect(COUNTRIES.length).toBeGreaterThan(240);
    expect(countryName('MA')).toBe('Maroc');
    expect(countryName('DE')).toBe('Allemagne');
  });

  it('recherche sans accents, par nom français ou anglais', () => {
    expect(searchCountries('maro')[0].code).toBe('MA');
    expect(searchCountries('etats')[0].code).toBe('US');
    expect(searchCountries('germany')[0].code).toBe('DE');
  });

  it("retrouve le pays d'un numéro international", () => {
    expect(countryOfPhone('+212 600000000')?.code).toBe('MA');
    expect(countryOfPhone('+33 612345678')?.code).toBe('FR');
    expect(countryOfPhone('+1 4155550100', 'CA')?.code).toBe('CA');
    expect(countryOfPhone('0600000000')).toBeUndefined();
  });
});
