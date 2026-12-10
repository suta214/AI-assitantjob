package com.jobagent.assistant;

import com.jobagent.job.OpportunityFamily;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public final class AssistantDtos {
    private AssistantDtos() {}

    public record Turn(@Pattern(regexp = "user|assistant") String role, @NotBlank @Size(max = 2000) String content) {}

    public record ChatRequest(@NotEmpty @Size(max = 20) List<@Valid Turn> messages) {}

    public record Link(String label, String path) {}

    /** Brouillon de campagne propose : jamais cree sans le clic de l'utilisatrice. */
    public record CampaignDraft(String name, OpportunityFamily family, List<String> countries, List<String> titles,
                                List<String> keywords) {}

    /** mode AI : reponse redigee par l'IA ; GUIDED : reponse construite par regles (sans IA). */
    public record ChatResponse(String reply, List<Link> links, CampaignDraft campaignDraft, String mode, String notice) {}
}
