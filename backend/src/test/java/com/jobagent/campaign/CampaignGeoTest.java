package com.jobagent.campaign;

import com.jobagent.campaign.CampaignCriteria.Geo;
import com.jobagent.campaign.CampaignCriteria.RemoteScope;
import com.jobagent.campaign.CampaignCriteria.WorkMode;
import com.jobagent.job.RemoteType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;

class CampaignGeoTest {
    private static final Function<String, String> CONT = Map.of("MA", "AF", "DE", "EU", "IT", "EU", "AU", "OC", "FR", "EU")::get;

    private static Geo geo(List<String> continents, List<String> countries, List<String> cities,
                           List<String> excludedCountries, List<String> excludedCities) {
        return new Geo(false, continents, countries, List.of(), cities, excludedCountries, excludedCities, List.of(), RemoteScope.ANYWHERE);
    }

    @Test
    void pays_choisis_le_maroc_comme_les_autres() {
        Geo g = geo(List.of(), List.of("MA", "DE"), List.of(), List.of(), List.of());
        assertThat(g.accepts("MA", "Casablanca", RemoteType.ONSITE, "MA", CONT)).isTrue();
        assertThat(g.accepts("DE", "Berlin", RemoteType.ONSITE, "MA", CONT)).isTrue();
        assertThat(g.accepts("FR", "Paris", RemoteType.ONSITE, "MA", CONT)).isFalse();
    }

    @Test
    void exclusion_prioritaire_T18() {
        Geo g = geo(List.of("EU"), List.of("IT"), List.of(), List.of("IT"), List.of("Berlin"));
        assertThat(g.accepts("IT", "Milano", RemoteType.ONSITE, "MA", CONT)).isFalse();
        assertThat(g.accepts("DE", "Berlin, Allemagne", RemoteType.ONSITE, "MA", CONT)).isFalse();
        assertThat(g.accepts("DE", "München", RemoteType.ONSITE, "MA", CONT)).isTrue();
        Geo monde = new Geo(true, null, null, null, null, List.of("AU"), null, null, null);
        assertThat(monde.accepts("AU", "Sydney", RemoteType.ONSITE, "MA", CONT)).isFalse();
        assertThat(monde.accepts("FR", "Lyon", RemoteType.ONSITE, "MA", CONT)).isTrue();
    }

    @Test
    void villes_et_continents() {
        Geo g = geo(List.of("OC"), List.of(), List.of("Fès"), List.of(), List.of());
        assertThat(g.accepts("MA", "Fes, Maroc", RemoteType.ONSITE, "MA", CONT)).isTrue();
        assertThat(g.accepts("MA", "Rabat", RemoteType.ONSITE, "MA", CONT)).isFalse();
        assertThat(g.accepts("AU", "Perth", RemoteType.ONSITE, "MA", CONT)).isTrue();
    }

    @Test
    void teletravail_depuis_le_pays_de_residence() {
        Geo g = new Geo(false, null, List.of("MA"), null, null, null, null, List.of(WorkMode.REMOTE), RemoteScope.FROM_RESIDENCE);
        assertThat(g.accepts("MA", null, RemoteType.REMOTE, "MA", CONT)).isTrue();
        assertThat(g.accepts(null, null, RemoteType.REMOTE, "MA", CONT)).isTrue();
        assertThat(g.accepts("FR", "Paris", RemoteType.REMOTE, "MA", CONT)).isFalse();
        assertThat(g.accepts("MA", "Rabat", RemoteType.ONSITE, "MA", CONT)).isFalse();
        Geo partout = new Geo(false, null, List.of("MA"), null, null, null, null, List.of(WorkMode.REMOTE), RemoteScope.ANYWHERE);
        assertThat(partout.accepts("US", "New York", RemoteType.REMOTE, "MA", CONT)).isTrue();
    }
}
