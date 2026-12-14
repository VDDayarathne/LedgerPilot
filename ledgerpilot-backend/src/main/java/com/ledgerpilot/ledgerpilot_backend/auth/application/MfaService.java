package com.ledgerpilot.ledgerpilot_backend.auth.application;

import com.ledgerpilot.ledgerpilot_backend.auth.domain.MfaCredential;
import com.ledgerpilot.ledgerpilot_backend.auth.persistence.*;
import com.ledgerpilot.ledgerpilot_backend.identity.persistence.UserRepository;
import com.ledgerpilot.ledgerpilot_backend.audit.application.AuditService;
import com.ledgerpilot.ledgerpilot_backend.common.api.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import javax.crypto.*;
import javax.crypto.spec.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.Instant;
import java.util.*;

@Service @Transactional
public class MfaService {
    private final UserRepository users;private final MfaCredentialRepository credentials;private final RefreshSessionRepository sessions;
    private final PasswordEncoder passwords;private final TokenCodec codec;private final AuditService audit;private final SecretKeySpec key;
    private final SecureRandom random=new SecureRandom();
    public MfaService(UserRepository u,MfaCredentialRepository c,RefreshSessionRepository s,PasswordEncoder p,TokenCodec t,AuditService a,@Value("${app.auth.mfa-key:${app.documents.storage-key}}")String secret){users=u;credentials=c;sessions=s;passwords=p;codec=t;audit=a;byte[] bytes=Base64.getDecoder().decode(secret);if(bytes.length!=32)throw new IllegalArgumentException("MFA key must be 32 base64-encoded bytes.");key=new SecretKeySpec(bytes,"AES");}
    public record Status(boolean enabled,int recoveryCodesRemaining){}
    public record Enrollment(String secret,String uri,Instant expiresAt){}
    public Status status(String user){var c=credentials.findById(user);return c.map(x->new Status(x.isEnabled(),hashes(x).size())).orElse(new Status(false,0));}
    public Enrollment begin(String user,String password){checkPassword(user,password);if(status(user).enabled())throw error("MFA_ALREADY_ENABLED","MFA is already enabled.");byte[] secret=new byte[20];random.nextBytes(secret);var c=credentials.findById(user).orElse(new MfaCredential(user,""));c.setEncryptedSecret(encrypt(secret,user));c.setEnrollmentExpiresAt(Instant.now().plusSeconds(600));c.setLastUsedStep(-1);credentials.save(c);String base32=Totp.base32(secret);audit.record(null,user,"MFA_ENROLLMENT_STARTED","USER",user,null);return new Enrollment(base32,"otpauth://totp/LedgerPilot:"+user+"?secret="+base32+"&issuer=LedgerPilot&algorithm=SHA1&digits=6&period=30",c.getEnrollmentExpiresAt());}
    public List<String> enable(String user,String password,String code){checkPassword(user,password);var c=credentials.findById(user).orElseThrow(()->error("MFA_ENROLLMENT_REQUIRED","Start enrollment first."));if(c.isEnabled()||!c.getEnrollmentExpiresAt().isAfter(Instant.now()))throw error("MFA_ENROLLMENT_EXPIRED","Start a new enrollment.");verifyTotp(c,code);c.setEnabled(true);List<String> recovery=new ArrayList<>();for(int i=0;i<10;i++)recovery.add(codec.random());c.setRecoveryHashes(String.join(",",recovery.stream().map(codec::hash).toList()));sessions.revokeAllForUser(user,Instant.now());audit.record(null,user,"MFA_ENABLED","USER",user,null);return recovery;}
    public void disable(String user,String password,String code){checkPassword(user,password);verifyLogin(user,code);credentials.findById(user).filter(MfaCredential::isEnabled).orElseThrow(()->error("MFA_NOT_ENABLED","MFA is not enabled."));credentials.deleteById(user);sessions.revokeAllForUser(user,Instant.now());audit.record(null,user,"MFA_DISABLED","USER",user,null);}
    public boolean verifyLogin(String user,String code){users.lockForSecurity(user).orElseThrow(()->error("INVALID_SESSION","Sign in again."));var c=credentials.findById(user).filter(MfaCredential::isEnabled);if(c.isEmpty())return false;if(code==null||code.isBlank())throw new ApiException(HttpStatus.UNAUTHORIZED,"MFA_REQUIRED","Enter an authenticator or recovery code.");if(code.matches("[0-9]{6}")){verifyTotp(c.get(),code);}else{var hashes=hashes(c.get());if(!hashes.remove(codec.hash(code)))throw invalid();c.get().setRecoveryHashes(String.join(",",hashes));audit.record(null,user,"MFA_RECOVERY_USED","USER",user,null);}return true;}
    public boolean sessionVerified(String user,String session){return status(user).enabled()&&sessions.findByIdAndUserId(session,user).map(s->s.active()&&s.isMfaVerified()).orElse(false);}
    public void stepUp(String user,String password,String code){checkPassword(user,password);verifyLogin(user,code);}
    private void checkPassword(String user,String password){var u=users.lockForSecurity(user).orElseThrow(MfaService::invalid);if(!u.isEnabled()||password==null||!passwords.matches(password,u.getPasswordHash()))throw invalid();}
    private void verifyTotp(MfaCredential c,String supplied){if(supplied==null||!supplied.matches("[0-9]{6}"))throw invalid();byte[] secret=decrypt(c.getEncryptedSecret(),c.getUserId());long now=Instant.now().getEpochSecond()/30;for(long step=now-1;step<=now+1;step++){if(step>c.getLastUsedStep()&&MessageDigest.isEqual(Totp.code(secret,step).getBytes(StandardCharsets.US_ASCII),supplied.getBytes(StandardCharsets.US_ASCII))){c.setLastUsedStep(step);return;}}throw invalid();}
    private List<String> hashes(MfaCredential c){return new ArrayList<>(c.getRecoveryHashes().isBlank()?List.of():Arrays.asList(c.getRecoveryHashes().split(",")));}
    private String encrypt(byte[] secret,String user){byte[] iv=new byte[12];random.nextBytes(iv);byte[] data=crypt(Cipher.ENCRYPT_MODE,secret,iv,user);return Base64.getEncoder().encodeToString(ByteBuffer.allocate(12+data.length).put(iv).put(data).array());}
    private byte[] decrypt(String value,String user){byte[] all=Base64.getDecoder().decode(value);return crypt(Cipher.DECRYPT_MODE,Arrays.copyOfRange(all,12,all.length),Arrays.copyOf(all,12),user);}
    private byte[] crypt(int mode,byte[] data,byte[] iv,String user){try{var c=Cipher.getInstance("AES/GCM/NoPadding");c.init(mode,key,new GCMParameterSpec(128,iv));c.updateAAD(user.getBytes(StandardCharsets.UTF_8));return c.doFinal(data);}catch(GeneralSecurityException e){throw new IllegalStateException("MFA encryption integrity failure.",e);}}
    private static ApiException invalid(){return new ApiException(HttpStatus.UNAUTHORIZED,"INVALID_MFA","Password or second factor is invalid or already used.");}
    private static ApiException error(String code,String message){return new ApiException(HttpStatus.CONFLICT,code,message);}
}
