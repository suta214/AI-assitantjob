package com.jobagent.job.connector;

import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/** Client HTTP des connecteurs : delais bornes, User-Agent generique, taille de reponse limitee. */
@Component
public class HttpFetcher {
    private static final int MAX_BYTES = 8 * 1024 * 1024;
    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    public String get(String url, String accept) throws IOException, InterruptedException {
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(30))
                .header("Accept", accept)
                .header("User-Agent", "JobAgentAI/1.0 (job search assistant)")
                .GET().build();
        HttpResponse<byte[]> res = client.send(req, HttpResponse.BodyHandlers.ofByteArray());
        if (res.statusCode() == 429) throw new IOException("Limite de debit atteinte (429)");
        if (res.statusCode() >= 400) throw new IOException("HTTP " + res.statusCode());
        byte[] body = res.body();
        if (body.length > MAX_BYTES) throw new IOException("Reponse trop volumineuse");
        return new String(body, java.nio.charset.StandardCharsets.UTF_8);
    }
}
