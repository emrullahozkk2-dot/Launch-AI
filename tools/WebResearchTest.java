package com.emo.launchai;
import org.json.*;
public class WebResearchTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        JSONObject citation=new JSONObject().put("type","url_citation").put("url","https://example.com/news").put("title","Kaynak");
        JSONObject part=new JSONObject().put("type","output_text").put("text","Haber özeti").put("annotations",new JSONArray().put(citation));
        JSONObject message=new JSONObject().put("type","message").put("content",new JSONArray().put(part));
        JSONObject search=new JSONObject().put("type","web_search_call").put("status","completed");
        JSONObject response=new JSONObject().put("status","completed").put("output",new JSONArray().put(search).put(message));
        WebResearch.Result result=WebResearch.parse(response);check(!result.error&&result.sources.size()==1&&result.text.equals("Haber özeti"));
        response.put("status","incomplete");check(WebResearch.parse(response).error);response.put("status","completed");
        search.put("status","failed");check(WebResearch.parse(response).error);search.put("status","completed");
        citation.put("url","javascript:alert(1)");check(WebResearch.parse(response).error);
        check(!WebResearch.safeUrl("https://user:pass@example.com"));check(!WebResearch.safeUrl("file:///etc/passwd"));
        check(!WebResearch.safeUrl("http://example.com"));check(WebResearch.safeUrl("https://example.com/news"));
        part.put("text","");citation.put("url","https://example.com");check(WebResearch.parse(response).error);
        System.out.println("PASS: research requires completed search, nonempty answer and valid source citations");
    }
}
