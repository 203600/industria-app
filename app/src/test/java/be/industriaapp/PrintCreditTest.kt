package be.industriaapp

import be.industriaapp.data.PrintCredit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PrintCreditTest {
    @Test fun readsTheBalance() {
        assertEquals("€2.35", PrintCredit.amount("Balance €2.35"))
        assertEquals("€ 1.002,35", PrintCredit.amount("Overzicht\nSaldo:\n€ 1.002,35\nAfdrukken 12"))
        assertEquals("-€0,10", PrintCredit.amount("Solde : -€0,10"))
        assertEquals("2,35 €", PrintCredit.amount("SALDO 2,35 €"))
    }

    @Test fun ignoresOtherPages() {
        assertNull(PrintCredit.amount("Print Credit Top-Up\nAmount to add €5.00"))
        assertNull(PrintCredit.amount("Username\nPassword\nLog in"))
        assertNull(PrintCredit.amount("Balance history 12 January"))
    }
}
