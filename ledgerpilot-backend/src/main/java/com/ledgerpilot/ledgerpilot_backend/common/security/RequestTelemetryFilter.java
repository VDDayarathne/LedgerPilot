package com.ledgerpilot.ledgerpilot_backend.common.security;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.stereotype.Component;
import org.springframework.core.annotation.Order;
import org.springframework.web.filter.OncePerRequestFilter;
import io.micrometer.core.instrument.*;
import java.io.IOException;
import java.util.UUID;

/** Fixed-cardinality metrics; never records paths, query strings, users or payloads. */
@Component @Order(org.springframework.core.Ordered.HIGHEST_PRECEDENCE)
public class RequestTelemetryFilter extends OncePerRequestFilter {
    private final MeterRegistry registry;
    public RequestTelemetryFilter(MeterRegistry r){registry=r;}
    protected void doFilterInternal(HttpServletRequest q,HttpServletResponse s,FilterChain chain)throws ServletException,IOException{
        String id=q.getHeader("X-Correlation-Id");if(id==null)id=q.getHeader("X-Request-ID");
        if(id==null||!id.matches("[A-Za-z0-9_-]{8,80}"))id=UUID.randomUUID().toString();
        q.setAttribute("correlationId",id);s.setHeader("X-Correlation-Id",id);s.setHeader("X-Request-ID",id);
        s.setHeader("Permissions-Policy","camera=(), microphone=(), geolocation=()");
        Timer.Sample sample=Timer.start(registry);
        try{chain.doFilter(q,s);}finally{sample.stop(Timer.builder("ledgerpilot.http.duration").tag("statusClass",Integer.toString(s.getStatus()/100)+"xx").register(registry));}
    }
}
