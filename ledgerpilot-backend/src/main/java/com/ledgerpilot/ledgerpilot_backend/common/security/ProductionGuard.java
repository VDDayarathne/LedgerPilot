package com.ledgerpilot.ledgerpilot_backend.common.security;
import org.springframework.context.annotation.*;
import org.springframework.core.env.Environment;
import org.springframework.beans.factory.InitializingBean;
import java.net.URI;
import java.util.*;
@Configuration @Profile("prod")
public class ProductionGuard implements InitializingBean {
    private final Environment env;
    public ProductionGuard(Environment e){env=e;}
    public void afterPropertiesSet(){validate(env);}
    public static void validate(Environment e){
        if(Arrays.stream(e.getActiveProfiles()).anyMatch(p->Set.of("dev","test").contains(p)))fail("Production cannot include dev/test profiles.");
        require(e,"app.auth.cookie-secure","true");require(e,"app.security.require-privileged-mfa","true");
        require(e,"server.ssl.enabled","true");require(e,"spring.jpa.hibernate.ddl-auto","validate");
        require(e,"management.endpoint.health.show-details","never");
        if(!"health".equals(e.getProperty("management.endpoints.web.exposure.include")))fail("Only health may be exposed.");
        https(e.getProperty("app.auth.frontend-base-url"));
        for(String origin:e.getRequiredProperty("app.cors.allowed-origins").split(","))https(origin.trim());
        if(!Set.of("Lax","Strict").contains(e.getProperty("app.auth.cookie-same-site")))fail("Review same-site cookie policy.");
        for(String key:List.of("app.auth.jwt-secret","app.documents.shared-secret")){String value=e.getProperty(key,"");if(value.length()<32||value.toLowerCase(Locale.ROOT).matches(".*(test|example|change-me).*"))fail("Production secrets must be independently generated.");}
        if(e.getProperty("spring.mail.host","localhost").matches("localhost|127\\.0\\.0\\.1"))fail("Configure production mail before launch.");
    }
    private static void require(Environment e,String key,String value){if(!value.equals(e.getProperty(key)))fail("Unsafe production setting: "+key);}
    private static void https(String value){try{URI u=URI.create(value);if(!"https".equals(u.getScheme())||u.getHost()==null||u.getUserInfo()!=null||u.getQuery()!=null||u.getFragment()!=null||!(u.getPath().isEmpty()||u.getPath().equals("/")))fail("Use explicit HTTPS web origins.");}catch(IllegalArgumentException ex){fail("Use explicit HTTPS web origins.");}}
    private static void fail(String text){throw new IllegalStateException(text);}
}
