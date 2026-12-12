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
- **Lagring:** `Download/Uhmolah/Case-<serienummer>/`. Demo ligger i `Download/Demo/`.
- **Tema och språk:** ljust tema är standard. Mörkt tema följer Alif-stilen. Appen finns på svenska och engelska.
- **Licensnyckel:** signerade nycklar (`UHM2-…`) som bara kan skapas med den privata nyckeln på laptopen: `java tools/UhmolahLicens.java skapa 30 2050`. Den privata nyckeln ligger aldrig i repot.
- **Manuell uppdatering (som i Alif):** appen söker bara när du trycker på knappen. Den laddar ner `Uhmolah.apk` från den senaste GitHub-releasen.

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
