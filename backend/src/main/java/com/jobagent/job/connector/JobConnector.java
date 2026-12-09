package com.jobagent.job.connector;

import com.jobagent.job.Source;

import java.util.List;

public interface JobConnector {
    /** Vrai si ce connecteur gere cette source. */
    boolean supports(Source source);

    List<RawJob> fetch(Source source, SearchQuery query) throws Exception;
}
