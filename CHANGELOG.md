# Nytt i Uhmolah

Varje avsnitt visas i appen under Uppdateringar, på svenska eller engelska efter appens språk. Svenska först, sedan rubriken ### English och samma punkter på engelska. Manualen i appen (ManualScreen.kt) och README uppdateras i samma version som funktionen.

## 1.1.22
- Samtal: avtalet (en DOCX och en PDF) skapas direkt när timern startar och skrivs om när den stoppas med telefonnummer, start- och stopptid, datum, belopp och filer; namn, företag, org.nr m.m. kan ändras efteråt under Justera (avtalet skrivs om), och en DOCX som sparats om ger en ny PDF när ärendet öppnas
- Bokningar (dag, vecka, månad): avtalet skrivs nu också om när bokningen startar på starttiden (Started …, Stopped: pågår), precis som för samtal; det skapas redan när du bokar och skrivs om vid stopp och när du ändrar
- Fakturan (demofakturan i Download/Demo) har nu SNC:s underskriftsblock med signatur och sigill, som avtalet
- Samtal: bara ett dokument per ärende – avtalet Agreement_UHM-….docx och .pdf med belopp, moms, att betala och betalningsuppgifter. Ingen separat faktura skapas, knappen Faktura är borttagen, och fakturor från äldre versioner tas bort när ärendet öppnas

### English
- Calls: the agreement (one DOCX and one PDF) is created as soon as the timer starts and written again when it stops with phone number, start and stop time, date, amount and files; name, company, reg. no. etc. can be changed afterwards under Adjust (the agreement is written again), and a DOCX saved again gives a new PDF when the case is opened
- Bookings (day, week, month): the agreement is now also written again when the booking starts at its start time (Started …, Stopped: ongoing), just as for calls; it is already created when you book and written again at stop and when you edit
- The invoice (demo invoice in Download/Demo) now has SNC's signature block with signature and seal, like the agreement
- Calls: only one document per case – the agreement Agreement_UHM-….docx and .pdf with amount, VAT, total to pay and payment details. No separate invoice is created, the Invoice button is removed, and invoices from older versions are deleted when the case is opened

## 1.1.21
- Inga fler dubbletter av avtal ("Agreement_… (1).pdf"): ett dokument skrivs i taget, en fil som håller på att skrivas hittas och skrivs över i stället för att en ny skapas, och dubbletter som redan finns tas bort nästa gång avtalet skrivs (bokningar och samtal)

### English
- No more duplicate agreements ("Agreement_… (1).pdf"): one document is written at a time, a file that is being written is found and overwritten instead of a new one being created, and existing duplicates are deleted the next time the agreement is written (bookings and calls)

## 1.1.20
- Informationsmeddelandet (mp3/ogg) spelas direkt in i telefonsamtalet så att motparten hör det tydligt, inte bara i högtalaren; man hör det själv lågt i luren. Kräver modulen 1.1.20 (ny behörighet MODIFY_PHONE_STATE) och omstart
- Inställningar › Behörigheter: femte kontrollen visar om meddelandet kan spelas in i samtal
- WhatsApp och andra appsamtal: Android låter inte en app lägga ljud i en annan apps samtal; där används högtalaren som förut

### English
- The information message (mp3/ogg) is played directly into the phone call so the other party hears it clearly, not only on the speaker; you hear it quietly in the earpiece. Requires the 1.1.20 module (new permission MODIFY_PHONE_STATE) and a restart
- Settings › Permissions: a fifth check shows whether the message can be played into calls
- WhatsApp and other app calls: Android does not let one app put audio into another app's call; the speaker is used there as before

## 1.1.19
- Bokningar som skapades före 1.1.18 (med bekräftelse, rapport, faktura och anteckningar) får automatiskt ett enda avtal när de öppnas; de gamla dokumenten tas bort
- Bokningens avtal skrivs alltid på engelska, även demobokningarna (texterna i demon är nu på engelska); alla befintliga avtal skrivs om en gång
- Appens språk sparas även för bakgrunden (på sluttiden, i notisen, efter omstart)
- Texterna efter stopp säger att avtalet är uppdaterat med tid, belopp och filer

### English
- Bookings created before 1.1.18 (with confirmation, report, invoice and notes) automatically get one agreement when opened; the old documents are deleted
- The booking agreement is always written in English, also for the demo bookings (the demo texts are now in English); all existing agreements are written again once
- The app's language is also kept for the background (at the end time, in the notification, after a restart)
- The texts after stopping say that the agreement is updated with time, amount and files

