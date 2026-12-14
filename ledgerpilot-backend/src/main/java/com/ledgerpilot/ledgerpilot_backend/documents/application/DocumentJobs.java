package com.ledgerpilot.ledgerpilot_backend.documents.application;

import com.ledgerpilot.ledgerpilot_backend.audit.application.AuditService;
import com.ledgerpilot.ledgerpilot_backend.authorization.*;
import com.ledgerpilot.ledgerpilot_backend.documents.domain.*;
import com.ledgerpilot.ledgerpilot_backend.documents.persistence.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import tools.jackson.databind.ObjectMapper;
import java.time.*;
import java.util.*;

@Service
public class DocumentJobs {
    private final JobRepository jobs; private final DocumentRepository documents; private final ResultRepository results;
    private final TenantAccessService access; private final DocumentStorage storage; private final AuditService audit; private final ObjectMapper json;
    public DocumentJobs(JobRepository j,DocumentRepository d,ResultRepository r,TenantAccessService a,DocumentStorage s,AuditService au,ObjectMapper mapper) {
        jobs=j;documents=d;results=r;access=a;storage=s;audit=au;json=mapper;
    }
    public record Claim(String jobId,String leaseToken,DocumentProcessor.Input input) {}

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Optional<Claim> claim() {
        Instant now=Instant.now();
        for(String id:jobs.due(now,PageRequest.of(0,10))) {
            var j=jobs.lock(id).orElseThrow();
            boolean due=Set.of("QUEUED","FAILED_RETRYABLE").contains(j.getStatus())&&!j.getAvailableAt().isAfter(now)
                    ||"RUNNING".equals(j.getStatus())&&j.getLeaseUntil()!=null&&!j.getLeaseUntil().isAfter(now);
            if(!due)continue;
            var d=documents.lock(j.getTenantId(),j.getDocumentId()).orElseThrow();
            if("REVIEWED".equals(d.getStatus())) { j.setStatus("COMPLETED");j.setLeaseToken(null);j.setLeaseUntil(null);continue; }
            if(j.getAttempts()>=6 || !access.backgroundAllowed(j.getTenantId(),j.getRequestedBy(),Permission.DOCUMENT_UPLOAD)) {
                j.setStatus("FAILED_TERMINAL");j.setErrorCode(j.getAttempts()>=6?"RETRY_LIMIT":"UPLOADER_ACCESS_REVOKED");d.setStatus("FAILED_TERMINAL");
                audit.record(d.getTenantId(),j.getRequestedBy(),"DOCUMENT_PROCESSING_BLOCKED","DOCUMENT",d.getId(),j.getErrorCode());continue;
            }
            j.setAttempts(j.getAttempts()+1);j.setStatus("RUNNING");j.setLeaseToken(UUID.randomUUID().toString());
            j.setLeaseUntil(now.plusSeconds(240));j.setErrorCode(null);d.setStatus("PROCESSING");
            audit.record(d.getTenantId(),j.getRequestedBy(),"DOCUMENT_PROCESSING_STARTED","DOCUMENT",d.getId(),"attempt="+j.getAttempts());
            byte[] bytes;
            try { bytes=storage.read(d.getStorageKey()); }
            catch(RuntimeException ex) { fail(j,d,"STORAGE_UNAVAILABLE",true,false);continue; }
            if(!DocumentService.hash(bytes).equals(d.getSha256())) { fail(j,d,"DOCUMENT_INTEGRITY_FAILED",false,false);continue; }
            return Optional.of(new Claim(j.getId(),j.getLeaseToken(),new DocumentProcessor.Input(d.getTenantId(),d.getId(),j.getId(),d.getMediaType(),d.getSha256(),bytes)));
        }
        return Optional.empty();
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void finish(Claim claim,DocumentProcessor.Outcome outcome) {
        var j=jobs.lock(claim.jobId()).orElseThrow();
        if(!"RUNNING".equals(j.getStatus()) || !Objects.equals(claim.leaseToken(),j.getLeaseToken()) || j.getLeaseUntil()==null || j.getLeaseUntil().isBefore(Instant.now()))return;
        var d=documents.lock(j.getTenantId(),j.getDocumentId()).orElseThrow();
        if("REVIEWED".equals(d.getStatus()))return;
        if(!access.backgroundAllowed(j.getTenantId(),j.getRequestedBy(),Permission.DOCUMENT_UPLOAD)) {
            fail(j,d,"UPLOADER_ACCESS_REVOKED",false,false);return;
        }
        if(outcome.ok()&&outcome.safe()&&outcome.result()!=null) {
            results.save(new ExtractionResult(j.getTenantId(),j.getDocumentId(),j.getId(),j.getAttempts(),json.writeValueAsString(outcome.result())));
            d.setScanStatus("CLEAN");d.setStatus("REVIEW_REQUIRED");j.setStatus("REVIEW_REQUIRED");j.setLeaseToken(null);j.setLeaseUntil(null);j.setErrorCode(null);
            audit.record(d.getTenantId(),j.getRequestedBy(),"DOCUMENT_EXTRACTION_READY","DOCUMENT",d.getId(),"attempt="+j.getAttempts());
        } else fail(j,d,outcome.code(),outcome.retryable(),outcome.safe());
    }

    private void fail(ExtractionJob j,DocumentRecord d,String code,boolean retryable,boolean safe) {
        boolean retry=retryable&&j.getAttempts()%3!=0&&j.getAttempts()<6;
        j.setErrorCode(code);j.setStatus(retry?"FAILED_RETRYABLE":"FAILED_TERMINAL");j.setLeaseToken(null);j.setLeaseUntil(null);
        j.setAvailableAt(Instant.now().plusSeconds(Math.min(120,10L*(1L<<Math.min(j.getAttempts(),3)))));
        d.setStatus(j.getStatus());
        if(safe)d.setScanStatus("CLEAN");else if(Set.of("SCAN_REJECTED","UNSAFE_OR_INVALID_DOCUMENT","DOCUMENT_INTEGRITY_FAILED","PDF_ACTIVE_CONTENT","PDF_ENCRYPTED","PDF_PAGE_LIMIT").contains(code))d.setScanStatus("REJECTED");
        audit.record(d.getTenantId(),j.getRequestedBy(),"DOCUMENT_PROCESSING_FAILED","DOCUMENT",d.getId(),"code="+code+";retry="+retry);
    }
}
