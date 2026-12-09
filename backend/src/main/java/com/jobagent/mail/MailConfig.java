package com.jobagent.mail;

import com.jobagent.config.AppProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class MailConfig {
    @Bean
    public MailGateway mailGateway(AppProperties props, GmailClient gmail, GmailConnectionRepository connections) {
        return props.mail().gmailMode() ? new GmailMailGateway(gmail, connections) : new DryRunMailGateway();
    }
}
