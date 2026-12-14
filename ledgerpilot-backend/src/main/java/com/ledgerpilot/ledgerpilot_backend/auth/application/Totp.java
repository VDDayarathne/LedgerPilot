package com.ledgerpilot.ledgerpilot_backend.auth.application;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.util.Locale;

/** RFC 6238 SHA-1, six digits, thirty seconds; no network dependency. */
public final class Totp {
    private Totp() {}
    public static String code(byte[] secret,long step){
        try { var mac=Mac.getInstance("HmacSHA1");mac.init(new SecretKeySpec(secret,"HmacSHA1"));
            byte[] hash=mac.doFinal(ByteBuffer.allocate(8).putLong(step).array());int offset=hash[19]&15;
            int value=ByteBuffer.wrap(hash,offset,4).getInt()&0x7fffffff;
            return String.format(Locale.ROOT,"%06d",value%1_000_000);
        }catch(java.security.GeneralSecurityException e){throw new IllegalStateException("TOTP unavailable",e);}
    }
    public static String base32(byte[] bytes){String alphabet="ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";StringBuilder out=new StringBuilder();int bits=0,value=0;for(byte b:bytes){value=(value<<8)|(b&255);bits+=8;while(bits>=5){bits-=5;out.append(alphabet.charAt((value>>bits)&31));}}if(bits>0)out.append(alphabet.charAt((value<<(5-bits))&31));return out.toString();}
}
