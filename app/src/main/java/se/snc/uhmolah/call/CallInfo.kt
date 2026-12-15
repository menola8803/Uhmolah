package se.snc.uhmolah.call

/** Riktningen på det pågående samtalet, satt av samtalsmottagarna och läst när ärendet startar. */
object CallInfo {
    /** Telefonsamtal: true = det ringde (inkommande), false = uppringt. */
    @Volatile var phoneIncoming: Boolean? = null
    /** WhatsApp-samtal: true = det ringde (inkommande), false = uppringt. */
    @Volatile var whatsAppIncoming: Boolean? = null
    /** WhatsApp: notisen har visat "ringer upp/ringer" (används för att se när ett uppringt samtal besvaras). */
    @Volatile var whatsAppRingingSeen: Boolean = false
}
