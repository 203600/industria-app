package be.industriaapp.data

import kotlin.random.Random

/** What the finger picker decides. FingerPicker.swift has the same choices. */
enum class PickMode(val teams: Int = 0) {
    ONE, TEAMS_2(2), TEAMS_3(3), ORDER;

    val minimum get() = if (teams > 0) teams else 2

    /** A number for each picked finger: its team from 0, its turn from 1, or 0 for the only one picked. */
    fun <T> pick(fingers: Collection<T>, random: Random = Random.Default): Map<T, Int> {
        val order = fingers.shuffled(random)
        return when (this) {
            ONE -> order.take(1).associateWith { 0 }
            ORDER -> order.withIndex().associate { (i, finger) -> finger to i + 1 }
            else -> order.withIndex().associate { (i, finger) -> finger to i % teams }
        }
    }
}
