package com.aistudio.lifetrackhub.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.aistudio.lifetrackhub.R
import com.aistudio.lifetrackhub.domain.DateUtils
import com.aistudio.lifetrackhub.domain.ExamReminder
import com.aistudio.lifetrackhub.domain.VtuProfile
import com.aistudio.lifetrackhub.domain.VtuSubjectRecord
import com.aistudio.lifetrackhub.ui.components.EmptyStatePanel
import com.aistudio.lifetrackhub.ui.components.SectionCard
import com.aistudio.lifetrackhub.ui.theme.Emerald600
import com.aistudio.lifetrackhub.ui.theme.Indigo600
import com.aistudio.lifetrackhub.ui.theme.Rose600
import com.aistudio.lifetrackhub.ui.theme.Slate900

@Composable
fun AcademicsScreen(
    exams: List<ExamReminder>,
    vtuProfile: VtuProfile,
    use24Hour: Boolean,
    onAddExam: (ExamReminder) -> Unit,
    onUpdateExam: (ExamReminder) -> Unit,
    onToggleExamTopic: (String, String) -> Unit,
    onAddExamTopic: (String, String) -> Unit,
    onCycleExamStatus: (String) -> Unit,
    onDeleteExam: (String) -> Unit,
    onUpdateVtuProfile: (VtuProfile) -> Unit,
    onAddOrUpdateSubject: (Int, VtuSubjectRecord) -> Unit,
    onDeleteSubject: (Int, String) -> Unit,
    onMarkAttendance: (Int, String, Int, Int) -> Unit,
    onImportSubjects: (Int, List<VtuSubjectRecord>, String?, String?) -> Unit
) {
    var activeTab by remember { mutableStateOf("exams") } // exams, calc, attendance, check, learn, connect
    var showAddExam by remember { mutableStateOf(false) }
    var editingExam by remember { mutableStateOf<ExamReminder?>(null) }
    val inPreview = LocalInspectionMode.current
    val activeExams = remember(exams) { exams.filter { it.active }.sortedBy { it.examDate } }

    if (showAddExam || editingExam != null) {
        AddExamDialog(
            initial = editingExam,
            onDismiss = { showAddExam = false; editingExam = null },
            onSave = { ex ->
                if (editingExam == null) onAddExam(ex) else onUpdateExam(ex)
                showAddExam = false
                editingExam = null
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("academics_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 6.5f)
                    .clip(RoundedCornerShape(22.dp))
            ) {
                if (inPreview) {
                    Image(
                        painter = painterResource(R.drawable.img_academics_banner),
                        contentDescription = "Academics and VTU Hub banner",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    AsyncImage(
                        model = R.drawable.img_academics_banner,
                        contentDescription = "Academics and VTU Hub banner",
                        contentScale = ContentScale.Crop,
                        placeholder = painterResource(R.drawable.img_academics_banner),
                        error = painterResource(R.drawable.img_academics_banner),
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.horizontalGradient(listOf(Slate900.copy(alpha = 0.85f), Slate900.copy(alpha = 0.35f))))
                        .padding(18.dp),
                    contentAlignment = Alignment.BottomStart
                ) {
                    Column {
                        Text("Academics & VTU Hub", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Color.White)
                        Text(
                            "${vtuProfile.scheme} CBCS · ${vtuProfile.usn.ifBlank { "Set USN in Calculator" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                }
            }
        }

        item {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "exams" to "Exams",
                    "calc" to "Calculator",
                    "attendance" to "Attendance",
                    "check" to "Check",
                    "learn" to "Learn",
                    "connect" to "Connect"
                ).forEach { (id, label) ->
                    FilterChip(
                        selected = activeTab == id,
                        onClick = { activeTab = id },
                        label = { Text(label) },
                        modifier = Modifier.testTag("academics_tab_$id")
                    )
                }
            }
        }

        when (activeTab) {
            "exams" -> {
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Exams & Study (${activeExams.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Button(onClick = { showAddExam = true }, modifier = Modifier.testTag("add_exam_button")) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Exam")
                        }
                    }
                }
                if (activeExams.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Outlined.School,
                            title = "No exams added",
                            description = "Add upcoming midterms or SEE exams with topic checklists.",
                            actionLabel = "Add Exam",
                            onAction = { showAddExam = true }
                        )
                    }
                } else {
                    items(activeExams, key = { it.id }) { ex ->
                        var newTopic by remember { mutableStateOf("") }
                        val daysLeft = DateUtils.daysUntil(ex.examDate) ?: 0L
                        SectionCard {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${ex.courseCode} · ${ex.subject}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text("${DateUtils.formatShortDate(ex.examDate)} · ${DateUtils.formatAppTime(ex.examTime, use24Hour)} · ${ex.roomOrVenue.ifBlank { "Venue TBD" }}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Surface(shape = RoundedCornerShape(999.dp), color = if (daysLeft <= 3) Rose600.copy(alpha = 0.14f) else Indigo600.copy(alpha = 0.14f)) {
                                        Text(
                                            when {
                                                daysLeft < 0 -> "Done"
                                                daysLeft == 0L -> "Today"
                                                else -> "${daysLeft}d left"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (daysLeft <= 3) Rose600 else Indigo600,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedButton(onClick = { onCycleExamStatus(ex.id) }) {
                                        Text("Status: ${ex.status.replace('_', ' ')}")
                                    }
                                    IconButton(onClick = { editingExam = ex }, modifier = Modifier.testTag("edit_exam_button")) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit exam")
                                    }
                                    IconButton(onClick = { onDeleteExam(ex.id) }) {
                                        Icon(Icons.Outlined.Delete, contentDescription = "Delete exam", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                                ex.topics.forEach { tp ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = { onToggleExamTopic(ex.id, tp.id) }) {
                                            Icon(
                                                if (tp.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                                contentDescription = "Toggle topic",
                                                tint = if (tp.completed) Emerald600 else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            tp.title,
                                            textDecoration = if (tp.completed) TextDecoration.LineThrough else TextDecoration.None,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = newTopic,
                                        onValueChange = { newTopic = it },
                                        placeholder = { Text("Add study topic...") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = {
                                        if (newTopic.isNotBlank()) {
                                            onAddExamTopic(ex.id, newTopic.trim())
                                            newTopic = ""
                                        }
                                    }) { Icon(Icons.Rounded.Add, contentDescription = "Add topic") }
                                }
                            }
                        }
                    }
                }
            }
            "calc" -> item {
                VtuCalculatorSection(
                    profile = vtuProfile,
                    onUpdateProfile = onUpdateVtuProfile,
                    onAddOrUpdateSubject = onAddOrUpdateSubject,
                    onDeleteSubject = onDeleteSubject,
                    onImportSubjects = onImportSubjects
                )
            }
            "attendance" -> item {
                VtuAttendanceSection(
                    profile = vtuProfile,
                    onUpdateThreshold = { onUpdateVtuProfile(vtuProfile.copy(attendanceThreshold = it)) },
                    onMarkAttendance = onMarkAttendance
                )
            }
            "check" -> item { VtuCheckSection(vtuProfile) }
            "learn" -> item { VtuLearnSection() }
            "connect" -> item { VtuConnectSection() }
        }

        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun AddExamDialog(
    initial: ExamReminder? = null,
    onDismiss: () -> Unit,
    onSave: (ExamReminder) -> Unit
) {
    var subject by remember(initial) { mutableStateOf(initial?.subject ?: "") }
    var code by remember(initial) { mutableStateOf(initial?.courseCode ?: "") }
    var date by remember(initial) { mutableStateOf(initial?.examDate ?: DateUtils.offsetDateString(7)) }
    var time by remember(initial) { mutableStateOf(initial?.examTime ?: "09:00") }
    var room by remember(initial) { mutableStateOf(initial?.roomOrVenue ?: "") }
    var target by remember(initial) { mutableStateOf(initial?.targetScore ?: "90% (O)") }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxWidth().padding(16.dp), shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(if (initial == null) "Add Exam" else "Edit Exam", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("exam_subject_input"))
                OutlinedTextField(value = code, onValueChange = { code = it.uppercase() }, label = { Text("Course Code") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = time, onValueChange = { time = it }, label = { Text("Time (HH:mm)") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = room, onValueChange = { room = it }, label = { Text("Room / Venue") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = target, onValueChange = { target = it }, label = { Text("Target Score") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Button(
                        onClick = {
                            if (subject.isNotBlank()) {
                                val next = (initial ?: ExamReminder()).copy(
                                    subject = subject.trim(),
                                    courseCode = code.trim(),
                                    examDate = date.trim(),
                                    examTime = time.trim(),
                                    roomOrVenue = room.trim(),
                                    targetScore = target.trim()
                                )
                                onSave(next)
                                onDismiss()
                            }
                        },
                        enabled = subject.isNotBlank(),
                        modifier = Modifier.testTag("save_exam_button")
                    ) { Text(if (initial == null) "Save" else "Update") }
                }
            }
        }
    }
}
