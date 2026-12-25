"""Pure Turkish command routing shared by the Windows application and tests."""
import re
import unicodedata

def fold(text):
    text=unicodedata.normalize("NFD",text.casefold()).replace("ı","i")
    return " ".join(re.sub(r"[^a-z0-9 ]","", "".join(c for c in text if unicodedata.category(c)!="Mn")).split())

def route(raw):
    t=fold(raw)
    t=re.sub(r"^(?:hey asistan|hey cudi|cudi|asistan|lutfen)\s*","",t).strip()
    if not t:return "wake",""
    if re.fullmatch(r"dur|sus|bekle|uyu|sohbeti bitir|sohbeti kapat",t):return "stop",""
    if re.fullmatch(r"(?:(?:windows|pc|bilgisayar) )?(?:ana ekran(?:a|i|ina)?|masaustu(?:ne|nu)?|ana sayfa(?:ya)?)(?: (?:gec|git|don|ac|goster))?",t):return "home",""
    if re.fullmatch(r"geri(?: (?:gec|git|don))?",t):return "back",""
    if re.search(r"\b(?:canli veri(?:ler|leri|lerini)?|live data)\b",t) and re.search(r"\b(?:oku|yorumla|analiz|incele|goster|degerlendir)\b",t):return "live",t
    if re.search(r"\b(?:hata|ariza) (?:kodlari|kodlarini|listesi|listesini)\s+(?:oku|goster|listele)\b",t) or re.search(r"\b(?:hatalari|arizalari|kodlari) oku\b",t):return "faults",t
    if re.search(r"\b(?:ekrani oku|ekrani gor|ekranda ne var|ekranda ne yaziyor|ekranda ne goruyorsun|ekrani analiz et|ekrani incele|ekrandaki her seyi oku|ana ekranda her seyi oku)\b",t):return "screen",t
    if re.search(r"\b(?:yerel tanilama|local diagnosis|canli veri|hata kodlari|ecu bilgisi)\b",t) and re.search(r"\b(?:ac|gir|sec|gec)\b",t):return "menu",t
    if not re.search(r"\b(?:nedir|neden|nasil|acikla|sil|sifirla|kodlama|programla|adaptasyon|ariza|hata|test|menu)\b",t):
        target=re.sub(r"^(?:ac|baslat|calistir) +","",t)
        target=re.sub(r" +(ac|baslat|calistir|acar misin)$","",target)
        if target!=t:
            target=re.sub(r" (?:uygulamasini|programini|uygulamayi|programi|uygulama|program)$","",target)
            return "app",target
    return "chat",raw

def faults(text):
    return list(dict.fromkeys(re.findall(r"(?i)\b[PCBU][0-3][0-9A-F]{3}\b",text.upper())))

def safe_menu(text):
    t=fold(text)
    if re.search(r"\b(?:sil|silme|delete|clear|reset|sifirla|kodlama|programlama|write|adaptasyon|aktif test|actuator|regeneration|rejenerasyon|immo)\b",t):return ""
    for k,terms in {
        "local":["yerel tanilama","local diagnosis","diagnostica locale"],
        "live":["canli veri","canli veriler","live data","data stream","dati in tempo reale"],
        "fault":["hata kodlari","ariza kodlari","fault codes","read codes","dtc"],
        "info":["ecu bilgisi","ecu information","system information"],
    }.items():
        if any(re.search(r"\b"+re.escape(x)+r"\b",t) for x in terms):return k
    return ""
