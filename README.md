# Uhmolah · عموله

Android-app för Scandinavian Nexum Consulting AB: starta timer, ta foto först, spela in samtal, media eller video, och få ett ifyllt SNC-avtal med arvodesuträkning, signatur och sigill.

Utvecklad av: Shakoor

![Appikon](design/ikon-forhandsvisning.png)

## Funktioner

- **Timer och serienummer:** varje ärende får ett serienummer, `UHM-ÅÅÅÅ-NNNNNN`. Filerna får nummer som bygger på det: `-S01` skärmbild, `-B01` bild, `-V01` video, `-R01` röst.
- **Källor:** mikrofon, media i mobilen, telefonsamtal, appsamtal (WhatsApp, Zoom, Teams) och video med fram- och bakkamera samtidigt.
- **Flytande widget:** dubbeltryck startar inspelningen och enkeltryck stoppar och slutför dokumentet. Widgeten går att dra.
- **Samtal in/ut:** appen frågar "Starta timer?". Telefonnumret läggs in direkt, och en skärmbild kan tas.
- **Avtal:** "SNC – Avtal om arvode" fylls i automatiskt med parter, telefon, start och stopp, SNC CEO-uppgifter, filnummer och uträkning.
- **Prisregel:** första minuten är informativ. Därefter kostar det 200 kr per minut, och varje påbörjad minut räknas som en hel minut. Exempel: 12 min 30 s blir 12 påbörjade minuter, alltså 2 400 kr.
- **Signatur och sigill:** ställs in under Inställningar. Ett dokument har bara en signatur och ett sigill. Sigillet är en PNG med transparens, och du kan ändra storlek, genomskinlighet och rotation.
- **Export och delning:** formaten är .docx, .odt, .pdf, .png, .jpg och .jpeg. Dokument kan markeras som färdiga eller ofärdiga (utkast) och delas via e-post, WhatsApp eller till en annan app eller mapp.
- **Lagring:** `Download/Uhmolah/Case-<serienummer>/`. Demo ligger i `Download/Demo/`.
- **Tema och språk:** ljust tema är standard. Mörkt tema följer Alif-stilen. Appen finns på svenska och engelska.
- **Licensnyckel:** formatet är `UHM-XXXX-XXXX-XXXX-2050`, och nyckeln gäller till och med 2050-12-31.
- **Manuell uppdatering (som i Alif):** appen söker bara när du trycker på knappen. Den laddar ner `Uhmolah.apk` från den senaste GitHub-releasen.

## Bygga

Kräver Android Studio (eller JDK 17 och Android SDK 35).

```bash
./gradlew testDebugUnitTest assembleDebug
```

### Signerad release (nyckeln gäller till 2050)

Signeringsnyckeln `uhmolah-release.jks` och lösenorden ligger **inte** i repot. På laptopen lägger du dem i `~/.gradle/gradle.properties`:

```properties
UHMOLAH_KEYSTORE_FILE=/sökväg/till/uhmolah-release.jks
UHMOLAH_KEYSTORE_PASSWORD=…
UHMOLAH_KEY_ALIAS=uhmolah
UHMOLAH_KEY_PASSWORD=…
```

```bash
./gradlew assembleRelease
```

### GitHub Actions

Lägg in de här fyra secrets under **Settings › Secrets and variables › Actions**:
`UHMOLAH_KEYSTORE_BASE64`, `UHMOLAH_KEYSTORE_PASSWORD`, `UHMOLAH_KEY_PASSWORD` och `UHMOLAH_KEY_ALIAS`.

- **Varje push till `main`:** bygger och testar appen och lägger `apk/Uhmolah.apk` och `apk/Uhmolah-v<version>.apk` i repot.
- **En tagg `v1.0.0`:** skapar en GitHub-release med båda APK:erna. Det är den som uppdateringsfunktionen i appen hämtar.
- **Utan secrets:** workflowet bygger en debug-APK.

## Begränsningar i Android

- **Samtalsljud:** Android släpper inte ljudet inifrån telefonsamtal eller VoIP-samtal (WhatsApp, Zoom, Teams) till andra appar. Appen spelar därför in via mikrofonen. Med högtalaren på hörs båda parter.
- **Skärmbild:** användaren måste godkänna skärminspelning. På nyare Android kommer frågan för varje session.
- **Telefonnummer:** numret kräver behörigheten `READ_CALL_LOG`, som Google Play granskar särskilt. Dolda nummer och appsamtal ger inget nummer.
- **Två kameror samtidigt:** fungerar bara på telefoner som stöder det. Annars spelas bakkameran in.
- **IMEI:** den som ringer går inte att få fram.

## Struktur

```
app/src/main/java/se/snc/uhmolah/
  domain/     Billing, SerialNumber, LicenseKey, CaseRecord (testade)
  contract/   ContractText, DocxWriter, DocumentExporter, SignatureSeal
  storage/    CaseStorage (MediaStore), SerialStore
  service/    RecorderService, VideoRecorder, FloatingWidgetService, CaptureActivity
  call/       CallStateReceiver
  update/     UpdateChecker
  ui/         tema, komponenter och skärmar (Compose)
design/       appikon
```
