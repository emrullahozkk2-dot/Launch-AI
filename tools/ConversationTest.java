package com.emo.launchai;
import java.util.*;
public class ConversationTest {
 static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
 public static void main(String[] args){
  List<FaultSession.Fault> f=FaultSession.parse("Arıza kodları | P0401 | EGR yetersiz akış | P2002 | DPF verimi düşük | P0401 | Sil",false);
  check(f.size()==2,"duplicate screen code");
  check(f.get(0).code.equals("P0401")&&f.get(0).label.equals("EGR yetersiz akış"),"screen label");
  check(FaultSession.select(f,"EGR").get(0).code.equals("P0401"),"EGR selection");
  check(FaultSession.select(f,"ikinci").get(0).code.equals("P2002"),"ordinal");
  check(FaultSession.select(f,"P2002").size()==1,"exact DTC");
  check(FaultSession.parse("VIN ABCP0401XYZ",false).isEmpty(),"false positive");
  check(FaultSession.parse("P0401",true).size()==1,"explicit");
  check(FaultSession.readout(f).contains("Hangi hata")&&!FaultSession.readout(f).contains("olası"),"read only");
  check(!SpeechTurn.interrupt("egr yetersiz","EGR yetersiz akış olabilir"),"echo");
  check(SpeechTurn.interrupt("dur","EGR valfini kontrol et"),"stop");
  check(SpeechTurn.interrupt("dpf","EGR valfini kontrol et"),"short selection");
  check(SpeechTurn.interrupt("bir dakika","EGR valfini kontrol et"),"barge");
  check(FaultSession.select(FaultSession.parse("DTC | P0401 | P0402",false),"EGR").size()==2,"ambiguous EGR");
  System.out.println("PASS: screen codes, labels, selection, ambiguity, read-first, interruption and echo filtering");
 }
}
