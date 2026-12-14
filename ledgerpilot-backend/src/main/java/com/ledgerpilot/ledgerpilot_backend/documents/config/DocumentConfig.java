package com.ledgerpilot.ledgerpilot_backend.documents.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration @EnableScheduling @EnableConfigurationProperties(DocumentProperties.class)
public class DocumentConfig {}
