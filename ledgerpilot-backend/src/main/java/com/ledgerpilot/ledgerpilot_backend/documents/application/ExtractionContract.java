package com.ledgerpilot.ledgerpilot_backend.documents.application;

import tools.jackson.databind.JsonNode;
import java.util.Set;

/** Structural validation of untrusted local processor output; never validates financial truth. */
public final class ExtractionContract {
    private ExtractionContract() {}
    private static final Set<String> FIELDS=Set.of("merchant","date","currency","reference","subtotal","tax","total");

    public static boolean valid(JsonNode r) {
        if(r==null||r.path("schemaVersion").asInt()!=1||!text(r.path("provider"),100)||!text(r.path("rulesVersion"),80)
                ||!score(r.path("overallConfidence"))||!r.path("pages").isArray()||r.path("pages").size()>10
                ||!r.path("fields").isObject()||!r.path("issues").isArray()||r.path("issues").size()>50)return false;
        var pages=r.path("pages");
        for(int i=0;i<pages.size();i++){
            var p=pages.get(i);
            if(p.path("number").asInt()!=i+1||p.path("width").asInt()<1||p.path("width").asInt()>2000
                    ||p.path("height").asInt()<1||p.path("height").asInt()>2000||!p.path("lines").isArray()||p.path("lines").size()>2000)return false;
            for(var line:p.path("lines"))if(!text(line.path("text"),2000)||!score(line.path("confidence"))||!box(line.path("box")))return false;
        }
        for(String name:r.path("fields").propertyNames()){
            var f=r.path("fields").get(name);
            if(!FIELDS.contains(name)||!candidate(f,pages))return false;
            if(f.has("alternatives")) {
                if(!f.path("alternatives").isArray()||f.path("alternatives").size()>8)return false;
                for(var alternative:f.path("alternatives"))if(!candidate(alternative,pages)||alternative.has("alternatives"))return false;
            }
        }
        for(var issue:r.path("issues"))if(!text(issue,80)||!issue.asText().matches("[A-Z_]{1,80}"))return false;
        return true;
    }
    private static boolean candidate(JsonNode f,JsonNode pages) {
        if(!text(f.path("value"),2000)||!score(f.path("confidence"))||!evidence(f.path("evidence"),pages))return false;
        var label=f.path("evidence").get("label");
        return label==null||evidence(label,pages);
    }
    private static boolean evidence(JsonNode e,JsonNode pages) {
        if(!text(e.path("text"),2000)||!box(e.path("box")))return false;
        int page=e.path("page").asInt(),line=e.path("line").asInt(-1);
        if(page<1||page>pages.size()||line<0||line>=pages.get(page-1).path("lines").size())return false;
        var source=pages.get(page-1).path("lines").get(line);
        return e.path("text").asText().equals(source.path("text").asText())&&e.path("box").equals(source.path("box"));
    }
    private static boolean text(JsonNode n,int limit){return n.isString()&&n.asText().length()<=limit;}
    private static boolean score(JsonNode n){return n.isNumber()&&Double.isFinite(n.asDouble())&&n.asDouble()>=0&&n.asDouble()<=1;}
    private static boolean box(JsonNode n){
        if(!n.isArray()||n.size()!=4)return false;
        for(var point:n)if(!point.isArray()||point.size()!=2||!score(point.get(0))||!score(point.get(1)))return false;
        return true;
    }
}
