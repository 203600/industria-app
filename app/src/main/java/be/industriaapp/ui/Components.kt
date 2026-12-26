package be.industriaapp.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import be.industriaapp.AppState
import be.industriaapp.R
import be.industriaapp.data.Exam
import be.industriaapp.data.CalendarEntry
import be.industriaapp.data.CalendarSource
import be.industriaapp.data.IndustriaEvent
import be.industriaapp.data.PersonalItem
import be.industriaapp.data.Rooms
import be.industriaapp.data.Shift
import be.industriaapp.data.clashes
import be.industriaapp.t
import coil.compose.AsyncImage
import java.time.LocalDate
import java.time.LocalDateTime

@Composable
fun ScreenTitle(title: String, subtitle: String? = null, logo: Boolean = false) {
    Row(Modifier.padding(top = 20.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (logo) {
            // The logo has dark outlines, so it always sits on white.
            Image(
                painterResource(R.drawable.industria_mark), contentDescription = null,
                Modifier.padding(end = 14.dp).size(56.dp).clip(CircleShape).background(Color.White).padding(7.dp),
            )
        }
        Column {
            val style = MaterialTheme.typography.headlineMedium
            if (logo) {
                // A single word next to the logo gets smaller, because it would break in the middle.
                BasicText(
                    title, Modifier.semantics { heading() }, style.copy(LocalContentColor.current), maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = style.fontSize),
                )
            } else {
                Text(title, Modifier.semantics { heading() }, style = style)
            }
            if (subtitle != null) {
                Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun SectionTitle(text: String) = Text(
    text,
    Modifier.padding(top = 16.dp, bottom = 4.dp).semantics { heading() },
    style = MaterialTheme.typography.titleLarge,
)

/** The activity's banner, over a gradient that stays visible while loading or offline. */
@Composable
fun EventImage(event: IndustriaEvent, modifier: Modifier) {
    Box(modifier.background(Brush.linearGradient(listOf(bannerBright, banner)))) {
        event.imageUrl?.let {
            AsyncImage(it, contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}

@Composable
fun DateBlock(day: LocalDate, modifier: Modifier = Modifier) {
    Column(
        modifier.size(54.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primaryContainer),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val color = MaterialTheme.colorScheme.onPrimaryContainer
        Text("${day.dayOfMonth}", color = color, style = MaterialTheme.typography.titleLarge)
        Text(day.short().substringAfterLast(' '), color = color, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
fun Pill(text: String, container: Color, content: Color, icon: ImageVector? = null, modifier: Modifier = Modifier) {
    Surface(modifier, shape = CircleShape, color = container, contentColor = content) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, contentDescription = null, Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
            }
            Text(text, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun SignedUpPill(event: IndustriaEvent, state: AppState, modifier: Modifier = Modifier) {
    if (event.id in state.signUps.orEmpty()) {
        Pill(t("You're signed up", "Je bent ingeschreven", "Tu es inscrit"), LogoRed, Color.White, Icons.Rounded.CheckCircle, modifier)
    }
}

/** Says whether the student has class during [event]. Shows nothing until a timetable is connected. */
@Composable
fun ClashPill(event: IndustriaEvent, state: AppState, modifier: Modifier = Modifier) {
    if (!state.hasTimetable) return
    val classes = clashes(event, state.calendar)
    val colors = MaterialTheme.colorScheme
    if (classes.isEmpty()) {
        Pill(t("No class then", "Dan geen les", "Sans cours"), colors.secondaryContainer, colors.onSecondaryContainer, Icons.Rounded.CheckCircle, modifier)
    } else {
        val text = classes.singleOrNull()?.let { t("Class: ${it.title}", "Les: ${it.title}", "Cours : ${it.title}") } ?: t("Overlaps ${classes.size} classes", "Overlapt met ${classes.size} lessen", "Chevauche ${classes.size} cours")
        Pill(text, colors.tertiaryContainer, colors.onTertiaryContainer, Icons.Rounded.Warning, modifier)
    }
}

/** One line of a day, either an Industria activity or something from the student's calendars. */
sealed interface DayItem {
    val start: LocalDateTime

    data class Activity(val event: IndustriaEvent) : DayItem {
        override val start get() = event.start
    }

    data class OwnShift(val shift: Shift) : DayItem {
        override val start get() = shift.start
    }

    data class Personal(val item: PersonalItem) : DayItem {
        override val start get() = item.start
    }

    data class ExamItem(val exam: Exam) : DayItem {
        override val start get() = exam.start
    }

    data class Entry(val entry: CalendarEntry) : DayItem {
        override val start get() = entry.start
    }
}

fun AppState.dayItems(day: LocalDate): List<DayItem> =
    (events.filter { it.occursOn(day) }.map { DayItem.Activity(it) } +
        shifts?.shifts.orEmpty().filter { it.occursOn(day) }.map { DayItem.OwnShift(it) } +
        (calendar + phone).filter { it.occursOn(day) }.map { DayItem.Entry(it) } +
        (loketExams + personal.filter { it.exam }.map(Exam::of)).filter { it.day == day }.map { DayItem.ExamItem(it) } +
        personal.filter { !it.exam }.mapNotNull { it.on(day) }.map { DayItem.Personal(it) }).sortedBy { it.start }

val PersonalColor = Color(0xFF9333EA)

@Composable
fun DayItemRow(item: DayItem, day: LocalDate, onEvent: (Int) -> Unit, onPersonal: (Long) -> Unit = {}, onShift: () -> Unit = {}, onRoom: (String) -> Unit = {}) {
    // A class in a room at Groep T opens where that room is.
    val room = (item as? DayItem.Entry)?.entry?.takeIf { it.source == CalendarSource.TIMETABLE }?.location?.let(Rooms::page)
    val colors = MaterialTheme.colorScheme
    val kind: String
    val title: String
    val place: String?
    val end: LocalDateTime?
    val allDay: Boolean
    val accent: Color
    when (item) {
        is DayItem.Activity -> {
            kind = "Industria"; title = item.event.title; place = item.event.location
            end = item.event.end; allDay = item.event.start.toLocalDate() != day; accent = LogoRed
        }
        is DayItem.OwnShift -> {
            kind = t("Your shift", "Jouw shift", "Ton shift"); title = item.shift.title; place = item.shift.location
            end = item.shift.end; allDay = item.shift.start.toLocalDate() != day; accent = LogoRed
        }
        is DayItem.Personal -> {
            val own = item.item
            kind = if (own.weekly) t("Personal, every week", "Persoonlijk, elke week", "Personnel, chaque semaine") else t("Personal", "Persoonlijk", "Personnel")
            title = own.title; place = own.location; end = own.end.takeIf { it > own.start }
            allDay = own.allDay || own.start.toLocalDate() != day; accent = PersonalColor
        }
        is DayItem.ExamItem -> {
            val exam = item.exam
            kind = listOfNotNull(t("Exam", "Examen", "Examen"), exam.note).joinToString(", ")
            title = exam.title; place = exam.location; end = exam.end; allDay = exam.allDay; accent = ExamColor
        }
        is DayItem.Entry -> {
            val entry = item.entry
            kind = when (entry.source) {
                CalendarSource.TIMETABLE -> t("Class", "Les", "Cours")
                CalendarSource.TOLEDO -> "Toledo"
                CalendarSource.PHONE -> t("Phone calendar", "Telefoonagenda", "Agenda du téléphone")
            }
            title = entry.title; place = entry.location; end = entry.end.takeIf { it > entry.start }
            allDay = entry.allDay || entry.start.toLocalDate() != day
            val course = LocalCourseColors.current
            accent = course[entry.title] ?: course[entry.location]
                ?: when (entry.source) {
                    CalendarSource.TIMETABLE -> colors.primary
                    CalendarSource.TOLEDO -> colors.secondary
                    CalendarSource.PHONE -> PersonalColor
                }
        }
    }
    val container = if (item is DayItem.Activity) colors.surfaceContainerLow else tint(accent)
    Card(
        onClick = {
            when (item) {
                is DayItem.Activity -> onEvent(item.event.id)
                is DayItem.OwnShift -> onShift()
                is DayItem.Personal -> onPersonal(item.item.id)
                is DayItem.ExamItem -> item.exam.personalId?.let(onPersonal)
                is DayItem.Entry -> room?.let(onRoom)
            }
        },
        enabled = when (item) {
            is DayItem.Entry -> room != null
            is DayItem.ExamItem -> item.exam.personalId != null
            else -> true
        },
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = container, contentColor = colors.onSurface,
            disabledContainerColor = container, disabledContentColor = colors.onSurface,
        ),
    ) {
        Row(Modifier.padding(14.dp).heightIn(min = 44.dp).height(IntrinsicSize.Min)) {
            Column(Modifier.width(56.dp * LocalDensity.current.fontScale.coerceAtLeast(1f))) {
                if (allDay) {
                    Text(t("All day", "Hele dag", "Toute la journée"), style = MaterialTheme.typography.labelLarge)
                } else {
                    Text(item.start.clock(), style = MaterialTheme.typography.titleMedium)
                    end?.let { Text(it.clock(), color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) }
                }
            }
            Box(Modifier.width(5.dp).fillMaxHeight().clip(CircleShape).background(accent))
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(kind, place).joinToString(" · "),
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (room != null) {
                Icon(Icons.Rounded.LocationOn, t("Find this room", "Zoek dit lokaal", "Trouver ce local"), Modifier.align(Alignment.CenterVertically), colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun EmptyNote(text: String, modifier: Modifier = Modifier) = Text(
    text,
    modifier.fillMaxWidth().padding(vertical = 20.dp),
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)
