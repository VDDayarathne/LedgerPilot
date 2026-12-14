package com.ledgerpilot.ledgerpilot_backend;
import com.ledgerpilot.ledgerpilot_backend.common.security.JsonBodyLimitFilter;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.jupiter.api.Assertions.*;

class JsonBodyLimitTests {
    @Test void oversizedDeclaredAndChunkedBodiesAreRejectedBeforeParsing()throws Exception{
        for(boolean chunked:new boolean[]{false,true}){
            var request=new MockHttpServletRequest(){public long getContentLengthLong(){return chunked?-1:super.getContentLengthLong();}};
            request.setContentType("application/json");request.setContent(new byte[1025]);var response=new MockHttpServletResponse();var reached=new AtomicBoolean();
            new JsonBodyLimitFilter(1024).doFilter(request,response,(q,s)->reached.set(true));assertEquals(413,response.getStatus());assertFalse(reached.get());assertTrue(response.getContentAsString().contains("JSON_BODY_LIMIT"));
        }
    }
    @Test void structuredJsonAndMultibyteLimitsUseBytes()throws Exception{
        var request=new MockHttpServletRequest();request.setContentType("application/problem+json; charset=UTF-8");request.setContent("€".repeat(400).getBytes(StandardCharsets.UTF_8));var response=new MockHttpServletResponse();
        new JsonBodyLimitFilter(1024).doFilter(request,response,(q,s)->fail("Oversized bytes reached parser"));assertEquals(413,response.getStatus());
    }
    @Test void exactBoundaryPreservesBodyAndMultipartKeepsItsOwnPipeline()throws Exception{
        for(String type:new String[]{"application/json","multipart/form-data; boundary=test"}){
            var request=new MockHttpServletRequest();request.setContentType(type);byte[] bytes=new byte[type.startsWith("multipart")?2048:1024];java.util.Arrays.fill(bytes,(byte)'x');request.setContent(bytes);var response=new MockHttpServletResponse();var reached=new AtomicBoolean();
            new JsonBodyLimitFilter(1024).doFilter(request,response,(q,s)->{assertArrayEquals(bytes,q.getInputStream().readAllBytes());reached.set(true);});assertTrue(reached.get());
        }
    }
    @Test void unsafeConfigurationCannotDisableTheLimit(){assertThrows(IllegalArgumentException.class,()->new JsonBodyLimitFilter(0));assertThrows(IllegalArgumentException.class,()->new JsonBodyLimitFilter(1048577));}
}
