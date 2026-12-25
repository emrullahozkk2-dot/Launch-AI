package com.emo.launchai;
public class OpenAIStatusTest {
 static void require(boolean value,String name){if(!value)throw new AssertionError(name);}
 public static void main(String[] args){
  require(OpenAIStatus.validModel("gpt-6.2-sol"),"model");
  require(!OpenAIStatus.validModel("gpt 6"),"invalid model");
  require(OpenAIStatus.error(401,"").contains("anahtarı"),"401");
  require(OpenAIStatus.error(403,"").contains("izin"),"403");
  require(OpenAIStatus.error(404,"model_not_found").contains("model"),"404");
  require(OpenAIStatus.error(429,"insufficient_quota").contains("bütçesi"),"quota");
  require(OpenAIStatus.error(429,"rate_limit_exceeded").contains("sınırı"),"rate");
  require(OpenAIStatus.error(503,"").contains("geçici"),"503");
  require(OpenAIStatus.empty("length").contains("token"),"length");
  System.out.println("PASS: OpenAI model and error diagnostics");
 }
}
