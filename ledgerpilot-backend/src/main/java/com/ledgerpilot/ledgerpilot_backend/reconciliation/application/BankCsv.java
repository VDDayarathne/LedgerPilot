package com.ledgerpilot.ledgerpilot_backend.reconciliation.application;
import com.ledgerpilot.ledgerpilot_backend.common.api.ApiException;
import com.ledgerpilot.ledgerpilot_backend.common.domain.Money;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import java.nio.*;
import java.nio.charset.*;
import java.math.BigDecimal;
import java.security.*;
import java.time.*;
import java.util.*;
import static com.ledgerpilot.ledgerpilot_backend.reconciliation.application.BankContracts.*;
@Component
public class BankCsv {
    public static final int MAX_BYTES=1024*1024,MAX_ROWS=1000;
    public static final String HEADER="transactionId,date,description,reference,amount,currency";
    public List<SourceRow> parse(byte[] bytes,String currency){
        if(bytes.length==0||bytes.length>MAX_BYTES)throw error("CSV_SIZE_INVALID","Use a nonempty CSV up to 1 MiB.");String text;
        try{text=StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();}catch(CharacterCodingException e){throw error("CSV_ENCODING_INVALID","Use UTF-8 CSV encoding.");}
        if(text.startsWith("\ufeff"))text=text.substring(1);for(int i=0;i<text.length();i++){char c=text.charAt(i);if((c<32&&c!='\r'&&c!='\n'&&c!='\t')||c==127)throw error("CSV_CONTENT_INVALID","CSV contains unsupported control characters.");}
        var rows=records(text);if(rows.size()<2||!rows.getFirst().equals(List.of("transactionId","date","description","reference","amount","currency")))throw error("CSV_HEADER_INVALID","Use the exact header: "+HEADER);
        List<SourceRow> parsed=new ArrayList<>();for(int i=1;i<rows.size();i++){
            var r=rows.get(i);int number=i+1;if(r.size()!=6)throw error("CSV_COLUMNS_INVALID","Record "+number+" must have exactly six columns.");String id=r.get(0).strip(),date=r.get(1).strip(),description=r.get(2).strip(),reference=r.get(3).strip(),amount=r.get(4).strip(),unit=r.get(5).strip();
            if(id.isBlank()||id.length()>120||description.isBlank()||description.length()>500||reference.length()>160)throw error("CSV_FIELD_INVALID","Record "+number+" has an empty or oversized ID, description, or reference.");
            if(!unit.matches("[A-Z]{3}")||!unit.equals(currency))throw error("CSV_CURRENCY_MISMATCH","Record "+number+" must use the bank account currency "+currency+".");
            LocalDate day;String canonical;try{if(!date.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}"))throw new IllegalArgumentException();day=LocalDate.parse(date);if(day.getYear()<1900)throw new IllegalArgumentException();}catch(RuntimeException e){throw error("CSV_DATE_INVALID","Record "+number+" needs a valid YYYY-MM-DD date from 1900 onward.");}
            try{if(!amount.matches("[+-]?(?:0|[1-9][0-9]{0,14})(?:\\.[0-9]{1,4})?"))throw new IllegalArgumentException();var money=new Money(new BigDecimal(amount),unit);if(money.amount().signum()==0)throw new IllegalArgumentException();canonical=money.amount().toPlainString();}catch(IllegalArgumentException|ArithmeticException e){throw error("CSV_AMOUNT_INVALID","Record "+number+" needs a nonzero signed decimal with exact currency precision; use no grouping separators.");}
            String fingerprint=hash(framed(List.of(day.toString(),description,reference,canonical,unit)).getBytes(StandardCharsets.UTF_8));parsed.add(new SourceRow(number,id,day,description,reference,canonical,unit,hash(id.getBytes(StandardCharsets.UTF_8)),fingerprint));
        }return List.copyOf(parsed);
    }
    private List<List<String>> records(String text){
        List<List<String>> result=new ArrayList<>();List<String> row=new ArrayList<>();var field=new StringBuilder();boolean quoted=false,closed=false,started=false;
        for(int i=0;i<text.length();i++){
            char c=text.charAt(i);started=true;
            if(quoted){if(c=='"'){if(i+1<text.length()&&text.charAt(i+1)=='"'){field.append('"');i++;}else{quoted=false;closed=true;}}else{if(c=='\r'&&i+1<text.length()&&text.charAt(i+1)=='\n'){field.append('\n');i++;}else field.append(c);}}
            else if(c==','){row.add(field.toString());field.setLength(0);closed=false;if(row.size()>6)throw error("CSV_COLUMNS_INVALID","CSV has too many columns.");}
            else if(c=='\r'||c=='\n'){if(c=='\r'&&i+1<text.length()&&text.charAt(i+1)=='\n')i++;row.add(field.toString());result.add(List.copyOf(row));if(result.size()>MAX_ROWS+1)throw error("CSV_ROW_LIMIT","Import at most 1,000 data records at a time.");row.clear();field.setLength(0);closed=false;started=false;}
            else if(c=='"'){if(field.length()!=0||closed)throw error("CSV_QUOTE_INVALID","Quotes must enclose an entire field and embedded quotes must be doubled.");quoted=true;}
            else {if(closed)throw error("CSV_QUOTE_INVALID","Unexpected characters after a closing quote.");field.append(c);}
            if(field.length()>4096)throw error("CSV_FIELD_LIMIT","A CSV field exceeds the supported size.");
        }
        if(quoted)throw error("CSV_QUOTE_INVALID","CSV has an unterminated quoted field.");if(started||!row.isEmpty()){row.add(field.toString());result.add(List.copyOf(row));}if(result.size()>MAX_ROWS+1)throw error("CSV_ROW_LIMIT","Import at most 1,000 data records at a time.");return result;
    }
    public static String hash(byte[] bytes){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));}catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}}
    private static String framed(List<String> values){return values.stream().map(v->v.length()+":"+v).collect(java.util.stream.Collectors.joining());}
    private static ApiException error(String code,String message){return new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,code,message);}
}
