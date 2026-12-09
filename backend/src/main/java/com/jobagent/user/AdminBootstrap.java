package com.jobagent.user;

import com.jobagent.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Promeut en administrateur le compte dont l'adresse est JOBAGENT_ADMIN_EMAIL. */
@Component
public class AdminBootstrap {
    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);
    private final UserRepository users;
    private final AppProperties props;

    public AdminBootstrap(UserRepository users, AppProperties props) {
        this.users = users;
        this.props = props;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void promote() {
        String email = props.security().adminEmail();
        if (email == null || email.isBlank()) return;
        users.findByEmailIgnoreCase(email.trim()).ifPresent(u -> {
            if (u.getRole() != Role.ADMIN) {
                u.setRole(Role.ADMIN);
                users.save(u);
                log.info("Compte administrateur active.");
            }
        });
    }
}
