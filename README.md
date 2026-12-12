# Uhmolah · عموله

Gjord för **LineageOS 23 (Android 16) och senare på OnePlus 13R** (kodnamn giulia).

Android-app: starta timer, ta foto först, spela in samtal, media eller video, och få ett ifyllt SNC-avtal med arvodesuträkning, signatur och sigill.

Utvecklad av: Shakoor

![Appikon](design/ikon-forhandsvisning.png)

## Funktioner

- **Timer och serienummer:** varje ärende får ett serienummer, `UHM-ÅÅÅÅ-NNNNNN`. Filerna får nummer som bygger på det: `-S01` skärmbild, `-B01` bild, `-V01` video, `-R01` röst.
- **Källor:** mikrofon, media i mobilen, telefonsamtal, appsamtal (WhatsApp, Zoom, Teams) och video med fram- och bakkamera samtidigt.
- **Flytande widget:** dubbeltryck startar inspelningen och enkeltryck stoppar och slutför dokumentet. Widgeten går att dra.
- **Samtal in/ut:** appen frågar "Starta timer?". Telefonnumret läggs in direkt, och en skärmbild kan tas.
- **Avtal:** "SNC – Avtal om arvode" fylls i automatiskt med parter, telefon, start och stopp, SNC CEO-uppgifter, filnummer och uträkning.
- **Prisregel:** första minuten är informativ, men debitering sker från första sekunden: 200 kr per påbörjad minut exklusive moms. Exempel: 6 s blir 200 kr, och 12 min 30 s blir 13 minuter, alltså 2 600 kr plus 650 kr moms (3 250 kr). En faktura skapas automatiskt.
- **Signatur och sigill:** ställs in under Inställningar. Ett dokument har bara en signatur och ett sigill. Sigillet är en PNG med transparens, och du kan ändra storlek, genomskinlighet och rotation.
- **Export och delning:** formaten är .docx, .odt, .pdf, .png, .jpg och .jpeg. Dokument kan markeras som färdiga eller ofärdiga (utkast) och delas via e-post, WhatsApp eller till en annan app eller mapp.
- **Lagring:** `Download/Uhmolah/<serienummer>/`, t.ex. `Download/Uhmolah/UHM-2026-000004/`. Där finns avtal (.docx, .pdf), faktura, ljud, video och skärmbilder. Demo ligger i `Download/Demo/`.
- **Tema och språk:** ljust tema är standard. Mörkt tema följer Alif-stilen. Appen finns på svenska och engelska.
- **Licensnyckel:** signerade nycklar (`UHM2-…`) som bara kan skapas med den privata nyckeln på laptopen: `java tools/UhmolahLicens.java skapa 30 2050`. Den privata nyckeln ligger aldrig i repot.
- **Manuell uppdatering (som i Alif):** appen söker bara när du trycker på knappen. Den laddar ner `Uhmolah.apk` från den senaste GitHub-releasen.

## Media och lagring

Varje samtal eller inspelning får ett eget serienummer, och alla filer sparas i en mapp med samma namn:

```
Download/Uhmolah/UHM-2026-000004/
  Avtal_UHM-2026-000004.docx
  Avtal_UHM-2026-000004.pdf
  Faktura_UHM-2026-000004.pdf
  UHM-2026-000004-R01.ogg          röst
  UHM-2026-000004-V01_bak.mp4      video, bakkamera
  UHM-2026-000004-V01_fram.mp4     video, framkamera (samma tagning)
  UHM-2026-000004-S01.png          skärmbild
```

**Dela hela ärendet:** öppna ärendet och tryck på *Dela hela ärendet*. Då skickas alla filer i mappen på en gång till WhatsApp, e-post (Thunderbird, K-9, Gmail), Snabbdelning eller Filer. Med *Kopiera till annan mapp* väljer du en mapp, t.ex. på SD-kort eller i Nextcloud, och där skapas en kopia av mappen `UHM-2026-000004`.

### Ljudformat (Inställningar › Media)

| Val | Inställning | Per minut | Per timme | Kommentar |
|---|---|---|---|---|
| **.ogg (Opus)**, standard | 32 kbit/s mono, 48 kHz | ca 0,24 MB | ca 14 MB | Bäst ljud för minst plats när det gäller tal. Samma format som röstmeddelanden i WhatsApp. Spelas i Android, WhatsApp, Thunderbird, VLC och moderna webbläsare. |
| .m4a (AAC) | 64 kbit/s mono, 44,1 kHz | ca 0,48 MB | ca 29 MB | Spelas överallt, även på äldre iPhone och Windows. Välj det om mottagaren inte kan spela .ogg. |

