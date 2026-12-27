# ATLAS ONE — 1.0, exclusiv QT Demo

Proiect Android nativ independent de ScalpAtlas. Identificator: `ro.atlasone.demo`.
Nu are acces la Internet, nu cere credențiale, nu editează miza și nu conține un executor Real.
Nu instala peste SA; ambele pot fi instalate, însă trebuie să ruleze numai un serviciu auto.

## Configurație
- SELL: trend descendent (centrele celor 3 corpuri anterioare în coborâre), lumânare vie roșie cu fitil inferior de cel puțin 2× corpul.
- BUY: invers, trend ascendent, lumânare verde cu fitil superior de cel puțin 2× corpul.
- Pragurile vizuale sunt alegeri inițiale de implementare, nu o strategie validată financiar.
- M5, expirare 3 minute, payout minim 92%, rotație la fiecare 60 secunde; maximum un ordin propriu într-o fereastră de 3 minute. Miza setată manual în broker este lăsată intactă.
- Bip la solicitarea de apăsare; înregistrare locală MP4 din capturi de ecran (aprox. 2 cadre/secundă, fără microfon).
- Fără istoric, fără martingale, fără selectarea contului, fără coordonate fixe pentru apăsarea BUY/SELL.
- Dacă QT Demo nu este explicit în antet sau QT Real apare oriunde în arborele accesibil, nu se apasă nimic. La pierderea confirmării Demo, înregistrarea se oprește. Payout/expirare neidentificabile, butoane ambigue sau capturi indisponibile blochează intrarea.
- Solicitarea de click nu dovedește că ordinul a fost acceptat. În caz de click neconfirmat, blocarea de 180 s rămâne activă. O poziție activă vizibilă pe pagina curentă blochează intrarea. Nu există verificare prin istoric.
- Rotația necesită noduri de accesibilitate identificabile, inclusiv confirmarea QT Demo în selector; dacă nu apare, nu se atinge selectorul de cont și se oprește navigarea.
- Capturile și clipurile sunt locale, în Movies/AtlasOne. Payout, M5 și expirarea sunt citite din elementele accesibile, nu presupuse.

## Compilare
Necesită JDK 17, Android SDK 35, Gradle 8.10.2. Din acest director:
```bash
bash tests/run.sh
gradle --no-daemon :app:assembleDebug
```
APK rezultat: `app/build/outputs/apk/debug/app-debug.apk`.
Alternativ, creează un repository **separat, privat** în GitHub, adaugă toate fișierele (inclusiv .github/workflows/android.yml). Workflow-ul ATLAS ONE APK verifică testele și publică artefactul ATLAS-ONE.apk după compilare.
Nu se editează repository-ul ScalpAtlas.

## Teste incluse și limite
21 verificări JVM: siguranță Demo, cont mixt/Real, M5, expirare, payout, pauză, rotație, strategie și recunoașterea imaginilor sintetice.
În acest mediu testele JVM au trecut; SDK-ul Android și Gradle lipsesc. APK-ul, accesibilitatea reală, forma live, rotația și salvarea video pe Motorola G24 nu au fost validate. Înainte de utilizare trebuie testat exclusiv Demo pe dispozitiv. Nu există promisiune de profit.