## 1.1.18
- Bokningar: bara ett dokument per bokning – avtalet Agreement_BKG-….docx och .pdf – i stället för bekräftelse, rapport, faktura och anteckningar
- När bokningen stoppas (även på sluttiden för timmar, dagar, veckor och månader) skrivs avtalet om med tid, pauser, debiterade enheter, belopp, moms, att betala, förfallodag, betalningsuppgifter och alla filer med anteckningar
- Tidigare separata dokument för bokningen tas bort när avtalet skrivs
- Samma för timmar, dag, vecka och månad: ett avtal, en DOCX och en PDF
- DOCX styr: sparas avtalet (eller fakturan för samtal) om som DOCX, t.ex. ändrat i Word, görs PDF:en om från DOCX-filen när bokningen eller ärendet öppnas
- Skapa avtalet igen finns alltid i bokningen
- Valutan kan bytas i en bokning när som helst – bokad, igång, pausad eller klar, för dag, vecka och månad: beloppet räknas från tiden, avtalet sparas som DOCX och PDF:en uppdateras
- Bokning: kundens telefon, e-post och adress (står i avtalet)
- Demobokningarna är helt ifyllda: företag, org.nr, kontaktuppgifter, adress, projekt och uppdrag, utrustning, moms och anteckningar; avtalet visar exempel på bankuppgifter när SNC:s egna inte är ifyllda
- Tre demobokningar i stället för sex: en dag (SEK per timme), en vecka (EUR per timme) och en månad (USD per minut); de gamla demobokningarna och deras filer tas bort

### English
- Bookings: only one document per booking – the agreement Agreement_BKG-….docx and .pdf – instead of confirmation, report, invoice and notes
- When the booking stops (also at the end time for hours, days, weeks and months) the agreement is written again with time, pauses, charged units, amount, VAT, total to pay, due date, payment details and all files with notes
- Earlier separate documents for the booking are deleted when the agreement is written
- The same for hours, day, week and month: one agreement, one DOCX and one PDF
- DOCX leads: if the agreement (or the invoice for calls) is saved again as DOCX, e.g. edited in Word, the PDF is made again from the DOCX file when the booking or case is opened
- Create the agreement again is always available in the booking
- The currency of a booking can be changed at any time – booked, running, paused or done, for day, week and month: the amount is calculated from the time, the agreement is saved as DOCX and the PDF updated
- Booking: the client's phone, email and address (shown in the agreement)
- The demo bookings are fully filled in: company, reg. no., contact details, address, project and assignment, equipment, VAT and notes; the agreement shows example bank details when SNC's own are not filled in
- Three demo bookings instead of six: one day (SEK per hour), one week (EUR per hour) and one month (USD per minute); the old demo bookings and their files are deleted

## 1.1.17
- Dokument (PDF, DOCX, ODT) öppnas alltid i appens egen visare – avtal, faktura, bokningens dokument och filer i Alla filer – med scroll och zoom, Dela och Öppna i annan app
- Dokumentlistan: namnet på en rad och formatet (PDF/DOCX) som en egen bricka, ↗ delar
- Ärendet (Avtal klart): listan Alla filer och ✎ IBAN och bank finns nu här
- Spara: beskedet (✓ Sparat / ● Inte sparat) står ovanför Spara-knappen och visas också som ett kort meddelande nere på skärmen, så det syns utan att scrolla – i alla menyer, bokningar, dokument och delning
- Ljust tema: mörkare guld (bättre kontrast på vitt) för knappkanter, valda alternativ, av/på-knappar, kryssrutor, skjutreglage, fokuserade fält och ikoner
- Alla reglage syns tydligt i både ljust och mörkt tema: kryssrutor med guldram, skjutreglage med synligt spår, fältkanter och förloppsindikator
- Av/på-knapparna syns tydligt i båda lägena (guld när på, ljus knopp med guldkant när av) och har texten På/Av bredvid – t.ex. Skatt att avsätta, Hela dagen, samtalsfrågan och widgeten

### English
- Documents (PDF, DOCX, ODT) always open in the app's own viewer – agreement, invoice, booking documents and files in All files – with scroll and zoom, Share and Open in another app
- Document list: the name on one line and the format (PDF/DOCX) as its own badge, ↗ shares
- The case (Agreement ready): the All files list and ✎ IBAN and bank are now here
- Save: the message (✓ Saved / ● Not saved) is above the Save button and also shown as a short message at the bottom of the screen, so it is visible without scrolling – in all menus, bookings, documents and sharing
- Light theme: darker gold (better contrast on white) for button borders, selected choices, switches, checkboxes, sliders, focused fields and icons
- All controls are clearly visible in both light and dark theme: checkboxes with a gold frame, sliders with a visible track, field borders and the progress bar
- The on/off switches are clearly visible in both states (gold when on, light knob with a gold border when off) and show On/Off next to them – e.g. Tax to set aside, All day, the call question and the widget

