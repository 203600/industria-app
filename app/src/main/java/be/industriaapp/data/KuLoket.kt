package be.industriaapp.data

import org.json.JSONObject

/**
 * KU Loket gives each student a personal calendar link for their class timetable, on its page
 * "Agenda Sync". That page reads the link from [FEED], which needs the KU Leuven login.
 */
object KuLoket {
    private const val HOST = "https://webwsp.aps.kuleuven.be"
    const val FEED = "$HOST/sap/opu/odata/sap/ZC_EP_ICAL_SRV/StudentSet?sap-client=200&\$format=json"
    /** The student's own exam schedule. It is empty until KU Leuven publishes it. */
    const val EXAMS = "$HOST/sap/opu/odata/sap/ZC_IER_SRV/EvaluationSet?sap-client=200&\$format=json&\$expand=toLocation"
    /** Without the rooms, in case KU Loket refuses to add them. */
    const val EXAMS_PLAIN = "$HOST/sap/opu/odata/sap/ZC_IER_SRV/EvaluationSet?sap-client=200&\$format=json"

    /** Where a student without a link can turn it on. */
    const val AGENDA_SYNC = "$HOST/sap/bc/ui2/flp?sap-language=EN#zr_1014-display"

    fun isFeed(address: String) = address.startsWith("$HOST/sap/opu/odata/")

    /** The link in the answer of [FEED], or an empty text when there is none yet. Null while [answer] is a login page. */
    fun link(answer: String): String? = runCatching {
        val students = JSONObject(answer).getJSONObject("d").getJSONArray("results")
        (0 until students.length()).map { students.getJSONObject(it).optString("Schedulelink") }.firstOrNull { it.startsWith("https://") }.orEmpty()
    }.getOrNull()
}