### Kamera (Inställningar › Media)

| Val | Resultat |
|---|---|
| **Båda**, standard | Fram- och bakkameran samtidigt, två videofiler från samma tagning (`-V01_bak.mp4` och `-V01_fram.mp4`). Ljudet ligger i bakkamerans fil. |
| Bak | Bara bakkameran, en fil. Halva lagringen. |
| Fram | Bara framkameran, en fil. Halva lagringen. |

Klarar telefonen inte två kameror samtidigt används bakkameran.

### Videokvalitet (Inställningar › Media)

Video sparas som .mp4 med H.264-bild och AAC-ljud, som spelas på alla telefoner, datorer och i WhatsApp.

| Val | Bithastighet | Per minut och kamera | Båda kamerorna |
|---|---|---|---|
| **Effektiv 1080p**, standard | ca 6 Mbit/s | ca 45 MB | ca 90 MB |
| Sparläge 720p | ca 2,5 Mbit/s | ca 19 MB | ca 38 MB |
| 480p | ca 1 Mbit/s | ca 7,5 MB | ca 15 MB |
| Bästa kvalitet 1080p | kamerans standard | ca 90–120 MB | ca 180–240 MB |

Storleken räknas från bithastigheten: 6 Mbit/s blir 0,75 MB per sekund, alltså ca 45 MB per minut. Effektiv 1080p ger skarp bild till ungefär halva storleken av kamerans standard. 480p tar minst plats; ansikten och miljö syns, men text och detaljer blir suddiga.

H.265 (HEVC) skulle ge ungefär samma bild på ännu mindre plats, men kamerabiblioteket som spelar in med båda kamerorna samtidigt kan i dag inte tvingas till H.265. Därför används H.264 med sänkt bithastighet.

## Bygga

Kräver Android Studio (eller JDK 17 och Android SDK 36).

```bash
./gradlew testDebugUnitTest assembleDebug
```


## LineageOS 23 på OnePlus 13R

Appen fungerar som vanlig app, men som **systemapp** kan den spela in mer:

| Källa | Vanlig app | Systemapp (modulen) |
|---|---|---|
| Telefonsamtal | Mikrofon (slå på högtalaren) | Båda parter direkt från samtalet |
| Media i mobilen | Mikrofon + internt ljud | Mikrofon + internt ljud |
| Appsamtal (WhatsApp, Zoom, Teams) | Mikrofon + internt ljud; den andra partens röst via mikrofonen | Mikrofon + internt ljud, om LineageOS släpper röstljudet till systemappar |
| Mikrofon | Mikrofon | Mikrofon |

För internt ljud och skärmbild måste du godkänna skärminspelning. Android frågar varje gång.

**Installera som systemapp:** kräver Magisk eller KernelSU på telefonen.
1. Ladda ner `Uhmolah-magisk.zip` från [Releases](https://github.com/menola8803/Uhmolah/releases/latest) och installera den som modul i Magisk eller KernelSU och starta om telefonen.
2. Under Inställningar › Systemläge ska det stå "Båda parter spelas in direkt".
3. Uppdateringar: installera den nya modulen, eller den nya APK:n ovanpå. APK:n måste vara signerad med samma nyckel.

## Begränsningar

- **Skärmbild och internt ljud:** Android frågar om lov för varje session.
- **Telefonnummer:** numret kräver behörigheten `READ_CALL_LOG`. Dolda nummer och appsamtal ger inget nummer.
- **Två kameror samtidigt:** fungerar om telefonen stöder det. Annars spelas bakkameran in.
- **IMEI:** den som ringer går inte att få fram.

## Struktur

```
app/src/main/java/se/snc/uhmolah/
  domain/     Billing, SerialNumber, LicenseKey, CaseRecord (testade)
  contract/   ContractText, DocxWriter, DocumentExporter, SignatureSeal
  storage/    CaseStorage (MediaStore), SerialStore
  service/    RecorderService, MixedAudioRecorder, VideoRecorder, FloatingWidgetService, CaptureActivity, CallAudio
  call/       CallStateReceiver
  update/     UpdateChecker
  ui/         tema, komponenter och skärmar (Compose)
design/       appikon
magisk/       modul som installerar Uhmolah som systemapp
```