## 1.1.16
- Bokning: ⏸ Pausa / ▶ Fortsätt och ■ Stoppa och avsluta ligger direkt under timern (förut låg stopp längst ner, svår att hitta)
- Pågående bokning i Arkivet och kalenderlistan: tiden och beloppet tickar, dubbeltryck på kortet stoppar timern manuellt
- Håll in på en bokning eller ett ärende (Arkivet, kalenderlistan) för att ta bort; fråga först, valfritt att även ta bort filerna
- Bokning: utrustning skrivs fritt i ett textfält (inga valknappar)
- Bokning: pris per timme eller per minut; varje påbörjad timme eller minut debiteras
- Valuta väljs under Inställningar › Debitering bland alla valutor med en sökruta överst (kod eller namn, träffarna visas direkt); alla belopp, avtal, fakturor, bokningar och CSV använder vald valuta
- Bokningens datum visas rätt för hela dagar och flera dagar
- Nya automatiska tester för bokningens debitering, fri utrustning och valuta
- Bokningskort: status i hörnet (○ bokad, ▶ igång, ⏸ pausad, ■ stoppad) för överblick; bokad tid startar automatiskt (före starttiden kan den bara tas bort), ett tryck pausar/fortsätter, dubbeltryck stoppar, håll in tar bort allt (fråga först), Öppna › öppnar
- Startad bokning: priset räknas upp på kortet (inkl. moms och pris × påbörjade enheter); Arkivet › Pågående visar antal igång/pausade och en löpande summa
- Paus i bokningen: pauser räknas och debiteras inte och står i rapporten
- Notis vid bokad starttid med ⏸ Pausa / ▶ Fortsätt och ■ Stoppa, även när appen är stängd
- Demobokningar från start (BKG-DEMO-01 … 06) bakåt i tiden: dag, timmar, hela dagen, vecka och månad i SEK, EUR, USD, AED, GBP och NOK, med dokument; kan skapas igen
- Varje bokning kan ha egen valuta
- Flera uppdrag samma dag och tid: Dag-vyn lägger dem bredvid varandra, hela dagar som rader överst och en fri kant (+) för att boka fler; Vecka visar alla med status och antal; Månad en prick per uppdrag i statusfärg
- Varje ärende behåller sin valuta: byter man valuta i Inställningar ändras inte gamla avtal och fakturor (äldre ärenden räknas som SEK)
- Efter omstart av telefonen läggs bokningarnas startlarm in igen och notisen för pågående uppdrag visas
- Belopp skrivs med valutans tre bokstäver efter summan (1 200 SEK, 45 EUR), på svenska och engelska
- Moms % ställs in under Inställningar › Debitering (standard 25 %); låses per ärende och bokning
- Skatt att avsätta % under Inställningar › Debitering, standard av; visas bara i appen, aldrig i dokumenten
- Moms per bokning (25, 12, 6, 0 % eller egen sats)
- ✎ IBAN och bank under varje dokument: fylls i efteråt, dokumenten skapas igen
- Bokningen stannar automatiskt på bokad sluttid (timmar, dagar, veckor och månader), även när appen är stängd; rapport och faktura skapas

### English
- Booking: ⏸ Pause / ▶ Resume and ■ Stop and finish are right below the timer (before, stop was at the bottom, hard to find)
- Ongoing booking in the Archive and the calendar list: time and amount tick, double-tap the card to stop the timer manually
- Press and hold a booking or a case (Archive, calendar list) to delete it; asked first, optionally also delete the files
- Booking: equipment is written freely in a text field (no choice buttons)
- Booking: price per hour or per minute; every commenced hour or minute is charged
- Currency is chosen under Settings › Billing among all currencies with a search box at the top (code or name, matches appear right away); all amounts, agreements, invoices, bookings and CSV use the chosen currency
- The booking date is shown correctly for all-day and multi-day bookings
- New automated tests for booking billing, free-text equipment and currency
- Booking cards: status in the corner (○ booked, ▶ running, ⏸ paused, ■ stopped) for an overview; the booked time starts automatically (before the start time it can only be deleted), one tap pauses/resumes, double-tap stops, press and hold deletes everything (asked first), Open › opens
- Started booking: the price counts up on the card (incl. VAT and price × commenced units); Archive › In progress shows how many are running/paused and a running total
- Pause in bookings: pauses are not counted or charged and are shown in the report
- Notification at the booked start time with ⏸ Pause / ▶ Resume and ■ Stop, even when the app is closed
- Demo bookings from the start (BKG-DEMO-01 … 06) back in time: day, hours, all day, week and month in SEK, EUR, USD, AED, GBP and NOK, with documents; can be created again
- Each booking can have its own currency
- Several assignments on the same day and time: the Day view places them side by side, all-day ones as rows at the top and a free edge (+) to book more; Week shows all with status and count; Month one dot per assignment in its status colour
- Each case keeps its currency: changing the currency in Settings does not change old agreements and invoices (older cases count as SEK)
- After the phone restarts, the bookings' start alarms are set again and the notification for ongoing assignments is shown
- Amounts are written with the currency's three letters after the sum (1 200 SEK, 45 EUR), in Swedish and English
- VAT % is set under Settings › Billing (default 25 %); locked per case and booking
- Tax to set aside % under Settings › Billing, off by default; shown only in the app, never in the documents
- VAT per booking (25, 12, 6, 0 % or your own rate)
- ✎ IBAN and bank below each document: filled in afterwards, the documents are created again
- The booking stops automatically at the booked end time (hours, days, weeks and months), even when the app is closed; report and invoice are created

## 1.1.15
- Alla knappar och rutor som står bredvid varandra är lika höga, även när en text bryts på två rader (Inställningar, Källa, val, Spara/Dela och övriga knapprader)
- Inställningar: alla rutor lika stora; Debitering visar 9 / 200 kr / eget; Dokument och mallar har en undertext

### English
- All buttons and tiles side by side have the same height, even when a text wraps onto two lines (Settings, Source, choices, Save/Share and other button rows)
- Settings: all tiles the same size; Billing shows 9 / 200 kr / own; Documents & templates has a subtitle

