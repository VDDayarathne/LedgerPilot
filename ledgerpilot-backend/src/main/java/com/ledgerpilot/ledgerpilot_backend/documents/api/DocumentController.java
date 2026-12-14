package com.ledgerpilot.ledgerpilot_backend.documents.api;

import com.ledgerpilot.ledgerpilot_backend.documents.application.DocumentService;
import com.ledgerpilot.ledgerpilot_backend.documents.application.DocumentService.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.data.domain.Page;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.net.URI;
import java.nio.charset.StandardCharsets;

@RestController @RequestMapping("/api/v1/documents")
public class DocumentController {
    private final DocumentService service;
    public DocumentController(DocumentService s){service=s;}
    public record RetryCommand(@NotNull @PositiveOrZero Long version){}
    @PostMapping(consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<View> upload(@RequestPart("file") MultipartFile file,@RequestHeader(value="Idempotency-Key",required=false)String key) {
        var d=service.upload(file,key);
        return ResponseEntity.accepted().location(URI.create("/api/v1/documents/"+d.id())).body(d);
    }
    @GetMapping public Page<View> list(@RequestParam(defaultValue="")String status,@RequestParam(defaultValue="")String q,@RequestParam(defaultValue="0")int page,@RequestParam(defaultValue="20")int size,@RequestParam(defaultValue="")String sort){return service.list(status,q,sort,page,size);}
    @GetMapping("/{id}")public Detail detail(@PathVariable String id){return service.detail(id);}
    @GetMapping("/{id}/content")public ResponseEntity<byte[]> content(@PathVariable String id){
        var file=service.content(id);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(file.mediaType()))
                .header(HttpHeaders.CONTENT_DISPOSITION,ContentDisposition.attachment().filename(file.filename(),StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options","nosniff").header(HttpHeaders.CACHE_CONTROL,"no-store")
                .body(file.bytes());
    }
    @PostMapping("/{id}/retry")public View retry(@PathVariable String id,@Valid @RequestBody RetryCommand r){return service.retry(id,r.version());}
    @PostMapping("/{id}/reextract")public View reextract(@PathVariable String id,@Valid @RequestBody RetryCommand r){return service.reextract(id,r.version());}
    @PostMapping("/{id}/reviews")public View review(@PathVariable String id,@Valid @RequestBody ReviewCommand r){return service.review(id,r);}
}
