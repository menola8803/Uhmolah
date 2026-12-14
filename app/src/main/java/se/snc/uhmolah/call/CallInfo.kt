package se.snc.uhmolah.call

/** Riktningen på det pågående samtalet, satt av samtalsmottagarna och läst när ärendet startar. */
object CallInfo {
    /** Telefonsamtal: true = det ringde (inkommande), false = uppringt. */
    @Volatile var phoneIncoming: Boolean? = null
    /** WhatsApp-samtal: true = det ringde (inkommande), false = uppringt. */
    @Volatile var whatsAppIncoming: Boolean? = null
}
