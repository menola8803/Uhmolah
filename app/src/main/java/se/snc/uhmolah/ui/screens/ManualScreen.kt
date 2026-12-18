package se.snc.uhmolah.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import se.snc.uhmolah.AppSettings
import se.snc.uhmolah.R
import se.snc.uhmolah.ui.Header
import se.snc.uhmolah.ui.UhmCard
import se.snc.uhmolah.ui.theme.LocalUhm

/** Manualen i appen (Inställningar › Manual), på appens språk. Samma innehåll som README på GitHub. */
@Composable
fun ManualScreen(onBack: () -> Unit) {
    val c = LocalUhm.current
    val ctx = LocalContext.current
    val en = remember { AppSettings(ctx).language == "en" }
    val chapters = if (en) Manual.EN else Manual.SV
    var open by remember { mutableStateOf<Int?>(0) }
    Column(
        Modifier.fillMaxSize().background(c.ground).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Header(stringResource(R.string.manual), crumb = stringResource(R.string.settings), onBack = onBack)
        chapters.forEachIndexed { i, ch ->
            UhmCard(Modifier.clickable { open = if (open == i) null else i }, highlight = open == i) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(ch.first, color = c.ink, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Text(if (open == i) "–" else "+", color = c.accentInk, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                }
                if (open == i) ch.second.forEach { p ->
                    Text(p, color = if (p.startsWith("•")) c.ink else c.mute, fontSize = 14.sp, lineHeight = 20.sp,
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
                }
            }
        }
        Text(stringResource(R.string.developed_by), color = c.mute, fontSize = 12.sp, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
    }
}

/** Kapitel: rubrik och stycken. Stycken som börjar med • visas som punkter. */
object Manual {
    val SV: List<Pair<String, List<String>>> = listOf(
        "Kom igång" to listOf(
            "Vid första start går installationsguiden igenom behörigheter, företagsuppgifter, licensnyckel och signatur med sigill.",
            "• Licensnyckel: klistra in en signerad nyckel (UHM2-…) under Inställningar › Licensnyckel och tryck Bekräfta nyckel.",
            "• Widgeten: tillåt visning över andra appar. Är valet gråmarkerat: Appinfo › ⋮ › Tillåt begränsade inställningar.",
            "• Spara: varje meny i Inställningar (Företagsuppgifter, Bankuppgifter, Debitering, Media, Utseende, Signatur och sigill) har en Spara-knapp längst ner. Ändringar gäller först när du trycker Spara; då visas en grön bekräftelse (✓ … har sparats). Har något ändrats utan att sparas visas ● Ändringarna är inte sparade.",
        ),
        "Starta och stoppa" to listOf(
            "Välj källa på startsidan och tryck Starta timer, eller dubbeltryck på den flytande widgeten. Ett enkeltryck på widgeten stoppar och slutför.",
            "• Telefonsamtal: när det ringer visas notisen Starta timer ovanpå samtalsskärmen. Tryck innan du svarar; timern, informationstiden och inspelningen startar när du svarar. Besvaras samtalet inte tas ärendet bort. Lägger någon på stoppas timern.",
            "• WhatsApp: när det ringer visas Starta inspelning (notisåtkomst under Behörigheter). Godkänn skärm och ljud medan det ringer; inspelningen, …-V01_skarm.mp4, startar när du svarar. Zoom och Teams väljs som kanal efter samtalet.",
            "• Samtalstyp: avtalet (punkt 11) har raden Samtalstyp, t.ex. Inkommande röstsamtal (mobilnätet), Utgående röstsamtal (WhatsApp) eller Inkommande videosamtal (WhatsApp).",
            "• WhatsApp i avtalet: kanalen blir WhatsApp-samtal eller WhatsApp-videosamtal. WhatsApp visar bara kontaktens namn; numret hämtas från telefonens kontakter med samma namn (behörigheten Kontakter). Är kontakten inte sparad visar WhatsApp numret, och det används direkt.",
            "• WhatsApp, skärmdelning: Android frågar Vill du dela skärmen med Uhmolah? Välj Dela hela skärmen (eller Dela en app › WhatsApp) och tryck Dela skärmen. Med rotmodulen 1.1.10 eller senare kommer frågan inte alls: inspelningen startar direkt (kontrollen Skärminspelning utan fråga under Behörigheter). Annars: tryck inte Sluta dela under samtalet; då stoppas filmen. Med rotmodulen spelas båda parters röster in i filmen. Ringer du själv upp startar ärendet direkt; ett inkommande samtal startar när du svarar.",
            "• Startsidan har tre inspelningssätt med ikon: 🎙 Röstinspelning (mikrofonen), 🎥 Videoinspelning (fram- och bakkameran i en film) och 📱 Skärminspelning (det som visas och hörs i mobilen, t.ex. ett videosamtal eller en video som spelas upp). Under knapparna förklaras det valda sättet.",
            "• Den flytande widgeten är av som standard och kan slås på under Inställningar › Media. Den ligger kvar där du senast flyttade den.",
            "• Samtalsmenyn: vid telefon- och WhatsApp-samtal, när du ringer upp eller när det ringer, visas en liten panel ovanpå telefonappen med ● Starta timer, ▶ Info (informationsmeddelandet) och ■ Stoppa. Panelen visar ärendenumret och tiden, kan dras uppåt eller nedåt (läget sparas till nästa samtal), göras liten med – och försvinner när samtalet är slut. Slås på eller av med Samtalsmeny vid samtal under Inställningar › Media; behörigheten Visa över andra appar krävs. Knappsatsen innan du ringer kan appen inte ändra.",
            "• Utgående samtal (telefon och WhatsApp): starta timern när du ringer upp. Den räknar först när motparten svarar; ringtiden debiteras inte, och ett samtal som inte besvaras tas bort. Kräver rotmodulen 1.1.14 eller senare.",
            "• Utgående samtal: när du ringer upp visas också notisen Starta timer under hela samtalet. Trycker du öppnas appen med menyn (▶ Spela informationsmeddelandet och Stoppa); gå tillbaka till samtalet med bakåt. Menyn nås också genom att trycka på inspelningsnotisen, som har knapparna ▶ Informationsmeddelande och Stoppa.",
            "• Ljud vid telefonsamtal: utan rotmodulen ger Android ofta bara tystnad från mikrofonen under samtalet; appen varnar då. Kan ljudet inte starta alls fortsätter ärendet utan ljudfil och felet visas.",
            "• Avtalet visar längst ner Filer i ärendet: inspelningar (▶ spela upp, ❚❚ pausa, dra i reglaget för att spola) och dokument (▤ öppna). Saknas inspelning visas det tydligt.",
            "• Tyst inspelning: appen mäter ljudnivån. Är den noll i 10 sekunder kommer en varning direkt, och filen markeras Tyst inspelning. Vid telefonsamtal betyder det oftast att rotmodulen inte är aktiv.",
            "• Video: vid manuell start används alltid båda kamerorna, och båda syns live på skärmen.",
            "• Skärmbild: kan tas under samtalet och sparas med serienumret.",
        ),
        "Informationstid och debitering" to listOf(
            "De första sekunderna (0–60, ställs in under Inställningar › Debitering) är informationstid och kostar inget. Då informerar du motparten om att samtalet spelas in.",
            "När informationstiden har gått startar inspelning och debitering. Varje påbörjad minut därefter debiteras.",
            "• Belopp skrivs alltid med valutans tre bokstäver efter summan, t.ex. 1 200 SEK eller 45 EUR.",
            "• Moms: ställ in procent under Inställningar › Debitering › Moms (standard 25 %; snabbval 25, 12, 6, 0). Varje nytt ärende och ny bokning behåller momssatsen den skapades med.",
            "• Skatt att avsätta: slå på under Inställningar › Debitering och ange procent (standard av). Den visas bara i appen – efter samtalet, i ärendet och i bokningen – och aldrig i avtal, fakturor eller andra dokument.",
            "• Valuta: välj under Inställningar › Debitering › Valuta bland alla valutor: skriv i sökrutan (kod, namn eller land, t.ex. EUR, dollar, dirham) så visas träffarna direkt; utan sökning visas de vanligaste, och Visa alla visar hela listan. Alla belopp, avtal, fakturor och bokningar använder vald valuta; standard är SEK.",
            "• Standard: 9 kr per minut. Kritiskt läge: 200 kr per minut. Eget pris: skriv in valfritt antal kr per minut (Överenskommet pris i dokumenten; senaste priset föreslås nästa gång). Taxan väljs efter samtalet och kan ändras under Justera avtalet.",
            "• Moms 25 % läggs på. Exempel: 12 min 30 s med 60 s informationstid = 12 minuter = 108 kr + 27 kr moms = 135 kr.",
        ),
        "Bokningar" to listOf(
            "• Startsidan › Källa › Bokning (rutan med kalenderikonen bredvid Skärminspelning, visar nästa bokning) öppnar kalendern med vyerna Dag, Vecka och Månad. ‹ › bläddrar.",
            "• Flera uppdrag samma dag går bra, även på samma tid: i Dag-vyn läggs överlappande uppdrag bredvid varandra, hela dagar visas som rader överst, och högerkanten (+) är alltid fri för att boka ännu ett. Vecka visar alla uppdrag per dag med status (○ ▶ ⏸ ■) och antal; Månad visar en prick per uppdrag (grön igång, guld bokad/pausad, grå klar).",
            "• Dag: tryck en gång på en tid = en bokning på 1 timme därifrån. Håll in på starttiden, dra fingret till sluttiden och släpp = bokning för den tiden (15 minuter per steg). Boka hela dagen finns under tidslinjen.",
            "• Vecka och Månad: tryck på en dag = dagens vy. Håll in på startdagen, dra till slutdagen och släpp = bokning för hela dagarna. Boka hela veckan / hela månaden finns under kalendern.",
            "• Spara kalendern som CSV: alla bokningar sparas i en fil med eget nummer i egen mapp, t.ex. Download/Uhmolah/Booking/CAL-2026-000001/CAL-2026-000001-Bookings.csv (öppnas i Excel eller Google Kalkylark). Varje export får nytt nummer, så inget skrivs över. Filen kan delas direkt.",
            "• Moms per bokning: välj 25, 12, 6 eller 0 % eller skriv in en egen sats i bokningen (standard: momsen i Inställningar).",
            "• IBAN och bank i efterhand: tryck ✎ IBAN och bank under ett dokument (i bokningen eller ärendet), fyll i och spara – dokumenten skapas igen med uppgifterna.",
            "• + Ny bokning: datum och tid (från–till), namn, företag och org.nr, plats, uppdrag, utrustning (skrivs fritt, t.ex. mobil, kamera, dator) och pris per timme eller per minut. Bara datum, tid och namn krävs.",
            "• Spara bokning: bokningen får ett eget nummer, BKG-ÅÅÅÅ-NNNNNN, och en egen mapp Download/Uhmolah/Booking/BKG-…/ med ett avtal (Agreement_BKG-….docx och .pdf) med bokad tid, pris och villkor.",
            "• Samma avtal skrivs om när bokningen startar (starttid, Stopped: pågår), när den stoppas (start, stopp, datum, belopp, filer) och när du ändrar namn, företag, kontakt m.m. Sparar du om DOCX-filen görs PDF:en om när bokningen öppnas.",
            "• Språk: bokningens avtal skrivs alltid på engelska, oavsett språket under Inställningar › Språk, svenska eller engelska.",
            "• Arkiv: varje bokning finns i Arkivet med sina dokument. Fliken Pågående visar bokade och pågående bokningar och ofärdiga ärenden; fliken Avklarade visar klara bokningar och färdiga ärenden. Tryck på en bokning för att öppna den.",
            "• Vid starttiden kommer en notis (▶ uppdraget har startat) med knapparna ⏸ Pausa / ▶ Fortsätt och ■ Stoppa, även om appen är stängd. Notisen finns kvar så länge uppdraget pågår och visar tiden.",
            "• Tre demobokningar finns från start, bakåt i tiden så att de aldrig krockar med nya: en dag (BKG-DEMO-01, SEK per timme), en vecka (BKG-DEMO-02, EUR per timme) och en månad (BKG-DEMO-03, USD per minut), var och en med sitt avtal. Skapa demobokningarna igen finns längst ner i kalendern. Varje bokning kan ha egen valuta: välj den i bokningen, eller tryck Byt valuta i en bokning när som helst (även igång eller klar) – beloppet räknas från tiden, avtalet sparas som DOCX och PDF:en uppdateras. Beloppen växlas inte om, siffrorna står i den nya valutan.",
            "• Uppdraget startar automatiskt på bokad tid (hela dagar: 00:00) och stannar automatiskt på bokad sluttid (hela dagar: 23:59 sista dagen) – för timmar, dagar, veckor och månader – även om appen är stängd; då skapas rapport, faktura och anteckningar. Kortet visar när den stannar. före starttiden kan bokningen inte startas, bara ändras eller tas bort. Under timern finns ⏸ Pausa / ▶ Fortsätt och ■ Stoppa och avsluta; pauser räknas och debiteras inte. Varje påbörjad timme eller minut debiteras. Foto, Video och Röst sparas i mappen med bokningens nummer (…-F01.jpg, …-V01.mp4, …-R01.ogg). Skriv en anteckning för varje fil och allmänna anteckningar.",
            "• Bokningskorten (kalenderlistan och Arkivet) visar status i hörnet: ○ bokad, ▶ igång, ⏸ pausad, ■ stoppad – så ser du direkt vilka uppdrag som är igång. Ett tryck på kortet pausar eller fortsätter timern när den är igång (en bokning som inte har börjat går bara att ta bort); dubbeltryck stoppar (rapport och faktura skapas); håll in tar bort bokningen och dess filer (du får en fråga först). Öppna › öppnar bokningen. När bokningen är startad räknas tiden och priset upp på kortet (inkl. moms, och pris × påbörjade enheter), och under Pågående i Arkivet visas hur många som är igång eller pausade med en löpande summa.",
            "• ■ Stoppa och avsluta (eller på bokad sluttid): avtalet skrivs om med starttid, stopptid, pauser, arbetad tid, debiterade timmar eller minuter, belopp, moms, att betala, förfallodag, betalningsuppgifter och alla filer (foto, video, röst) med anteckningar.",
            "• Bara ett dokument per bokning: avtalet, som DOCX och PDF, alltid på engelska. Det öppnas i appen, kan delas och skapas igen; ✎ IBAN och bank fyller i betalningsuppgifterna. Samma för timmar, dag, vecka och månad. DOCX styr: ändrar och sparar du DOCX-filen (t.ex. i Word) görs PDF:en om från den nästa gång bokningen öppnas. Skapa avtalet igen skriver om båda från bokningens uppgifter.",
            "• Alla PDF- och DOCX-dokument kan delas: ↗ Dela bredvid varje dokument (ärendet och bokningen), Dela · PDF + DOCX för alla på en gång, Dela i dokumentvisaren, i Redigera dokument (valt format plus PDF och DOCX) och för standardavtalet och standardfakturan.",
            "• Alla filer kan delas, en och en eller alla tillsammans: listan Alla filer finns i ärendet, i bokningen och under Dela. Tryck ↗ för en fil, kryssa i flera och tryck Dela valda, eller tryck Dela alla. Markera alla kryssar i hela listan. Tryck på ett filnamn för att öppna filen.",
            "• Dokumenten öppnas i appen: tryck på ett dokument (PDF eller DOCX) under Dokument, i ärendet eller i Alla filer. Scrolla med ett finger genom alla sidor, nyp för att zooma och dubbeltryck för 2,5×. Dela och Öppna i annan app finns under dokumentet.",
            "• Dela bokningen skickar alla filer i mappen. Bokningarna finns bara i Uhmolah, inte i telefonens kalender.",
        ),
        "Informationsmeddelande" to listOf(
            "Ett inspelat meddelande på engelska (manlig röst, 39 s) som berättar för motparten, enligt vd Claes Shakoor Sundmans direktiv, att samtalet spelas in, vilka avgifter som gäller och att avtal och faktura skickas.",
            "• För hand: tryck ▶ Spela informationsmeddelandet på inspelningsskärmen, vid samtal och även vid manuell röst-, video- och skärminspelning (t.ex. ett möte). Tryck ■ Stoppa meddelandet för att avbryta. Meddelandet spelas i högtalaren och kommer med i inspelningen.",
            "• Automatiskt: slå på Spela automatiskt vid samtal under Inställningar › Debitering. Meddelandet startar när ett telefon- eller WhatsApp-samtal besvaras.",
            "• Format: .ogg (Opus, standard) eller .mp3 för det inbyggda engelska meddelandet. Hela texten visas under Inställningar › Debitering, där du också kan provlyssna.",
            "• Standardmeddelandet (engelska) finns alltid och kan inte tas bort. Ljudet är låst, men texten kan ändras: tryck ✎ Text, skriv, och tryck Spara. Ångra tar tillbaka den sparade texten, Avbryt stänger utan att spara och Återställ original ger tillbaka standardtexten. Originaltexten finns alltid kvar i Info_Default_en.txt. Egna meddelanden ändras på samma sätt.",
            "• + Lägg till meddelande: skriv namn, välj språk (svenska, engelska eller annat), skriv texten i en egen textruta och välj en ljudfil från telefonen eller spela in med mikrofonen. Tryck Spara. Egna meddelanden kan ändras och tas bort.",
            "• Följ appens språk (på som standard): meddelandet på appens språk spelas; finns inget på det språket spelas standardmeddelandet. Stäng av för att välja själv med Använd.",
            "• Texten för det meddelande som spelas visas också på inspelningsskärmen, så att den kan läsas upp.",
            "• Mappen Download/Uhmolah/Default/ innehåller alla meddelanden: standardmeddelandet (Info_Default_en .ogg, .mp3 och .txt) och dina egna, både valda och inspelade (t.ex. Info_Svenska_sv.ogg och .txt). Tas ett eget meddelande bort försvinner också dess filer där.",
            "• Originalfilerna (Info_Default_en .ogg, .mp3 och .txt) finns alltid i Default-mappen. Raderas eller ändras de läggs originalen tillbaka när appen öppnas, när inställningarna visas och innan meddelandet spelas.",
            "• Telefonsamtal: meddelandet spelas direkt in i samtalet, så motparten hör det tydligt, och lågt i luren för dig (kräver rotmodulen 1.1.20 eller senare; se femte kontrollen under Inställningar › Behörigheter). WhatsApp och andra appsamtal: Android låter inte en app lägga ljud i en annan apps samtal, så där slås högtalaren på medan meddelandet spelas (kan stängas av) och återställs sedan; samtalets ekosläckning kan dämpa det.",
        ),
        "Efter samtalet" to listOf(
            "• Granska: spela upp ljud eller video, kontrollera kanalen och välj 9 kr, 200 kr eller eget pris per minut.",
            "• Uppgifter: fyll i org.nr eller personnummer, namn och efternamn samt platsen personen ringer från. Serienummer, telefon, start och stopp fylls i automatiskt.",
            "• OK: avtalet sparas som .docx och .pdf med signatur och sigill. Avtalet är det enda dokumentet: det har belopp, moms, att betala och betalningsuppgifter, så ingen separat faktura skapas.",
            "• Avtal klart: scrolla genom sidorna. Justera ändrar fält, taxa och kanal, och flyttar signatur och sigill. Klar skriver om dokumenten.",
        ),
        "Avtalet" to listOf(
            "Avtalet är alltid på engelska, i samma tema och struktur som SNC:s Interaction and Advisory Fee Agreement.",
            "• Innehåll: parter, avgifter, informationstid, betalningsuppgifter (punkt 7.4), registrerad interaktion med kanal, tider, plats, belopp och använda filer med storlek, samt underskrifter.",
            "• Avtalet skapas direkt när timern startar (ärendenummer, kanal, datum, starttid) och skrivs om när timern stoppas med telefonnummer, start- och stopptid, datum, belopp och filer. Under Justera ändrar du namn, företag, org.nr, plats m.m. – avtalet skrivs om. Ändrar och sparar du DOCX-filen själv görs PDF:en om när ärendet öppnas.",
            "• Fil: Agreement_UHM-….docx och .pdf (engelska) i ärendets mapp – ett dokument med uppdrag, tid, belopp, moms, att betala och betalningsuppgifter. Fakturor från äldre versioner tas bort när ärendet öppnas.",
        ),
        "Mappar och delning" to listOf(
            "Varje ärende sparas i Download/Uhmolah/UHM-ÅÅÅÅ-NNNNNN/ med avtalet, ljud, video och skärmbilder.",
            "• Filnamn: -R01 röst, -V01_dubbel video med båda kamerorna, -V01_bak / -V01_fram en kamera, -V01_skarm skärminspelning med ljud, -S01 skärmbild, -B01 foto.",
            "• Dela hela ärendet: alla filer på en gång till WhatsApp, e-post (Thunderbird, K-9, Gmail), Snabbdelning eller Filer.",
            "• Kopiera till annan mapp: välj en mapp, t.ex. SD-kort eller Nextcloud.",
        ),
        "Media: ljud" to listOf(
            "• .ogg (Opus), standard: 32 kbit/s mono, ca 0,24 MB per minut. Bäst tal för minst plats. Spelas i Android, WhatsApp, Thunderbird och VLC.",
            "• .m4a (AAC): 64 kbit/s mono, ca 0,48 MB per minut. Spelas överallt, även på äldre iPhone och Windows.",
        ),
        "Media: kamera och video" to listOf(
            "• Båda (standard): fram- och bakkameran i en film, delad med en guldlinje, som i CamOne. Bilden skalas lika i båda led så huvuden får rätt proportioner.",
            "• Bak eller Fram: en film från den kameran. Gäller widgeten; manuell start i appen använder alltid båda.",
            "• Effektiv 1080p (standard): båda kamerorna med H.265 ca 5 Mbit/s, ca 38 MB per minut.",
            "• Sparläge 720p: ca 15 MB per minut. 480p: ca 7 MB per minut, text blir suddig. Bästa kvalitet: H.264, ca 105 MB per minut.",
            "H.265 spelas på Android, iPhone, Mac och i VLC. På Windows kan Microsofts HEVC-tillägg eller VLC behövas.",
        ),
        "Signatur och sigill" to listOf(
            "Tre signaturer kan sparas. Den som är markerad ANVÄNDS läggs på avtalen.",
            "• Signera: skärmen vänds liggande i helskärm. Menyn står till höger och resten är signeringsyta. Ångra och gör om steg för steg.",
            "• Sigill: ladda upp en PNG med transparens. Storlek, genomskinlighet och rotation ställs in under signaturerna.",
        ),
        "Företag och bankuppgifter" to listOf(
            "• Företagsuppgifter: CEO och organisationsnummer skrivs in i avtalet.",
            "• Bankuppgifter: kontohavare, bank, clearing och kontonummer, IBAN (kontrolleras direkt), BIC/SWIFT och bankgiro.",
            "Spara sparar uppgifterna; de läggs in i nya avtal och fakturor. Ändras de via Justera i ett avtal sparas de även här och det avtalet uppdateras.",
        ),
        "Samtalsinspelning (rootad telefon)" to listOf(
            "Utan systembehörighet får vanliga appar inte spela in samtalsljud. Med modulen Uhmolah (system app) i KernelSU-Next eller Magisk spelas båda parter in digitalt.",
            "• Installera Uhmolah-magisk.zip från Releases i KernelSU-Next › Moduler › Installera och starta om.",
            "• Kontrollera under Inställningar › Behörigheter att samtalsljud från båda parter är tillåtet.",
            "• Kortet för samtalsljud ligger överst i Behörigheter. Varje behörighet i listan kan tryckas på för att öppna telefonens inställning. Där visas tre kontroller (✓/✗): modulens filer syns i systemet, Uhmolah körs som systemapp, behörigheten för samtalsljud. Är den första ✗ behöver KernelSU-Next en metamodul (t.ex. meta-overlayfs) för att lägga in modulens filer; installera den och starta om.",
            "• Nya versioner av modulen visas med en Update-knapp i KernelSU-Next och ersätter den gamla.",
        ),
        "Språk, tema och uppdatering" to listOf(
            "• Språk: svenska eller engelska för appen. Avtalet är alltid på engelska.",
            "• Tema: ljust, mörkt (Alif-stil) eller som systemet. Ikonens färg väljs separat.",
            "• Uppdatering: appen söker bara när du trycker på knappen och visar vad som är nytt i varje version, på appens språk. Manualen uppdateras med varje version.",
        ),
    )

    val EN: List<Pair<String, List<String>>> = listOf(
        "Getting started" to listOf(
            "On first start, the setup guide walks through permissions, company details, licence key, and signature with seal.",
            "• Licence key: paste a signed key (UHM2-…) under Settings › Licence key and tap Confirm key.",
            "• Widget: allow display over other apps. If the option is greyed out: App info › ⋮ › Allow restricted settings.",
            "• Save: every menu in Settings (Company details, Bank details, Billing, Media, Appearance, Signature and seal) has a Save button at the bottom. Changes apply only when you tap Save; a green confirmation is then shown (✓ … has been saved). If something has changed without being saved, ● The changes are not saved is shown.",
        ),
        "Start and stop" to listOf(
            "Choose a source on the start screen and tap Start timer, or double-tap the floating widget. A single tap on the widget stops and completes.",
            "• Phone calls: when it rings, the Start timer notification appears on top of the call screen. Tap it before you answer; the timer, information period and recording start when you answer. If the call is not answered, the case is removed. When someone hangs up, the timer stops.",
            "• WhatsApp: when it rings, Start recording appears (notification access under Permissions). Approve screen and audio while it rings; the recording, …-V01_skarm.mp4, starts when you answer. Zoom and Teams are chosen as channel after the call.",
            "• Call type: the agreement (section 11) has the row Call type, e.g. Incoming voice call (mobile network), Outgoing voice call (WhatsApp) or Incoming video call (WhatsApp).",
            "• WhatsApp in the agreement: the channel becomes WhatsApp call or WhatsApp video call. WhatsApp only shows the contact's name; the number is taken from the phone contacts with the same name (Contacts permission). If the contact is not saved, WhatsApp shows the number and it is used directly.",
            "• WhatsApp, screen sharing: Android asks Share your screen with Uhmolah? Choose Share entire screen (or Share one app › WhatsApp) and tap Share screen. With root module 1.1.10 or later the question does not appear at all: the recording starts at once (the check Screen recording without asking under Permissions). Otherwise: do not tap Stop sharing during the call; that stops the film. With the root module, both parties' voices are recorded in the film. If you place the call, the case starts at once; an incoming call starts when you answer.",
            "• The start page has three recording methods with an icon: 🎙 Voice recording (the microphone), 🎥 Video recording (front and back camera in one film) and 📱 Screen recording (what is shown and heard on the phone, e.g. a video call or a video being played). The chosen method is explained below the buttons.",
            "• The floating widget is off by default and can be turned on under Settings › Media. It stays where you last moved it.",
            "• Call menu: on phone and WhatsApp calls, when you dial or when it rings, a small panel is shown on top of the phone app with ● Start timer, ▶ Info (the information message) and ■ Stop. The panel shows the case number and the time, can be dragged up or down (the position is saved for the next call), made small with – and disappears when the call ends. Turn it on or off with Call menu on calls under Settings › Media; the Display over other apps permission is required. The app cannot change the keypad before you dial.",
            "• Outgoing calls (phone and WhatsApp): start the timer when you dial. It counts only when the other party answers; ringing time is not charged, and a call that is not answered is removed. Requires root module 1.1.14 or later.",
            "• Outgoing calls: when you dial, the Start timer notification also stays for the whole call. Tapping it opens the app with the menu (▶ Play the information message and Stop); return to the call with back. The menu can also be reached by tapping the recording notification, which has the buttons ▶ Information message and Stop.",
            "• Audio on phone calls: without the root module, Android often gives only silence from the microphone during the call; the app then warns. If the audio cannot start at all, the case continues without an audio file and the error is shown.",
            "• At the bottom, the agreement shows Files in the case: recordings (▶ play, ❚❚ pause, drag the slider to seek) and documents (▤ open). A missing recording is clearly shown.",
            "• Silent recording: the app measures the sound level. If it is zero for 10 seconds, a warning is shown at once and the file is marked Silent recording. On phone calls this usually means the root module is not active.",
            "• Video: a manual start always uses both cameras, and both are shown live on screen.",
            "• Screenshot: can be taken during the call and is saved with the serial number.",
        ),
        "Information period and billing" to listOf(
            "The first seconds (0–60, set under Settings › Billing) are an information period and free of charge. Use them to tell the other party the call is recorded.",
            "When the information period has passed, recording and billing start. Every commenced minute after that is charged.",
            "• Amounts are always written with the currency's three letters after the sum, e.g. 1 200 SEK or 45 EUR.",
            "• VAT: set the percentage under Settings › Billing › VAT (default 25 %; quick choices 25, 12, 6, 0). Each new case and booking keeps the rate it was created with.",
            "• Tax to set aside: turn on under Settings › Billing and enter a percentage (off by default). It is shown only in the app – after the call, in the case and in the booking – and never in agreements, invoices or other documents.",
            "• Currency: choose under Settings › Billing › Currency among all currencies: type in the search box (code, name or country, e.g. EUR, dollar, dirham) and the matches appear right away; without a search the most common are shown, and Show all shows the whole list. All amounts, agreements, invoices and bookings use the chosen currency; the default is SEK.",
            "• Standard: SEK 9 per minute. Critical situation: SEK 200 per minute. Own price: enter any SEK per minute (Agreed price in the documents; the last price is suggested next time). The rate is chosen after the call and can be changed under Adjust the agreement.",
            "• 25 % VAT is added. Example: 12 min 30 s with 60 s information period = 12 minutes = SEK 108 + SEK 27 VAT = SEK 135.",
        ),
        "Bookings" to listOf(
            "• Start page › Source › Booking (the tile with the calendar icon next to Screen recording, shows the next booking) opens the calendar with the views Day, Week and Month. ‹ › browses.",
            "• Several assignments on the same day are fine, even at the same time: in the Day view overlapping assignments are placed side by side, all-day ones are shown as rows at the top, and the right edge (+) is always free to book another. Week shows all assignments per day with status (○ ▶ ⏸ ■) and count; Month shows one dot per assignment (green running, gold booked/paused, grey done).",
            "• Day: tap a time once = a 1-hour booking from there. Hold on the start time, drag your finger to the end time and release = a booking for that time (15-minute steps). Book the whole day is below the timeline.",
            "• Week and Month: tap a day = its day view. Hold on the start day, drag to the end day and release = a booking for the whole days. Book the whole week / whole month is below the calendar.",
            "• Save the calendar as CSV: all bookings are saved in a file with its own number in its own folder, e.g. Download/Uhmolah/Booking/CAL-2026-000001/CAL-2026-000001-Bookings.csv (opens in Excel or Google Sheets). Each export gets a new number, so nothing is overwritten. The file can be shared right away.",
            "• VAT per booking: choose 25, 12, 6 or 0 % or enter your own rate in the booking (default: the VAT in Settings).",
            "• IBAN and bank afterwards: tap ✎ IBAN and bank below a document (in the booking or the case), fill in and save – the documents are created again with the details.",
            "• + New booking: date and time (from–to), name, company and reg. no., place, assignment, equipment (written freely, e.g. mobile phone, camera, computer) and a price per hour or per minute. Only date, time and name are required.",
            "• Save booking: the booking gets its own number, BKG-YYYY-NNNNNN, and its own folder Download/Uhmolah/Booking/BKG-…/ with one agreement (Agreement_BKG-….docx and .pdf) with the booked time, price and terms.",
            "• The same agreement is written again when the booking starts (start time, Stopped: ongoing), when it stops (start, stop, date, amount, files) and when you change name, company, contact etc. If you save the DOCX file again, the PDF is made again when the booking is opened.",
            "• Language: the booking agreement is always written in English, whatever the language under Settings › Language, Swedish or English.",
            "• Archive: every booking is in the Archive with its documents. The In progress tab shows booked and ongoing bookings and unfinished cases; the Completed tab shows finished bookings and finished cases. Tap a booking to open it.",
            "• At the start time a notification (▶ the assignment has started) appears with the buttons ⏸ Pause / ▶ Resume and ■ Stop, even if the app is closed. It stays while the assignment is ongoing and shows the time.",
            "• Three demo bookings are there from the start, back in time so they never clash with new ones: one day (BKG-DEMO-01, SEK per hour), one week (BKG-DEMO-02, EUR per hour) and one month (BKG-DEMO-03, USD per minute), each with its agreement. Create the demo bookings again is at the bottom of the calendar. Each booking can have its own currency: choose it in the booking, or tap Change currency in a booking at any time (also running or done) – the amount is calculated from the time, the agreement is saved as DOCX and the PDF updated. Amounts are not converted; the figures are in the new currency.",
            "• The assignment starts automatically at the booked time (all-day: 00:00) and stops automatically at the booked end time (all-day: 23:59 on the last day) – for hours, days, weeks and months – even if the app is closed; the report, invoice and notes are then created. The card shows when it stops. before the start time the booking cannot be started, only changed or deleted. Below the timer are ⏸ Pause / ▶ Resume and ■ Stop and finish; pauses are not counted or charged. Every commenced hour or minute is charged. Photo, Video and Voice are saved in the folder with the booking number (…-F01.jpg, …-V01.mp4, …-R01.ogg). Write a note for each file and general notes.",
            "• The booking cards (calendar list and Archive) show the status in the corner: ○ booked, ▶ running, ⏸ paused, ■ stopped – so you see at once which assignments are running. One tap on the card pauses or resumes the timer while it is running (a booking that has not begun can only be deleted); double-tap stops it (report and invoice are created); press and hold deletes the booking and its files (you are asked first). Open › opens the booking. Once the booking is started, the time and the price count up on the card (incl. VAT, and price × commenced units), and under In progress in the Archive you see how many are running or paused with a running total.",
            "• ■ Stop and finish (or at the booked end time): the agreement is written again with start time, stop time, pauses, time worked, charged hours or minutes, amount, VAT, total to pay, due date, payment details and all files (photo, video, voice) with notes.",
            "• Only one document per booking: the agreement, as DOCX and PDF, always in English. It opens in the app, can be shared and created again; ✎ IBAN and bank fills in the payment details. The same for hours, day, week and month. DOCX leads: if you change and save the DOCX file (e.g. in Word) the PDF is made again from it the next time the booking is opened. Create the agreement again writes both from the booking details.",
            "• All PDF and DOCX documents can be shared: ↗ Share next to each document (the case and the booking), Share · PDF + DOCX for all at once, Share in the document viewer, in Edit document (chosen format plus PDF and DOCX) and for the default agreement and default invoice.",
            "• All files can be shared, one by one or all together: the All files list is in the case, in the booking and under Share. Tap ↗ for one file, tick several and tap Share selected, or tap Share all. Select all ticks the whole list. Tap a file name to open the file.",
            "• The documents open in the app: tap a document (PDF or DOCX) under Documents, in the case or in All files. Scroll through all pages with one finger, pinch to zoom and double-tap for 2.5×. Share and Open in another app are below the document.",
            "• Share the booking sends all files in the folder. Bookings exist only in Uhmolah, not in the phone calendar.",
        ),
        "Information message" to listOf(
            "A recorded message in English (male voice, 39 s) that tells the other party, by directive of the CEO Claes Shakoor Sundman, that the call is recorded, which fees apply, and that an agreement and an invoice will be sent.",
            "• By hand: tap ▶ Play the information message on the recording screen, on calls and also during manual voice, video and screen recording (e.g. a meeting). Tap ■ Stop the message to stop it. The message plays through the speaker and is included in the recording.",
            "• Automatically: turn on Play automatically on calls under Settings › Billing. The message starts when a phone or WhatsApp call is answered.",
            "• Format: .ogg (Opus, default) or .mp3 for the built-in English message. The full text is shown under Settings › Billing, where you can also preview it.",
            "• The default message (English) is always available and cannot be removed. The audio is locked, but the text can be changed: tap ✎ Text, type, and tap Save. Undo brings back the saved text, Cancel closes without saving and Restore original brings back the default text. The original text always stays in Info_Default_en.txt. Your own messages are changed the same way.",
            "• + Add message: enter a name, choose the language (Swedish, English or other), write the text in its own text box and choose an audio file from the phone or record with the microphone. Tap Save. Your own messages can be changed and removed.",
            "• Follow the app language (on by default): the message in the app language is played; if there is none in that language, the default message is played. Turn it off to choose yourself with Use.",
            "• The text of the message being played is also shown on the recording screen, so it can be read out.",
            "• The folder Download/Uhmolah/Default/ contains all messages: the default message (Info_Default_en .ogg, .mp3 and .txt) and your own, both chosen and recorded (e.g. Info_Svenska_sv.ogg and .txt). When one of your own messages is removed, its files there are removed too.",
            "• The original files (Info_Default_en .ogg, .mp3 and .txt) are always in the Default folder. If they are deleted or changed, the originals are put back when the app opens, when the settings are shown and before the message is played.",
            "• Phone calls: the message is played directly into the call, so the other party hears it clearly, and quietly in the earpiece for you (requires the root module 1.1.20 or later; see the fifth check under Settings › Permissions). WhatsApp and other app calls: Android does not let one app put audio into another app's call, so there the speaker is turned on while the message plays (can be turned off) and restored afterwards; the call's echo cancellation may dampen it.",
        ),
        "After the call" to listOf(
            "• Review: play back the audio or video, check the channel and choose SEK 9, SEK 200 or your own price per minute.",
            "• Details: enter company or personal ID number, first and last name, and where the person is calling from. Serial number, phone, start and stop are filled in automatically.",
            "• OK: the agreement is saved as .docx and .pdf with signature and seal. The agreement is the only document: it has the amount, VAT, total to pay and payment details, so no separate invoice is created.",
            "• Agreement ready: scroll through the pages. Adjust edits fields, rate and channel, and moves the signature and seal. Done rewrites the documents.",
        ),
        "The agreement" to listOf(
            "The agreement is always in English, with the same theme and structure as SNC's Interaction and Advisory Fee Agreement.",
            "• Contents: parties, fees, information period, payment details (section 7.4), recorded interaction with channel, times, place, amount and files used with sizes, and signatures.",
            "• The agreement is created as soon as the timer starts (case number, channel, date, start time) and written again when the timer stops with phone number, start and stop time, date, amount and files. Under Adjust you change name, company, reg. no., place etc. – the agreement is written again. If you change and save the DOCX file yourself, the PDF is made again when the case is opened.",
            "• File: Agreement_UHM-….docx and .pdf (English) in the case folder – one document with assignment, time, amount, VAT, total to pay and payment details. Invoices from older versions are deleted when the case is opened.",
        ),
        "Folders and sharing" to listOf(
            "Every case is saved in Download/Uhmolah/UHM-YYYY-NNNNNN/ with the agreement, audio, video and screenshots.",
            "• File names: -R01 voice, -V01_dubbel video with both cameras, -V01_bak / -V01_fram one camera, -V01_skarm screen recording with audio, -S01 screenshot, -B01 photo.",
            "• Share whole case: all files at once to WhatsApp, e-mail (Thunderbird, K-9, Gmail), Quick Share or Files.",
            "• Copy to another folder: pick a folder, for example an SD card or Nextcloud.",
        ),
        "Media: audio" to listOf(
            "• .ogg (Opus), default: 32 kbit/s mono, about 0.24 MB per minute. Best speech for the smallest size. Plays in Android, WhatsApp, Thunderbird and VLC.",
            "• .m4a (AAC): 64 kbit/s mono, about 0.48 MB per minute. Plays everywhere, including older iPhones and Windows.",
        ),
        "Media: camera and video" to listOf(
            "• Both (default): front and back camera in one video, split by a gold line, as in CamOne. The picture is scaled equally in both directions so heads keep their proportions.",
            "• Back or Front: one video from that camera. Applies to the widget; a manual start in the app always uses both.",
            "• Efficient 1080p (default): both cameras with H.265 about 5 Mbit/s, about 38 MB per minute.",
            "• Saver 720p: about 15 MB per minute. 480p: about 7 MB per minute, text gets blurry. Best quality: H.264, about 105 MB per minute.",
            "H.265 plays on Android, iPhone, Mac and in VLC. On Windows, Microsoft's HEVC extension or VLC may be needed.",
        ),
        "Signature and seal" to listOf(
            "Three signatures can be saved. The one marked IN USE goes on the agreements.",
            "• Sign: the screen turns to landscape full screen. The menu is on the right and the rest is signing area. Undo and redo step by step.",
            "• Seal: upload a transparent PNG. Size, opacity and rotation are set below the signatures.",
        ),
        "Company and bank details" to listOf(
            "• Company details: CEO and company registration number are written into the agreement.",
            "• Bank details: account holder, bank, clearing and account number, IBAN (checked as you type), BIC/SWIFT and bankgiro.",
            "Save stores the details; they go into new agreements and invoices. Changes made via Adjust in an agreement are saved here too, and that agreement is updated.",
        ),
        "Call recording (rooted phone)" to listOf(
            "Without system permission, normal apps may not record call audio. With the Uhmolah (system app) module in KernelSU-Next or Magisk, both parties are recorded digitally.",
            "• Install Uhmolah-magisk.zip from Releases in KernelSU-Next › Modules › Install, then reboot.",
            "• Check under Settings › Permissions that call audio from both parties is allowed.",
            "• The call audio card is at the top of Permissions. Every permission in the list can be tapped to open the phone setting. Three checks are shown there (✓/✗): the module files are visible in the system, Uhmolah runs as a system app, the call audio permission. If the first is ✗, KernelSU-Next needs a metamodule (e.g. meta-overlayfs) to place the module files; install it and reboot.",
            "• New versions of the module show an Update button in KernelSU-Next and replace the old one.",
        ),
        "Language, theme and updates" to listOf(
            "• Language: Swedish or English for the app. The agreement is always in English.",
            "• Theme: light, dark (Alif style) or follow the system. The icon colour is chosen separately.",
            "• Updates: the app only checks when you press the button and shows what is new in each version, in the app language. The manual is updated with every version.",
        ),
    )
}
