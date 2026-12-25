package be.industriaapp.data

import java.time.LocalDateTime

/**
 * What is left to print with, as KU Leuven's print site showed it at [at]. The site only works on
 * KU Leuven's network, so the app keeps the last amount. PrintCredit.swift reads it the same way.
 */
data class PrintCredit(val amount: String, val at: LocalDateTime) {
    companion object {
        /** Gives the balance on PaperCut's summary, or the text of the page when it looks different. */
        const val SCRIPT = "(function(){var e=document.querySelector('.stat-bal .val');" +
            "return e?'Balance '+e.innerText:document.body.innerText})()"

        private const val MONEY = """[-−]?\s?€?\s?[-−]?\d[\d.,]*[.,]\d{2}\s?€?"""
        private val balance = Regex("""(?:balance|saldo|solde)\s*:?\s*($MONEY)""", RegexOption.IGNORE_CASE)

        fun amount(text: String): String? = balance.find(text)?.let { it.groupValues[1].trim() }
    }
}
