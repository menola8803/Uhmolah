# Uhmolah · عموله

Built for **LineageOS 23 (Android 16) and later on the OnePlus 13R** (codename giulia).

Android app: start a timer, take a photo first, record calls, media or video, and get a completed agreement with fee calculation, signature and seal.

Developed by: Shakoor

![App icon](design/ikon-forhandsvisning.png)

## Features

- **Timer and serial number:** every case gets a serial number, `UHM-YYYY-NNNNNN`. File names build on it: `-S01` screenshot, `-B01` photo, `-V01` video, `-R01` voice.
- **Recording methods on the start page (with icons):** voice recording (microphone), video recording (front and back camera in one film) and screen recording (picture and sound from the phone). Also phone calls, app calls (WhatsApp, Zoom, Teams; recorded as screen recording with audio, `-V01_skarm.mp4`) and video with the front and back camera at once.
- **Hang up = stop:** when a phone or WhatsApp call ends, the timer stops and the case is completed (WhatsApp needs notification access).
- **Calls are started before you answer:** when a phone or WhatsApp call rings, a notification with *Start timer* / *Start recording* appears on top of the call screen. The timer, information period and recording start when you answer; an unanswered call leaves no case. The phone number is filled in automatically.
- **Voice, dual video and media** are started in the app.
- **Bookings:** calendar, simple booking form (date, time, name, company and reg. no., place, assignment, equipment, hourly rate), booking confirmation, assignment timer with photo/video/voice and notes per file, assignment report and invoice per commenced hour; each booking in Download/Uhmolah/Booking/BKG-YYYY-NNNNNN/.
- **Call menu:** when you dial or a call rings, a small panel on top of the phone app offers Start timer, Info (the information message) and Stop, with the case number and time. It disappears when the call ends (requires Display over other apps).
- **Floating widget (off by default):** double-tap starts recording, a single tap stops. Turn it on under Settings › Media.
- **Information period:** the first 0–60 seconds (set in Settings, default 60) are free. During this time you tell the other party that the call is recorded. When the period ends, recording and billing start. When the other party hangs up, the timer stops automatically.
- **Information message:** a recorded message in English (male voice, 39 s), by directive of the CEO Claes Shakoor Sundman, that informs the other party about the recording and the fees. Play it by hand on the recording screen or automatically when a phone or WhatsApp call is answered; .ogg or .mp3. The default message is always available; your own messages can be added with a name, language, text and audio file (chosen or recorded), and by default the message in the app language is played. All messages are also saved in Download/Uhmolah/Default/. The speaker is turned on while it plays, since Android does not let apps play audio into a call.
- **Rate:** chosen after the call: **SEK 9 per minute** (standard), **SEK 200 per minute** (critical situation) or **your own price per minute** entered manually, excluding 25 % VAT. Every commenced minute after the information period is charged. Example: 12 min 30 s with 60 s information period = 12 minutes, which is SEK 108 + SEK 27 VAT = SEK 135 at the standard rate.
- **Channel:** phone call, WhatsApp, Zoom, Teams, or manual voice/video recording is set automatically and saved in the agreement.
- **Agreement and invoice:** created as .docx and .pdf with the parties, phone number, start and stop with date, place, channel, the files used with their sizes, and the calculation. The layout follows SNC's Interaction and Advisory Fee Agreement. The agreement is always in English, like the original document; the app itself can be set to Swedish or English.
- **Signature and seal:** three signatures can be saved; the one marked *In use* goes on the documents. Signing opens in landscape full screen with the menu in a narrow column on the side, so the rest of the screen is signing area (same drawing method as Sign, with undo and redo). A document has one signature and one seal, placed automatically. The seal is a transparent PNG with adjustable size, opacity and rotation.
- **Settings as a menu:** Licence key, Company details, Bank details, Billing (information period 0–60 s), Media, Signature and seal, Documents and templates, Permissions, Language and appearance, Update and Manual. Each button opens its own section, so there is no long scrolling. Every section with settings has a Save button; changes apply when you tap Save, a green confirmation shows that they were saved, and unsaved changes are marked.
- **Bank details:** account holder, bank, clearing and account number, IBAN (checked as you type), BIC/SWIFT and bankgiro. Saved in Settings and written into the agreement (section 7.4) and invoice. Saving rewrites the documents.
- **Manual in the app:** Settings › Manual, in Swedish or English.
- **Review and adjust:** after OK, the whole agreement can be scrolled page by page and adjusted: edit fields, change rate or channel, move the signature and seal, with undo and redo.
- **Export and sharing:** .docx, .odt, .pdf, .png, .jpg and .jpeg.
- **Theme and language:** light theme by default; the dark theme follows the Alif style; or follow the system. All screens, including signing, follow the theme (the signing area itself stays light like paper). The app is available in Swedish and English.
- **Licence key:** signed keys (`UHM2-…`) that can only be created with the private key on the laptop: `java tools/UhmolahLicens.java skapa 30 2050`. The private key is never in the repository.
- **Manual updates (as in Alif):** the app only checks when you press the button. It downloads `Uhmolah.apk` from the latest GitHub release and shows what is new in each version.

## Media and storage

Every call or recording gets its own serial number, and all files are saved in a folder with the same name:

```
Download/Uhmolah/UHM-2026-000004/
  Agreement_UHM-2026-000004.docx   agreement (always in English)
  Agreement_UHM-2026-000004.pdf
  Faktura_UHM-2026-000004.pdf      invoice in the app language (Invoice_… in English)
  UHM-2026-000004-R01.ogg          voice
  UHM-2026-000004-V01_dubbel.mp4   video, front and back camera in one video
  UHM-2026-000004-V01_skarm.mp4    screen recording with audio (app calls)
  UHM-2026-000004-S01.png          screenshot
```

