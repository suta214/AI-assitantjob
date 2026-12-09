package com.jobagent.job;

import com.jobagent.common.Text;
import com.jobagent.job.connector.RawJob;
import com.jobagent.matching.Languages;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.safety.Safelist;

import java.time.Instant;

/** Uniformisation des champs d'une offre (texte brut, champs derives, controle des dates). */
public final class OfferNormalizer {
    private static final int MAX_DESCRIPTION = 60_000;

    private OfferNormalizer() {}

    /** Convertit un HTML d'offre en texte brut lisible (aucun balisage conserve). */
    public static String plainText(String html) {
        if (html == null) return "";
        if (!html.contains("<")) return Text.clean(html);
        Document.OutputSettings settings = new Document.OutputSettings().prettyPrint(false);
        String withBreaks = html.replaceAll("(?i)<br\\s*/?>", "\n").replaceAll("(?i)</(p|li|h[1-6]|div)>", "\n")
                .replaceAll("(?i)<li[^>]*>", "- ");
        String text = Jsoup.clean(withBreaks, "", Safelist.none(), settings);
        text = org.jsoup.parser.Parser.unescapeEntities(text, false);
        return Text.clean(text.replaceAll("[ \\t]+", " ").replaceAll("\\n\\s*\\n+", "\n\n"));
    }

    public static void fill(JobOffer job, RawJob raw) {
        String description = Text.truncate(plainText(raw.descriptionHtml()), MAX_DESCRIPTION);
        fill(job, Text.truncate(Text.clean(raw.title()), 300), Text.truncate(Text.clean(raw.company()), 300),
                Text.truncate(Text.clean(raw.location()), 300), null, description, null, null, null, raw.remote(),
                raw.contractHint(), raw.publishedAt(), raw.expiresAt());
    }

    public static void fill(JobOffer job, String title, String company, String location, String country,
                            String description, String recipientEmail, ContractType contract, RemoteType remote,
                            Boolean remoteFlag, String contractHint, Instant publishedAt, Instant expiresAt) {
        job.setTitle(title == null || title.isBlank() ? "Offre sans titre" : title);
        job.setCompany(company);
        job.setLocation(location);
        job.setDescription(description == null ? "" : description);
        job.setCountry(country != null ? country : OfferAnalyzer.country(location, description));
        job.setRemoteType(remote != null ? remote : OfferAnalyzer.remoteType(job.getTitle(), location, description, remoteFlag));
        job.setContractType(contract != null ? contract : OfferAnalyzer.contractType(job.getTitle(), description, contractHint));
        job.setVisaStatus(OfferAnalyzer.visaStatus(job.getTitle() + "\n" + description));
        job.setLanguageRequirements(Languages.requirements(job.getTitle(), description));
        job.setRecipientEmail(recipientEmail != null ? recipientEmail : OfferAnalyzer.recipientEmail(description));
        Instant now = Instant.now();
        // Une date de publication dans le futur est incoherente : on la ramene a la date de collecte.
        job.setPublishedAt(publishedAt != null && publishedAt.isAfter(now) ? now : publishedAt);
        job.setExpiresAt(expiresAt);
        job.setExpired(expiresAt != null && expiresAt.isBefore(now));
    }
}