## 1.1.14

- Utgående samtal (telefon och WhatsApp): timern startar när motparten svarar, inte när du ringer upp; ringtiden debiteras inte. Ett uppringt samtal som inte besvaras tas bort. Kräver rotmodulen 1.1.14 (uppdatera modulen och starta om). Ger telefonen inget besked startar timern direkt som förut
- Avtalet, punkt 3.3: vid samtal startar timern när samtalet besvaras
- Bokningar: kalender med ny bokning (datum, tid, namn, företag och org.nr, plats, uppdrag, utrustning, timpris), bokningsbekräftelse, uppdraget med timer, foto, video, röst och anteckningar per fil, uppdragsrapport och faktura per påbörjad timme. Egen nummerserie BKG och egen mapp Download/Uhmolah/Booking/BKG-…/
- Kalendern: vyerna Dag, Vecka och Månad; tryck = 1 timme, håll in och dra från start till slut och släpp; dra över dagar för flera hela dagar; boka hela dagen, veckan eller månaden; filerna får bokningens nummer i namnet och listas i rapporten
- Kalendern sparas som CSV med eget nummer i egen mapp: Download/Uhmolah/Booking/CAL-ÅÅÅÅ-NNNNNN/CAL-…-Bookings.csv; inget skrivs över
- Bokningar debiteras per påbörjad timme
- Alla dokument sparas som både PDF och DOCX: faktura (samtal och bokning), bokningsbekräftelse, uppdragsrapport, anteckningar (nu Notes_BKG-….pdf/.docx i stället för .txt) och Redigera dokument (PDF och DOCX sparas alltid utöver valt format)
- Alla PDF och DOCX kan delas: ↗ Dela vid varje dokument i ärendet och bokningen, Dela · PDF + DOCX för alla, och i dokumentvisaren, Redigera dokument och standarddokumenten
- Alla filer kan delas en och en eller tillsammans: listan Alla filer (ärendet, bokningen, Dela) med ↗ per fil, kryssrutor, Dela valda och Dela alla
- Startsidan: Bokning ligger under Källa som fjärde ruta med kalenderikon (Röst, Video / Skärm, Bokning) och visar nästa bokning
- Arkivet visar bokningar och ärenden i flikarna Pågående och Avklarade; varje bokning med antal dokument
- Bokningens dokument följer språkvalet (svenska eller engelska)
- Bokningens dokument öppnas i appen: scrolla genom alla sidor, nyp för att zooma, dela eller öppna i annan app
- Taxa efter samtalet: 9 kr/min, 200 kr/min eller eget pris per minut som skrivs in manuellt (Överenskommet pris i avtal och faktura)

### English

- Outgoing calls (phone and WhatsApp): the timer starts when the other party answers, not when you dial; ringing time is not charged. A placed call that is not answered is removed. Requires root module 1.1.14 (update the module and reboot). If the phone gives no signal, the timer starts at once as before
- The agreement, section 3.3: for calls, the timer starts when the call is answered
- Bookings: calendar with new booking (date, time, name, company and reg. no., place, assignment, equipment, hourly rate), booking confirmation, the assignment with timer, photo, video, voice and a note per file, assignment report and invoice per commenced hour. Own number series BKG and own folder Download/Uhmolah/Booking/BKG-…/
- The calendar: Day, Week and Month views; tap = 1 hour, hold and drag from start to end and release; drag across days for several whole days; book the whole day, week or month; files get the booking number in their name and are listed in the report
- The calendar is saved as CSV with its own number in its own folder: Download/Uhmolah/Booking/CAL-YYYY-NNNNNN/CAL-…-Bookings.csv; nothing is overwritten
- Bookings are charged per commenced hour
- All documents are saved as both PDF and DOCX: invoice (calls and bookings), booking confirmation, assignment report, notes (now Notes_BKG-….pdf/.docx instead of .txt) and Edit document (PDF and DOCX are always saved in addition to the chosen format)
- All PDF and DOCX can be shared: ↗ Share next to each document in the case and the booking, Share · PDF + DOCX for all, and in the document viewer, Edit document and the default documents
- All files can be shared one by one or together: the All files list (case, booking, Share) with ↗ per file, checkboxes, Share selected and Share all
- Start page: Booking sits under Source as a fourth tile with a calendar icon (Voice, Video / Screen, Booking) and shows the next booking
- The archive shows bookings and cases in the tabs In progress and Completed; each booking with its number of documents
- The booking documents follow the language setting (Swedish or English)
- The booking documents open in the app: scroll through all pages, pinch to zoom, share or open in another app
- Rate after the call: SEK 9/min, SEK 200/min or your own price per minute entered manually (Agreed price in agreement and invoice)

## 1.1.13

