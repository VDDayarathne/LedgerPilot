package com.ledgerpilot.ledgerpilot_backend.documents.application;

import com.ledgerpilot.ledgerpilot_backend.documents.config.DocumentProperties;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class DocumentWorker {
    private final DocumentJobs jobs;private final DocumentProcessor processor;private final DocumentProperties properties;
    private static final org.slf4j.Logger log=org.slf4j.LoggerFactory.getLogger(DocumentWorker.class);
    public DocumentWorker(DocumentJobs j,DocumentProcessor p,DocumentProperties config){jobs=j;processor=p;properties=config;}
    @Scheduled(fixedDelayString="${app.documents.poll-ms:2000}")
    public void runOnce() {
        if(!properties.workerEnabled())return;
        try {
            jobs.claim().ifPresent(claim->{
                DocumentProcessor.Outcome outcome;
                try {outcome=processor.extract(claim.input());}
                catch(RuntimeException ex){outcome=new DocumentProcessor.Outcome(false,false,true,"PROCESSOR_UNAVAILABLE",null);}
                jobs.finish(claim,outcome);
            });
        } catch(Exception ex) { log.warn("Document worker cycle failed; leased jobs will recover. Error type: {}",ex.getClass().getSimpleName()); }
    }
}