**Share the whole case:** open the case and tap *Share whole case*. All files in the folder are sent at once to WhatsApp, e-mail (Thunderbird, K-9, Gmail), Quick Share or Files. With *Copy to another folder* you pick a folder, for example on an SD card or in Nextcloud, and a copy of the folder `UHM-2026-000004` is created there.

### Audio format (Settings › Media)

| Option | Setting | Per minute | Per hour | Notes |
|---|---|---|---|---|
| **.ogg (Opus)**, default | 32 kbit/s mono, 48 kHz | about 0.24 MB | about 14 MB | Best speech quality for the smallest size. Same format as WhatsApp voice messages. Plays in Android, WhatsApp, Thunderbird, VLC and modern browsers. |
| .m4a (AAC) | 64 kbit/s mono, 44.1 kHz | about 0.48 MB | about 29 MB | Plays everywhere, including older iPhones and Windows. Choose it if the recipient can't play .ogg. |

### Camera (Settings › Media)

| Option | Result |
|---|---|
| **Both**, default | Front and back camera at once in **one** video, `-V01_dubbel.mp4`, as in CamOne: the picture is split into two halves with a gold line between them. |
| Back | Back camera only: `-V01_bak.mp4`. |
| Front | Front camera only: `-V01_fram.mp4`. |

A video started manually in the app always uses both cameras and shows both live on the recording screen. The widget follows this setting.

Dual video uses the same proven method as CamOne. Both cameras run in 4:3, and each picture is scaled equally in width and height and cropped in the centre, so heads and faces keep their proportions. The video is portrait 3:4 (1080 × 1440). If the phone can't run two cameras at once, the back camera is recorded.

### Video quality (Settings › Media)

Video is saved as .mp4 with AAC audio. Dual video is encoded with H.265 (HEVC) when the phone has such an encoder, which the OnePlus 13R does, and otherwise with H.264. A single camera is recorded with H.264.

| Option | Both cameras (one video) | One camera |
|---|---|---|
| **Efficient 1080p**, default | H.265 about 5 Mbit/s, **about 38 MB/min** | about 6 Mbit/s, about 45 MB/min |
| Saver 720p | H.265 about 2 Mbit/s, about 15 MB/min | about 2.5 Mbit/s, about 19 MB/min |
| 480p | about 0.9 Mbit/s, about 7 MB/min | about 1 Mbit/s, about 7.5 MB/min |
| Best quality | H.264 about 14 Mbit/s, about 105 MB/min | camera default, about 90–120 MB/min |

Size follows from the bit rate: 5 Mbit/s is 0.625 MB per second, about 38 MB per minute. 480p takes the least space; faces and surroundings show, but text and detail get blurry.

H.265 plays on Android, iPhone, Mac and in VLC. On Windows 10 and 11, Microsoft's free HEVC extension or VLC may be needed. Choose *Best quality* (H.264) if the video must play everywhere without extensions.

## Building

Requires Android Studio (or JDK 17 and Android SDK 36).

```bash
./gradlew testDebugUnitTest assembleDebug
```

## LineageOS 23 on the OnePlus 13R

The app works as a normal app, but as a **system app** it can record more:

| Source | Normal app | System app (root module) |
|---|---|---|
| Phone call | Microphone (turn on the speaker) | Both parties digitally from the call |
| WhatsApp call | Usually silent: Android blocks other apps while WhatsApp uses the microphone | Other party digitally from WhatsApp's audio; your voice from the microphone |
| Screen recording | Microphone + internal audio | Microphone + internal audio |
| Zoom, Teams | Record with Zoom's or Teams' own recording | Same |
| Microphone | Microphone | Microphone |

Android asks for permission to capture internal audio and screenshots each time.

**Install as a system app (no flashing):** requires a rooted phone with KernelSU-Next, KernelSU or Magisk.
1. Install or update `Uhmolah.apk` as usual.
2. Download `Uhmolah-magisk.zip` from [Releases](https://github.com/menola8803/Uhmolah/releases/latest).
3. In KernelSU-Next: Modules › Install › choose the zip file. Reboot the phone.
4. In Uhmolah, Settings › Permissions should show that call audio from both parties is allowed.
5. Updates from inside the app keep the system permission, because they are signed with the same key.

## Limitations

- **Screenshots and internal audio:** Android asks for permission for each session.
- **Phone number:** requires the `READ_CALL_LOG` permission. Hidden numbers and app calls give no number.
- **Two cameras at once:** works if the phone supports it. Otherwise the back camera is recorded.
- **IMEI:** the caller's IMEI cannot be obtained.

## Structure

```
app/src/main/java/se/snc/uhmolah/
  domain/     Billing, SerialNumber, LicenseKey, CaseRecord (tested)
  contract/   ContractText, ContractLayout, DocxWriter, DocumentExporter, Invoice, SignatureSeal
  storage/    CaseStorage (MediaStore), SerialStore, CaseArchive
  service/    RecorderService, MixedAudioRecorder, VideoRecorder, FloatingWidgetService, CaptureActivity, CallAudio
  service/dual/  dual video from CamOne (OpenGL renderer and encoder)
  call/       CallStateReceiver
  update/     UpdateChecker
  ui/         theme, components and screens (Compose)
design/       app icon
magisk/       module that installs Uhmolah as a system app (Magisk, KernelSU, KernelSU-Next)
```