- Informationsmeddelandets text kan ändras (✎ Text), sparas, ångras och återställas till originalet; ny standardtext ("Hi. … please end this conversation now …")
- Nytt inspelat standardmeddelande (39 s, manlig röst) med den nya texten, som .ogg och .mp3; originalfilerna i Download/Uhmolah/Default byts automatiskt
- Betalningsvillkor 14 dagar: i meddelandet ("payable within fourteen days"), avtalet (punkt 7.2) och fakturans förfallodatum
- Informationsmeddelandet kan spelas (▶) och stoppas (■) vid alla inspelningar, även manuell röst-, video- och skärminspelning
- Avtalet, punkt 3: Motparten informeras på direktiv av vd Claes Shakoor Sundman (inspelat meddelande eller muntligt), och ny punkt 3.4: den som fortsätter efter informationstiden godkänner villkoren, som i informationsmeddelandet

### English

- The information message text can be changed (✎ Text), saved, undone and restored to the original; new default text ("Hi. … please end this conversation now …")
- New recorded default message (39 s, male voice) with the new text, as .ogg and .mp3; the original files in Download/Uhmolah/Default are replaced automatically
- Payment terms 14 days: in the message ("payable within fourteen days"), the agreement (section 7.2) and the invoice due date
- The information message can be played (▶) and stopped (■) during every recording, including manual voice, video and screen recording
- The agreement, section 3: the Counterparty is informed by directive of the CEO Claes Shakoor Sundman (recorded message or orally), and new section 3.4: continuing after the information period means accepting the terms, as in the information message

## 1.1.12

- WhatsApp: telefonnumret hämtas säkrare från kontakterna (WhatsApp-kontot i kontakterna först, sedan namnet), även i Uppgifter; varning om behörigheten Kontakter saknas

### English

- WhatsApp: the phone number is fetched more reliably from the contacts (the WhatsApp account in the contacts first, then the name), also in Details; a warning if the Contacts permission is missing

## 1.1.11

- Samtalsmenyn kommer ihåg var du drog den och visas på samma ställe nästa samtal
- Samtalsmenyn visas också vid WhatsApp-samtal (inkommande och uppringda), med kontaktens namn
- Den flytande widgeten kommer ihåg var du flyttade den
- Samtalstyp i avtal och faktura: t.ex. Inkommande röstsamtal (mobilnätet) eller Utgående videosamtal (WhatsApp)
- WhatsApp: kanalen blir WhatsApp-samtal eller WhatsApp-videosamtal i avtal och faktura, och telefonnumret hämtas från kontakterna (ny behörighet Kontakter)
- Behörigheter: telefonen visas som OnePlus 13R och varningen om fel enhet försvinner på OnePlus 13R

### English

- The call menu remembers where you dragged it and appears in the same place on the next call
- The call menu is also shown on WhatsApp calls (incoming and placed), with the contact's name
- The floating widget remembers where you moved it
- Call type in the agreement and invoice: e.g. Incoming voice call (mobile network) or Outgoing video call (WhatsApp)
- WhatsApp: the channel becomes WhatsApp call or WhatsApp video call in the agreement and invoice, and the phone number is taken from the contacts (new permission Contacts)
- Permissions: the phone is shown as OnePlus 13R and the wrong-device warning disappears on OnePlus 13R

## 1.1.10

- WhatsApp utan frågan om skärmdelning: rotmodulen tillåter Uhmolah att spela in skärm och ljud direkt (uppdatera modulen och starta om). Ny kontroll under Behörigheter
- Förhandsvisningen av dokument: scrollen fastnar inte längre när man har zoomat; vid kanten scrollar sidan vidare, och ett litet oavsiktligt nyp återställs

### English

- WhatsApp without the screen sharing question: the root module lets Uhmolah record screen and audio at once (update the module and reboot). New check under Permissions
- Document preview: scrolling no longer gets stuck when zoomed; at the edge the page keeps scrolling, and a small accidental pinch is reset

## 1.1.9

- Samtalsmenyn är centrerad med lika marginal på båda sidor
- WhatsApp: samtal som man själv ringer upp, och besvarade inkommande samtal, känns igen säkrare (Androids samtalsnotis), så att ärendet sparas i arkivet i stället för att tas bort som obesvarat
- Behörigheter: kontrollen för modulens filer visar ✓ när Uhmolah är systemapp, och kortet visar modell och LineageOS-version
- LineageOS på OnePlus 13R känns igen (varningen om fel enhet försvinner)

### English

