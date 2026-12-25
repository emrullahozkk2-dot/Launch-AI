from router import route,faults,safe_menu
assert route("Ana ekrana geç")[0]=="home"
assert route("Chrome aç")==("app","chrome")
assert route("YouTube uygulamasını aç")==("app","youtube")
assert route("canlı verileri oku ve yorumla")[0]=="live"
assert route("hata kodlarını oku")[0]=="faults"
assert route("ekranda ne var")[0]=="screen"
assert route("nasılsın")[0]=="chat"
assert route("hata kodlarını sil")[0]!="app"
assert faults("P0401 P0401 U0100")==["P0401","U0100"]
assert safe_menu("hata kodları")=="fault" and safe_menu("hata kodları sil")==""
print("PASS: Turkish Windows routes and read-only menu safety")
