package com.jobagent.mail;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface GmailConnectionRepository extends JpaRepository<GmailConnection, UUID> {}