- The call menu is centred with equal margins on both sides
- WhatsApp: calls you place yourself, and answered incoming calls, are recognised more reliably (Android's call notification), so the case is saved in the archive instead of being removed as unanswered
- Permissions: the module files check shows ✓ when Uhmolah is a system app, and the card shows model and LineageOS version
- LineageOS on OnePlus 13R is recognised (the wrong-device warning disappears)

## 1.1.8

- Spola i ljudfiler: reglage med tid (nu / total) under varje ljudfil i Filer i ärendet; paus fortsätter där man var
- Behörigheter: kortet för samtalsljud (rotmodulens tre kontroller) visas överst i listan, och varje behörighet går att trycka på för att öppna telefonens inställning
- LineageOS på OnePlus 13R känns igen korrekt (varningen om fel enhet visas inte längre)
- Tyst inspelning upptäcks: varning efter 10 sekunder utan ljudnivå, och filen markeras Tyst inspelning

### English

- Seek in audio files: a slider with time (now / total) under each audio file in Files in the case; pause resumes where you were
- Permissions: the call audio card (the root module's three checks) is shown at the top of the list, and every permission can be tapped to open the phone setting
- LineageOS on OnePlus 13R is detected correctly (the wrong-device warning is no longer shown)
- Silent recording is detected: a warning after 10 seconds without sound level, and the file is marked Silent recording

## 1.1.7

- Hela texten för informationsmeddelandet visas i Inställningar, i en ruta som kan scrollas, med en scrollist på sidan (även på inspelningsskärmen)
- Spara-knapp i varje meny i Inställningar (Företagsuppgifter, Bankuppgifter, Debitering, Media, Utseende, Signatur och sigill) med bekräftelse att det har sparats, och en varning när ändringar inte är sparade
- Notiskanalerna i LineageOS Inställningar får namn på appens språk när språket byts
- Inställningar › Behörigheter visar tre kontroller för rotmodulen (filer i systemet, systemapp, behörighet) med råd, t.ex. att KernelSU-Next behöver en metamodul
- Samtalsmeny ovanpå telefonappen när du ringer upp eller det ringer: ● Starta timer, ▶ Info och ■ Stoppa, med ärendenummer och tid; kan flyttas och göras liten, försvinner när samtalet är slut
- Utgående samtal: notisen Starta timer ligger kvar under samtalet och öppnar appen med menyn (informationsmeddelande och stopp); inspelningsnotisen har knappen ▶ Informationsmeddelande och öppnar menyn
- Ljud vid telefonsamtal: flera ljudkällor provas, fel visas i stället för att ljudet uteblir tyst, och varning när rotmodulen saknas
- Filer i ärendet längst ner under avtalet: inspelningar och dokument, med tydlig markering när inspelning saknas
- Tomma bankfält (Bank, IBAN, BIC) visas inte längre som [BANK] i avtal och faktura
- Startsidan: Röstinspelning, Videoinspelning och Skärminspelning (tidigare Mikrofon, Video och Media i mobilen) med en ikon på varje knapp och en förklaring under
- Alla knappar har samma stil som Alif: mörk yta, tunn guldkant och guldtext; valt alternativ i guld med ett streck under, och tillbaka-knappen i en guldram
- Bekräftelse när en signatur, sigillbild, ett informationsmeddelande eller ett ärendes dokument har sparats

### English

- The full text of the information message is shown in Settings, in a box that can be scrolled, with a scrollbar on the side (also on the recording screen)
- Save button in every menu in Settings (Company details, Bank details, Billing, Media, Appearance, Signature and seal) with a confirmation that it has been saved, and a warning when changes are not saved
- The notification channels in LineageOS Settings get names in the app language when the language is changed
- Settings › Permissions shows three checks for the root module (files in the system, system app, permission) with advice, e.g. that KernelSU-Next needs a metamodule
- Call menu on top of the phone app when you dial or it rings: ● Start timer, ▶ Info and ■ Stop, with case number and time; can be moved and made small, disappears when the call ends
- Outgoing calls: the Start timer notification stays during the call and opens the app with the menu (information message and stop); the recording notification has a ▶ Information message button and opens the menu
- Audio on phone calls: several audio sources are tried, errors are shown instead of a silent missing recording, and a warning when the root module is missing
- Files in the case at the bottom of the agreement: recordings and documents, with a clear marker when a recording is missing
- Empty bank fields (Bank, IBAN, BIC) are no longer shown as [BANK] in the agreement and invoice
- Start page: Voice recording, Video recording and Screen recording (previously Microphone, Video and Media on phone) with an icon on each button and an explanation below
- All buttons share the Alif style: dark surface, thin gold border and gold text; the selected option in gold with a line underneath, and the back button in a gold frame
- Confirmation when a signature, seal image, information message or a case's documents have been saved

## 1.1.6

- Nytt i versionen visas på appens språk, svenska eller engelska
- Telefonnumret läggs in även när Android skickar det sent, och vid utgående samtal hämtas det ur samtalsloggen
- WhatsApp: kontaktens namn läggs in som motpart, eller numret om kontakten inte är sparad
- Informationsmeddelande på engelska enligt vd:ns direktiv: spela för hand på inspelningsskärmen eller automatiskt när samtalet besvaras, som .ogg eller .mp3; text och förklaring under Inställningar › Debitering
- Standardmeddelandet finns alltid; lägg till egna meddelanden med namn, språk, egen textruta och ljudfil (välj eller spela in)
- Följ appens språk: meddelandet på appens språk spelas, annars standardmeddelandet
- Alla meddelanden (ljudfil och text), även inspelade, sparas i Download/Uhmolah/Default/; originalfilerna finns alltid kvar och läggs tillbaka om de raderas eller ändras
- Manualen är uppdaterad med informationsmeddelandet

### English

- What's new is shown in the app language, Swedish or English
- The phone number is filled in even when Android sends it late, and for outgoing calls it is taken from the call log
- WhatsApp: the contact's name is filled in as the counterparty, or the number if the contact isn't saved
- Information message in English by directive of the CEO: play it by hand on the recording screen or automatically when the call is answered, as .ogg or .mp3; text and explanation under Settings › Billing
- The default message is always available; add your own messages with a name, language, own text box and audio file (choose or record)
- Follow the app language: the message in the app language is played, otherwise the default message
- All messages (audio file and text), including recorded ones, are saved in Download/Uhmolah/Default/; the original files always stay and are put back if deleted or changed
- The manual is updated with the information message

## 1.1.5

- Telefonsamtal: Starta timer visas när det ringer; timern och inspelningen startar när du svarar, och obesvarade samtal ger inget ärende
- WhatsApp: Starta inspelning visas när det ringer; skärm och ljud godkänns innan du svarar
- Röst, dubbelvideo och media startas i appen; samtal startas från samtalsnotisen
- Den flytande widgeten är av som standard och kan slås på under Inställningar › Media
- Zoom i avtal och faktura: nyp med två fingrar (upp till 5×), dra för att flytta, dubbeltryck för att zooma in eller ut

### English

- Phone calls: Start timer appears when it rings; the timer and recording start when you answer, and unanswered calls leave no case
- WhatsApp: Start recording appears when it rings; screen and audio are approved before you answer
- Voice, dual video and media are started in the app; calls are started from the call notification
- The floating widget is off by default and can be turned on under Settings › Media
- Zoom in agreement and invoice: pinch with two fingers (up to 5×), drag to move, double-tap to zoom in or out

## 1.1.4

- Arkiv och Inställningar på startsidan har samma knappstil som övriga knappar
- Texten under timern får plats i cirkeln
- Långa knapptexter, som Appsamtal · WA, Zoom, Teams, visas på två rader i stället för att klippas

### English

- Archive and Settings on the start screen have the same button style as the other buttons
- The text under the timer fits inside the circle
- Long button texts, such as App call · WA, Zoom, Teams, wrap onto two lines instead of being cut off

## 1.1.3

- Avtalet har bara SNC:s underskrift med signatur och sigill; fältet för motpartens underskrift är borttaget
- Filformaten (docx, odt, pdf, png, jpg, jpeg) står på en rad i knapparna, i två rader om tre

### English

- The agreement only has SNC's signature with signature and seal; the counterparty signature field is removed
- The file formats (docx, odt, pdf, png, jpg, jpeg) are shown on one line in the buttons, in two rows of three

## 1.1.2

- Granska: kanalen för en manuell röst- eller videoinspelning sätts automatiskt och visas utan val; för samtal väljer du mellan telefon, WhatsApp, Zoom och Teams
- Den flytande widgeten döljs medan Uhmolah är öppen, så att den inte täcker knappar

### English

- Review: the channel for a manual voice or video recording is set automatically and shown without choices; for calls you choose between phone, WhatsApp, Zoom and Teams
- The floating widget is hidden while Uhmolah is open, so it doesn't cover buttons

## 1.1.1

- Dubbelvideo: bakkameran stannar inte längre, så båda kamerorna kommer med i filmen
- Sökaren visar exakt samma bild som filmen: bakkameran överst, framkameran under och guldlinjen emellan
- Står en kamera still fortsätter filmen med den andra i stället för att frysa

### English

- Dual video: the back camera no longer stops, so both cameras are in the video
- The viewfinder shows exactly the same picture as the video: back camera on top, front camera below, gold line between
- If one camera stops, the video continues with the other instead of freezing

## 1.1.0

- Ärendemappen heter som serienumret, t.ex. Download/Uhmolah/UHM-2026-000004.
- Dela hela ärendet: alla filer i mappen till WhatsApp, e-post eller Snabbdelning, eller kopiera mappen till en annan mapp.
- Röst sparas som .ogg (Opus) som standard: ungefär en fjärdedel av storleken med lika bra tal. .m4a kan väljas.
- Dubbelvideo som i CamOne: fram- och bakkameran samtidigt i en film, med rätt proportioner
- Video: effektiv 1080p med H.265 som standard (ca 38 MB per minut med båda kamerorna), samt 720p, 480p och bästa kvalitet
- Kamera väljs under Inställningar › Media: båda samtidigt (standard), bak eller fram
- Kanalen (telefon, WhatsApp, Zoom, Teams, röst eller video) sparas automatiskt i avtalet.
- Licensnyckeln visas inte i Inställningar när den är giltig.
- Inställningar som meny med knappar: varje del öppnas för sig
- Manual i appen under Inställningar › Manual
- Tre signaturer att välja mellan; signering i helskärm med menyn på sidan
- Bankuppgifter med IBAN, BIC/SWIFT, bank, clearing och kontonummer i avtal och faktura
- Avtalet alltid på engelska (Agreement_UHM-…)
- Ljust och mörkt tema i alla skärmar, även signering
- Efter samtalet: granska, uppgifter, OK, avtal klart och justera
- Informationstiden räknas ned; inspelningen startar när den har gått
- Timern stoppas automatiskt när telefon- eller WhatsApp-samtalet avslutas
- Skärminspelning med ljud för appsamtal
- Fakturan på appens språk i avtalets stil; standardavtal och standardfaktura att öppna och redigera
- Informationstid (0–60 s, inställbar) innan inspelning och debitering startar; därefter debiteras varje påbörjad minut
- Taxa väljs efter samtalet: 9 kr/min (standard) eller 200 kr/min (kritiskt läge), exkl. moms
- Faktura skapas automatiskt för varje ärende, med 25 % moms
- Avtal och faktura öppnas direkt från Stoppad och slutförd
- Widgeten visar en inspelningsknapp, och under inspelning en stoppknapp med tiden
- Installationsguide vid första start: behörigheter, företagsuppgifter, licensnyckel, signatur och sigill
- Inställningar › Behörigheter visar status för varje behörighet
- Avtalet visar signaturen och sigillet på plats
- Motpartens namn, företag, org.nr, telefon och plats kan fyllas i under Avtal
- Platsen fylls i automatiskt när inspelningen startar
- Arkiv med alla ärenden, sparade även efter omstart
- Standardavtalet går att öppna, och demofiler skapas i Download/Demo
- Hämtade dokument (PDF, Word, ODT, bild) kan öppnas och få fält, signatur och sigill placerade; placeringen sparas
- Dela öppnar telefonens delningsmeny direkt

### English

- The case folder is named after the serial number, e.g. Download/Uhmolah/UHM-2026-000004
- Share the whole case: all files in the folder to WhatsApp, e-mail or Quick Share, or copy the folder to another folder
- Voice is saved as .ogg (Opus) by default: about a quarter of the size with equally good speech. .m4a can be chosen
- Dual video as in CamOne: front and back camera at once in one video, with correct proportions
- Video: efficient 1080p with H.265 by default (about 38 MB per minute with both cameras), plus 720p, 480p and best quality
- Camera is chosen under Settings › Media: both at once (default), back or front
- The channel (phone, WhatsApp, Zoom, Teams, voice or video) is saved automatically in the agreement
- The licence key is not shown in Settings when it is valid
- Settings as a menu with buttons: each section opens on its own
- Manual in the app under Settings › Manual
- Three signatures to choose from; signing in full screen with the menu on the side
- Bank details with IBAN, BIC/SWIFT, bank, clearing and account number in agreement and invoice
- The agreement is always in English (Agreement_UHM-…)
- Light and dark theme on all screens, including signing
- After the call: review, details, OK, agreement ready and adjust
- The information period counts down; recording starts when it has passed
- The timer stops automatically when the phone or WhatsApp call ends
- Screen recording with audio for app calls
- The invoice in the app language in the agreement's style; standard agreement and standard invoice to open and edit
- Information period (0–60 s, adjustable) before recording and billing start; after that every commenced minute is charged
- The rate is chosen after the call: SEK 9/min (standard) or SEK 200/min (critical situation), excl. VAT
- An invoice is created automatically for every case, with 25 % VAT
- Agreement and invoice open directly from Stopped and finished
- Setup guide on first start: permissions, company details, licence key, signature and seal
- Settings › Permissions shows the status of each permission
- Archive with all cases, kept after restart
- Downloaded documents (PDF, Word, ODT, image) can be opened and get fields, signature and seal placed
- Share opens the phone's share menu directly

## 1.0.3

- Ny signeringsyta i liggande läge, samma beprövade metod som i Sign
- Ångra och Gör om steg för steg, även Rensa kan ångras
- Mjuka penndrag i blått eller svart bläck
- Den sparade signaturen kan öppnas och ändras igen

### English

- New signing area in landscape, the same proven method as in Sign
- Undo and Redo step by step, Clear can also be undone
- Smooth pen strokes in blue or black ink
- The saved signature can be opened and changed again

## 1.0.2

- Knappen Bekräfta nyckel visar direkt om licensnyckeln är giltig
- Aktiv licens visas med giltighetsdatum

### English

- The Confirm key button shows immediately whether the licence key is valid
- Active licence is shown with its expiry date

## 1.0.1

- Säkrare licensnycklar som inte går att förfalska (UHM2-…)
- Licensnyckeln kan klistras in direkt
- Hem visar steg för steg hur den flytande widgeten slås på

### English

- Safer licence keys that cannot be forged (UHM2-…)
- The licence key can be pasted directly
- Home shows step by step how to turn on the floating widget

## 1.0.0

- Första versionen för LineageOS 23 på OnePlus 13R
- Timer med serienummer för varje ärende
- Inspelning från mikrofon och telefonens interna ljud
- Telefonsamtal med båda parter i systemläge
- Video med fram- och bakkamera samtidigt
- Flytande widget: dubbeltryck startar, enkeltryck stoppar och slutför avtalet
- SNC-avtal med uträkning: första minuten informativ, sedan 200 kr per påbörjad minut
- En signatur och ett sigill, inställbara under Inställningar
- Dela som .docx, .odt, .pdf, .png eller .jpg via e-post, WhatsApp eller annan app
- Ljust och mörkt tema, svenska och engelska, valbar appikon

### English

- First version for LineageOS 23 on the OnePlus 13R
- Timer with a serial number for every case
- Recording from the microphone and the phone's internal audio
- Phone calls with both parties in system mode
- Video with front and back camera at once
- Floating widget: double-tap starts, single tap stops and completes the agreement
- SNC agreement with calculation
- One signature and one seal, set in Settings
- Share as .docx, .odt, .pdf, .png or .jpg via e-mail, WhatsApp or another app
- Light and dark theme, Swedish and English, selectable app icon
