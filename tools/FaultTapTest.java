package com.emo.launchai;
import java.util.*;
public class FaultTapTest {
 static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
 public static void main(String[] args){
  String list="Arıza kodları | Model: Audi A5 | Motor kodu: CAGA | P164D00 | Düşük yağ basıncı şalteri | U140A00 | Terminal 30 açık devre | 00532 | Besleme voltajı düşük | 238040 km";
  List<FaultSession.Fault> available=FaultTap.available(list);
  check(available.size()==3,"all selected diagnostic codes, no mileage");
  check(FaultTap.choose("U140A00",list,available).code.equals("U140A00"),"second tapped code, not first");
  check(FaultTap.choose("Terminal 30 açık devre",list,available).code.equals("U140A00"),"description-only row");
  check(FaultTap.choose("00532",list,available).code.equals("00532"),"legacy VAG row");
  check(FaultTap.choose("P164D00 | Düşük yağ basıncı şalteri",list,available).family().equals("Yağ basıncı"),"specific oil pressure");
  check(FaultTap.choose("P164D00 | U140A00",list,available)==null,"multiple codes never guess");
  check(FaultTap.choose("00532 | U140A00",list,available)==null,"mixed list never guess");
  check(FaultTap.detailHeading("Fault details | U140A00")&&!FaultTap.detailHeading(list),"opaque detail fallback heading");
  check(FaultTap.choose("Clear U140A00",list,available)==null,"action not fault");
  check(FaultTap.choose("238040 km",list,available)==null,"not mileage");
  check(FaultTap.available("DTC | 238040 distance").isEmpty(),"not six digits");
  check(FaultTap.available("Model | 00532 km").isEmpty(),"numeric outside diagnostics");
  check(FaultTap.detail(list,"Arıza kodu | U140A00 | Terminal 30 açık devre").code.equals("U140A00"),"detail transition after tap");
  check(FaultTap.detail(list,"P0401 | EGR")==null,"unrelated detail never guess");
  check(FaultTap.detail(list,list)==null,"unchanged list");
  check(FaultTap.context(list).contains("Model: Audi A5")&&!FaultTap.context(list).contains("P164D00"),"limited vehicle context");
  check(!FaultTap.context("VIN: WAUZZZ8T2EA033791 | Model: WAUZZZ8T2EA033791").contains("WAUZZZ8T2EA033791"),"redacted VIN");
  check(FaultTap.duplicate("U140A00","U140A00",350)&&!FaultTap.duplicate("U140A00","P164D00",350)&&!FaultTap.duplicate("U140A00","U140A00",900),"dedupe rapid duplicate only");
  check(OfflineHelp.fault("P164D00","Düşük yağ basıncı şalteri","Yağ basıncı").contains("motoru durdur"),"offline high priority");
  check(OfflineHelp.fault("U140A00","Terminal 30 açık devre","Elektrik/iletişim").contains("voltaj düşümü"),"offline electrical test");
  check(OfflineHelp.fault("P040100","","EGR").contains("EGR akışı yetersiz"),"base code with suffix 00");
  System.out.println("PASS: touched row, ambiguity, legacy codes, safe context, detail fallback and offline tests");
 }
}
