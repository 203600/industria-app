package be.industriaapp.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.material3.MaterialTheme

/** Dark enough for white text on top. */
private val palette = listOf(
    0xFF2747A8, 0xFFB4233C, 0xFF0F766E, 0xFF7C3AED, 0xFFBE185D, 0xFF15803D, 0xFF475569, 0xFF0369A1, 0xFF9F1239, 0xFF4D7C0F,
).map { Color(it) }

/** One colour for each course, the same in the course list, announcements, deadlines and the agenda. */
class CourseColors(courses: List<String> = emptyList(), classes: List<String> = emptyList()) {
    private val byName = buildMap {
        courses.distinct().forEach { put(it, palette[size % palette.size]) }
        for (name in classes.distinct().sorted()) {
            // The timetable and Toledo often write the same course a little differently.
            val same = courses.find { it.contains(name, true) || name.contains(it, true) }
            if (name !in this) put(name, same?.let(::get) ?: palette[size % palette.size])
        }
    }

    operator fun get(name: String?) = byName[name]
}

val LocalCourseColors = staticCompositionLocalOf { CourseColors() }

/** A light wash of [color], for the background of a card. */
@Composable
fun tint(color: Color) = color.copy(alpha = 0.13f).compositeOver(MaterialTheme.colorScheme.surfaceContainerLow)
