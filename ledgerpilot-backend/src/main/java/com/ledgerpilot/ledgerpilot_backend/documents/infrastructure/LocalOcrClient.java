package com.ledgerpilot.ledgerpilot_backend.documents.infrastructure;

import com.ledgerpilot.ledgerpilot_backend.documents.application.DocumentProcessor;
import com.ledgerpilot.ledgerpilot_backend.documents.application.ExtractionContract;
import com.ledgerpilot.ledgerpilot_backend.documents.config.DocumentProperties;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;

@Component
public class LocalOcrClient implements DocumentProcessor {
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).followRedirects(HttpClient.Redirect.NEVER).build();
    private final DocumentProperties properties;
    private final ObjectMapper json;
    public LocalOcrClient(DocumentProperties p, ObjectMapper json) { properties=p; this.json=json; }

    public Outcome extract(Input input) {
        try {
            String timestamp=Long.toString(Instant.now().getEpochSecond()), nonce=UUID.randomUUID().toString();
            String canonical=String.join("\n", timestamp, nonce, input.tenantId(), input.documentId(), input.jobId(), input.mediaType(), input.sha256());
            Mac mac=Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(properties.sharedSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String signature=HexFormat.of().formatHex(mac.doFinal(canonical.getBytes(StandardCharsets.UTF_8)));
            HttpRequest request=HttpRequest.newBuilder(URI.create(properties.processorUrl()+"/internal/v1/extract"))
                    .timeout(Duration.ofSeconds(180)).header("Content-Type", input.mediaType())
                    .header("X-OCR-Timestamp", timestamp).header("X-OCR-Nonce",nonce).header("X-Tenant-ID",input.tenantId())
                    .header("X-Document-ID",input.documentId()).header("X-Job-ID",input.jobId())
                    .header("X-Content-SHA256",input.sha256()).header("X-OCR-Signature",signature)
                    .POST(HttpRequest.BodyPublishers.ofByteArray(input.bytes())).build();
            var response=http.send(request,HttpResponse.BodyHandlers.ofInputStream());
            try (var body=response.body()) {
                if (response.statusCode()!=200) return new Outcome(false,false,true,"PROCESSOR_UNAVAILABLE",null);
                byte[] bytes=body.readNBytes(2*1024*1024+1);
                if (bytes.length>2*1024*1024) return invalid();
                var result=json.readTree(bytes);
                if (!input.tenantId().equals(result.path("tenantId").asText()) || !input.documentId().equals(result.path("documentId").asText())
                        || !input.jobId().equals(result.path("jobId").asText()) || !input.sha256().equals(result.path("sha256").asText())) return invalid();
                if (result.path("ok").asBoolean() && (!result.path("safe").asBoolean() || !ExtractionContract.valid(result.get("result")))) return invalid();
                String code=result.path("code").asText("PROCESSOR_FAILURE");
                if (!code.matches("[A-Z_]{1,80}")) code="PROCESSOR_FAILURE";
                return new Outcome(result.path("ok").asBoolean(),result.path("safe").asBoolean(),result.path("retryable").asBoolean(),code,result.get("result"));
            }
        } catch (InterruptedException ex) { Thread.currentThread().interrupt(); return new Outcome(false,false,true,"PROCESSOR_INTERRUPTED",null); }
        catch (Exception ex) { return new Outcome(false,false,true,"PROCESSOR_UNAVAILABLE",null); }
    }
    private Outcome invalid() { return new Outcome(false,false,true,"PROCESSOR_INVALID_RESPONSE",null); }
}
