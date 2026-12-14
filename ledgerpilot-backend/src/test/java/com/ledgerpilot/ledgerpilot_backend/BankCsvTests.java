package com.ledgerpilot.ledgerpilot_backend;
import com.ledgerpilot.ledgerpilot_backend.reconciliation.application.BankCsv;
import com.ledgerpilot.ledgerpilot_backend.common.api.ApiException;
import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import static org.junit.jupiter.api.Assertions.*;
class BankCsvTests {
    final BankCsv parser=new BankCsv();
    @Test void quotedUtf8RecordsPreserveEvidenceAndNormalizeExactAmounts(){String csv="\ufeff"+BankCsv.HEADER+"\r\nAbC,2026-12-14,\"Supplier, \"\"test\"\"\r\nsecond line\",REF,+118.000,LKR\r\n";var r=parser.parse(csv.getBytes(StandardCharsets.UTF_8),"LKR").getFirst();assertEquals("Supplier, \"test\"\nsecond line",r.description());assertEquals("118.00",r.amount());assertEquals(2,r.row());assertEquals(64,r.fingerprint().length());}
    @Test void malformedSyntaxDatesAmountsAndCurrenciesFailClosed(){
        for(String row:new String[]{"A,2026-02-30,Text,REF,1.00,LKR","A,2026-12-14,Text,REF,0,LKR","A,2026-12-14,Text,REF,1.001,LKR","A,2026-12-14,Text,REF,1.00,USD","A,2026-12-14,\"unclosed,REF,1.00,LKR","A,2026-12-14,\"Text\"bad,REF,1,LKR","A,2026-12-14,Te\"xt,REF,1,LKR","A,2026-12-14,Text,REF,1,LKR,extra","A,1899-12-31,Text,REF,1,LKR","A,2026-12-14,Text,REF,1e2,LKR"})assertThrows(ApiException.class,()->parser.parse((BankCsv.HEADER+"\n"+row).getBytes(StandardCharsets.UTF_8),"LKR"),row);
        assertThrows(ApiException.class,()->parser.parse(new byte[]{(byte)0xff},"LKR"));assertThrows(ApiException.class,()->parser.parse((BankCsv.HEADER+"\nA,2026-12-14,\0,REF,1,LKR").getBytes(StandardCharsets.UTF_8),"LKR"));
    }
    @Test void boundedParsingRejectsExcessRowsFieldsBytesAndWrongHeader(){assertThrows(ApiException.class,()->parser.parse((BankCsv.HEADER+"\n"+"A,2026-12-14,Text,REF,1,LKR\n".repeat(1001)).getBytes(StandardCharsets.UTF_8),"LKR"));assertThrows(ApiException.class,()->parser.parse(new byte[BankCsv.MAX_BYTES+1],"LKR"));assertThrows(ApiException.class,()->parser.parse((BankCsv.HEADER+"\nA,2026-12-14,"+"x".repeat(5000)+",REF,1,LKR").getBytes(StandardCharsets.UTF_8),"LKR"));assertThrows(ApiException.class,()->parser.parse("date,amount\n2026-12-14,1".getBytes(StandardCharsets.UTF_8),"LKR"));}
}
