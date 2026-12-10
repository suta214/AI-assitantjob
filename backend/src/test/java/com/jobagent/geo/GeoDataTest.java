package com.jobagent.geo;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class GeoDataTest {
    private final GeoData geo = new GeoData();

    @Test
    void tousLesPaysAvecIndicatif() {
        assertThat(geo.countries()).hasSizeGreaterThan(240);
        assertThat(geo.country("ma")).get().extracting(GeoData.Country::phone).isEqualTo("212");
        assertThat(geo.country("DE")).get().extracting(GeoData.Country::phone).isEqualTo("49");
    }

    @Test
    void rechercheDeVilleParDebutDeNomEtOrthographeAlternative() {
        assertThat(geo.cities("MA", "casa", 5)).first().extracting(GeoData.City::name).isEqualTo("Casablanca");
        assertThat(geo.cities("MA", "marrakech", 5)).extracting(GeoData.City::name).contains("Marrakesh");
        assertThat(geo.cities("MA", "fès", 5)).extracting(GeoData.City::name).contains("Fes");
        assertThat(geo.cities("DE", "munch", 5)).extracting(GeoData.City::name).contains("Munich");
    }

    @Test
    void sansTexteLesPlusGrandesVilles() {
        var top = geo.cities("MA", "", 3);
        assertThat(top).hasSize(3);
        assertThat(top.get(0).population()).isGreaterThanOrEqualTo(top.get(1).population());
    }

    @Test
    void paysInconnu() {
        assertThat(geo.cities("ZZ", "a", 5)).isEmpty();
    }
}
