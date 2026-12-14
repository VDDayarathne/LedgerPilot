package com.ledgerpilot.ledgerpilot_backend;

import com.ledgerpilot.ledgerpilot_backend.documents.application.ExtractionContract;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;

class ExtractionContractTests {
    private final JsonMapper json=JsonMapper.builder().build();
    private final String valid="""
        {"schemaVersion":1,"provider":"local-test","rulesVersion":"rules-1","overallConfidence":0.8,
         "pages":[{"number":1,"width":100,"height":100,"lines":[{"text":"Total 118.00","confidence":0.9,"box":[[0,0],[1,0],[1,1],[0,1]]}]}],
         "fields":{"total":{"value":"118.00","confidence":0.8,"evidence":{"page":1,"line":0,"text":"Total 118.00","box":[[0,0],[1,0],[1,1],[0,1]]}}},
         "issues":["HUMAN_REVIEW_REQUIRED"]}
        """;
    @Test void validEvidenceIsAccepted(){assertTrue(ExtractionContract.valid(json.readTree(valid)));}
    @Test void processorCannotPrefillReviewAuthority(){assertFalse(ExtractionContract.valid(json.readTree(valid.replace("\"total\":{","\"duplicateAcknowledged\":{"))));}
    @Test void fabricatedEvidenceLocationIsRejected(){assertFalse(ExtractionContract.valid(json.readTree(valid.replace("\"page\":1","\"page\":2"))));}
    @Test void unboundedScoresAndNonStringAmountsAreRejected(){
        assertFalse(ExtractionContract.valid(json.readTree(valid.replace("\"overallConfidence\":0.8","\"overallConfidence\":2"))));
        assertFalse(ExtractionContract.valid(json.readTree(valid.replace("\"value\":\"118.00\"","\"value\":118.00"))));
    }
    @Test void optionalAlternativesAndSpatialLabelsMustPointToRealEvidence() {
        var root=json.readTree(valid);String candidate=json.writeValueAsString(root.path("fields").path("total"));
        String evidence=json.writeValueAsString(root.path("fields").path("total").path("evidence"));
        assertTrue(ExtractionContract.valid(json.readTree(valid.replace("\"value\":\"118.00\"","\"alternatives\":["+candidate+"],\"value\":\"118.00\""))));
        assertFalse(ExtractionContract.valid(json.readTree(valid.replace("\"value\":\"118.00\"","\"alternatives\":["+candidate.replace("\"page\":1","\"page\":2")+"],\"value\":\"118.00\""))));
        assertTrue(ExtractionContract.valid(json.readTree(valid.replace("\"evidence\":{","\"evidence\":{\"label\":"+evidence+","))));
        assertFalse(ExtractionContract.valid(json.readTree(valid.replace("\"evidence\":{","\"evidence\":{\"label\":"+evidence.replace("Total 118.00","Invented")+","))));
    }
}
