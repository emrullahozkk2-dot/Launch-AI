package com.emo.launchai;
/** Attribution for openly licensed, generic reference photos. */
final class PhotoReference {
 final String file,credit,license,source;
 PhotoReference(String file,String credit,String license,String source){this.file=file;this.credit=credit;this.license=license;this.source=source;}
 static PhotoReference forFamily(String family){
   switch(family){
    case "EGR": return new PhotoReference("egr.jpg","Paruna12 / Wikimedia Commons","CC BY-SA 4.0","https://commons.wikimedia.org/wiki/File:03G131501J_EGR.jpg");
    case "DPF": return new PhotoReference("dpf.jpg","Marxandrade / Wikimedia Commons","CC0 1.0","https://commons.wikimedia.org/wiki/File:Cdc2filters.jpg");
    case "Turbo": return new PhotoReference("turbo.jpg","Tiia Monto / Wikimedia Commons","CC BY 4.0","https://commons.wikimedia.org/wiki/File:Turbocharger_3.jpg");
    case "Enjektör": return new PhotoReference("injector.jpg","Panoha / Wikimedia Commons","CC BY-SA 3.0","https://commons.wikimedia.org/wiki/File:Bosch_common_rail_injector.JPG");
    default:return null;
   }
 }
}
