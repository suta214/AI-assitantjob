package com.jobagent.job;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UrlNormalizerTest {
    @Test
    void retireLeSuiviLeFragmentEtLeSlashFinal() {
        assertThat(UrlNormalizer.canonical("HTTP://WWW.Example.com/jobs/42/?utm_source=x&id=7&fbclid=abc#apply"))
                .isEqualTo("https://example.com/jobs/42?id=7");
    }

    @Test
    void deuxVariantesDeLaMemeOffreOntLaMemeUrlCanonique() {
        assertThat(UrlNormalizer.canonical("https://example.com/o?b=2&a=1&ref=feed"))
                .isEqualTo(UrlNormalizer.canonical("https://www.example.com/o/?a=1&b=2"));
    }

    @Test
    void refuseLesSchemasNonHttp() {
        assertThatThrownBy(() -> UrlNormalizer.canonical("javascript:alert(1)")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> UrlNormalizer.canonical("file:///etc/passwd")).isInstanceOf(IllegalArgumentException.class);
    }
}
