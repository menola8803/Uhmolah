package se.snc.uhmolah.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IbanTest {
    @Test fun valid() {
        assertTrue(Iban.isValid("SE45 5000 0000 0583 9825 7466"))
        assertTrue(Iban.isValid("GB82WEST12345698765432"))
    }
    @Test fun invalid() {
        assertFalse(Iban.isValid("SE45 5000 0000 0583 9825 7467"))
        assertFalse(Iban.isValid("1234"))
    }
}
