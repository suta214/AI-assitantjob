package com.jobagent.geo;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.List;

/** Pays et villes (donnees GeoNames, CC BY 4.0). */
@RestController
@RequestMapping("/api/geo")
public class GeoController {
    private final GeoData geo;

    public GeoController(GeoData geo) { this.geo = geo; }

    @GetMapping("/countries")
    public ResponseEntity<List<GeoData.Country>> countries() {
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(Duration.ofDays(1)).cachePrivate()).body(geo.countries());
    }

    @GetMapping("/cities")
    public List<GeoData.City> cities(@RequestParam String country,
                                     @RequestParam(required = false, defaultValue = "") String q,
                                     @RequestParam(required = false, defaultValue = "15") int limit) {
        if (q.length() > 80) q = q.substring(0, 80);
        return geo.cities(country, q, Math.max(1, Math.min(limit, 50)));
    }
}
