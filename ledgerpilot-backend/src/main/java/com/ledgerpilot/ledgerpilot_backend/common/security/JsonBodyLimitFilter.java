package com.ledgerpilot.ledgerpilot_backend.common.security;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** Bound JSON before deserialization, including chunked bodies; multipart has separate limits. */
@Component @Order(org.springframework.core.Ordered.HIGHEST_PRECEDENCE + 1)
public class JsonBodyLimitFilter extends OncePerRequestFilter {
    private final int limit;
    public JsonBodyLimitFilter(@Value("${app.security.max-json-bytes:262144}") int bytes){
        if(bytes<1024||bytes>1048576)throw new IllegalArgumentException("JSON body limit must be 1 KiB–1 MiB.");limit=bytes;
    }
    protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain chain)throws ServletException,IOException{
        String type=request.getContentType();String media=type==null?"":type.split(";",2)[0].trim().toLowerCase(Locale.ROOT);
        if(!media.equals("application/json")&&!(media.startsWith("application/")&&media.endsWith("+json"))){chain.doFilter(request,response);return;}
        if(request.getContentLengthLong()>limit){reject(response);return;}
        byte[] body=request.getInputStream().readNBytes(limit+1);
        if(body.length>limit){reject(response);return;}
        chain.doFilter(new HttpServletRequestWrapper(request){
            public ServletInputStream getInputStream(){var stream=new ByteArrayInputStream(body);return new ServletInputStream(){
                public int read(){return stream.read();}
                public int read(byte[] bytes,int offset,int length){return stream.read(bytes,offset,length);}
                public boolean isFinished(){return stream.available()==0;}
                public boolean isReady(){return true;}
                public void setReadListener(ReadListener listener){throw new IllegalStateException("Only synchronous request bodies are supported.");}
            };}
            public BufferedReader getReader(){return new BufferedReader(new InputStreamReader(getInputStream(),StandardCharsets.UTF_8));}
        },response);
    }
    private void reject(HttpServletResponse response)throws IOException{response.setStatus(413);response.setContentType("application/json");response.setHeader("Cache-Control","no-store");response.getWriter().write("{\"status\":413,\"code\":\"JSON_BODY_LIMIT\",\"message\":\"JSON request body exceeds the configured byte limit.\"}");}
}
