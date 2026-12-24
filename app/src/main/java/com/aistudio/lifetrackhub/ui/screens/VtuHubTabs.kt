package com.aistudio.lifetrackhub.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.aistudio.lifetrackhub.domain.VtuEngine
import com.aistudio.lifetrackhub.domain.VtuProfile
import com.aistudio.lifetrackhub.domain.VtuSubjectRecord
import com.aistudio.lifetrackhub.domain.VtuSyncCatalog
import com.aistudio.lifetrackhub.ui.components.SectionCard
import com.aistudio.lifetrackhub.ui.theme.Amber500
import com.aistudio.lifetrackhub.ui.theme.Emerald600
import com.aistudio.lifetrackhub.ui.theme.Indigo600
import com.aistudio.lifetrackhub.ui.theme.Rose600
import java.util.Locale

@Composable
fun VtuCalculatorSection(
    profile: VtuProfile,
    onUpdateProfile: (VtuProfile) -> Unit,
    onAddOrUpdateSubject: (Int, VtuSubjectRecord) -> Unit,
    onDeleteSubject: (Int, String) -> Unit,
    onImportSubjects: (Int, List<VtuSubjectRecord>, String?, String?) -> Unit
) {
    var selectedSem by remember(profile.currentSemester) {
        mutableIntStateOf(profile.semesters.firstOrNull()?.semesterNumber ?: profile.currentSemester)
    }
    var usnInput by remember(profile.usn) { mutableStateOf(profile.usn) }
    var pasteText by remember { mutableStateOf("") }
    var cieTargetInput by remember { mutableStateOf("42") }
    var subCode by remember { mutableStateOf("") }
    var subName by remember { mutableStateOf("") }
    var subCredits by remember { mutableStateOf("4") }
    var subCie by remember { mutableStateOf("40") }
    var subSee by remember { mutableStateOf("40") }

    val (cgpa, passedCredits, percentage) = remember(profile.semesters) {
        VtuEngine.calculateCumulativeCgpa(profile.semesters)
    }
    val currentSemData = profile.semesters.firstOrNull { it.semesterNumber == selectedSem }
    val subjects = currentSemData?.subjects.orEmpty()
    val (sgpa, semCredits) = remember(subjects, profile.scheme) {
        VtuEngine.calculateSgpa(subjects, profile.scheme)
    }
    val decodedUsn = remember(usnInput) { VtuEngine.decodeUsn(usnInput) }
    val cieBreakdown = remember(cieTargetInput, profile.scheme) {
        VtuEngine.calculateSeeTargets(cieTargetInput.toIntOrNull() ?: 0, profile.scheme)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // CGPA Overview Card
        SectionCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Cumulative Performance", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text(String.format(Locale.US, "%.2f", cgpa), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = Indigo600)
                        Text("CGPA ($passedCredits cr)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(String.format(Locale.US, "%.1f%%", percentage), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = Emerald600)
                        Text(VtuEngine.degreeClassTitle(cgpa), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VtuEngine.SCHEMES.forEach { sc ->
                        FilterChip(
                            selected = profile.scheme == sc,
                            onClick = { onUpdateProfile(profile.copy(scheme = sc)) },
                            label = { Text("$sc Scheme") }
                        )
                    }
                }
            }
        }

        // USN Decoder & Quick Lookup
        SectionCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("USN Decoder & Lookup", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = usnInput,
                        onValueChange = { usnInput = it.uppercase() },
                        label = { Text("VTU USN (e.g. 1MS22CS084)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = {
                        val seeded = VtuEngine.lookupPreseededStudent(usnInput)
                        if (seeded != null) {
                            onUpdateProfile(seeded)
                        } else if (decodedUsn.valid) {
                            onUpdateProfile(
                                profile.copy(
                                    usn = decodedUsn.usn,
                                    collegeCode = decodedUsn.collegeCode,
                                    collegeName = decodedUsn.collegeName,
                                    branchCode = decodedUsn.branchCode,
                                    branch = decodedUsn.branchName,
                                    scheme = decodedUsn.estimatedScheme,
                                    batch = decodedUsn.batch
                                )
                            )
                        }
                    }) { Text("Apply") }
                }
                if (decodedUsn.valid) {
                    Text(
                        "${decodedUsn.collegeName} · ${decodedUsn.branchName} · Batch ${decodedUsn.batch}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Semester Selector & Subject List
        SectionCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Semester $selectedSem Subjects", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(String.format(Locale.US, "SGPA %.2f (%.1f cr)", sgpa, semCredits), style = MaterialTheme.typography.labelLarge, color = Indigo600)
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..8).forEach { s ->
                        FilterChip(selected = selectedSem == s, onClick = { selectedSem = s }, label = { Text("Sem $s") })
                    }
                }
                subjects.forEach { sub ->
                    val total = (sub.cieMarks ?: 0) + (sub.seeMarks ?: 0)
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${sub.code} · ${sub.name}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text("CIE ${sub.cieMarks ?: "-"} + SEE ${sub.seeMarks ?: "-"} = $total · ${sub.credits} cr · Grade ${sub.gradeLetter ?: "-"} (${sub.gradePoint ?: "-"})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onDeleteSubject(selectedSem, sub.id) }) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete subject", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                    HorizontalDivider()
                }
                if (subjects.isEmpty()) {
                    OutlinedButton(onClick = {
                        onImportSubjects(selectedSem, VtuEngine.defaultSubjectsForSemester(selectedSem), null, null)
                    }) { Text("Load Default Sem $selectedSem Subjects") }
                }

                Text("Add Subject", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = subCode, onValueChange = { subCode = it.uppercase() }, label = { Text("Code") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = subCredits, onValueChange = { subCredits = it }, label = { Text("Cr") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(0.6f))
                }
                OutlinedTextField(value = subName, onValueChange = { subName = it }, label = { Text("Subject Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = subCie, onValueChange = { subCie = it }, label = { Text("CIE /50") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = subSee, onValueChange = { subSee = it }, label = { Text("SEE /50") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    Button(onClick = {
                        if (subCode.isNotBlank()) {
                            val cie = (subCie.toIntOrNull() ?: 0).coerceIn(0, 50)
                            val see = (subSee.toIntOrNull() ?: 0).coerceIn(0, 50)
                            val (gl, gp) = VtuEngine.gradeFromTotalMarks((cie + see).toDouble(), profile.scheme)
                            onAddOrUpdateSubject(
                                selectedSem,
                                VtuSubjectRecord(
                                    id = "sub-${subCode.trim()}-${System.currentTimeMillis() % 10000}",
                                    code = subCode.trim(),
                                    name = subName.trim().ifBlank { subCode.trim() },
                                    credits = subCredits.toDoubleOrNull() ?: 3.0,
                                    cieMarks = cie,
                                    seeMarks = see,
                                    gradeLetter = gl,
                                    gradePoint = gp
                                )
                            )
                            subCode = ""; subName = ""
                        }
                    }) { Text("Add") }
                }
            }
        }

        // Paste Result Text Parser
        SectionCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Import Pasted VTU Result", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = pasteText,
                    onValueChange = { pasteText = it },
                    placeholder = { Text("Paste lines like: BCS301 Mathematics 44 42 P") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        val parsed = VtuEngine.parseVtuResultText(pasteText, profile.scheme)
                        if (parsed.extractedSubjects.isNotEmpty()) {
                            onImportSubjects(parsed.extractedSem ?: selectedSem, parsed.extractedSubjects, parsed.extractedStudentName, parsed.extractedUsn)
                            pasteText = ""
                        }
                    },
                    enabled = pasteText.isNotBlank()
                ) { Text("Parse & Import") }
            }
        }

        // CIE -> SEE Target Calculator
        SectionCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("CIE → SEE Grade Targets", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = cieTargetInput,
                    onValueChange = { cieTargetInput = it },
                    label = { Text("Your CIE Marks (out of 50)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    if (cieBreakdown.cieEligible) "Eligible for SEE · Need ${cieBreakdown.minSeeToPass}/50 to pass"
                    else "Below minimum CIE eligibility (20/50)",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (cieBreakdown.cieEligible) Emerald600 else Rose600
                )
                cieBreakdown.targets.forEach { t ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${t.grade} (${t.points} pts)", fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodySmall)
                        Text(
                            if (t.achievable) "SEE ${t.neededSee50}/50 (${t.neededSee100}/100)" else "Not reachable",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (t.achievable) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun VtuAttendanceSection(
    profile: VtuProfile,
    onUpdateThreshold: (Int) -> Unit,
    onMarkAttendance: (Int, String, Int, Int) -> Unit
) {
    val sem = profile.semesters.firstOrNull { it.semesterNumber == profile.currentSemester } ?: profile.semesters.firstOrNull()
    val threshold = profile.attendanceThreshold

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Threshold:", style = MaterialTheme.typography.labelLarge)
            FilterChip(selected = threshold == 85, onClick = { onUpdateThreshold(85) }, label = { Text("85% VTU") })
            FilterChip(selected = threshold == 75, onClick = { onUpdateThreshold(75) }, label = { Text("75% Min") })
        }

        if (sem == null || sem.subjects.isEmpty()) {
            SectionCard { Text("Add subjects in the Calculator tab to track attendance.") }
        } else {
            sem.subjects.forEach { sub ->
                val rep = VtuEngine.calculateAttendanceReport(sub.attendedClasses, sub.totalClasses, threshold)
                val color = when (rep.status) {
                    "danger" -> Rose600
                    "warning" -> Amber500
                    else -> Emerald600
                }
                SectionCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${sub.code} · ${sub.name}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text("${sub.attendedClasses} / ${sub.totalClasses} classes", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(String.format(Locale.US, "%.1f%%", rep.percentage), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = color)
                        }
                        LinearProgressIndicator(
                            progress = { (rep.percentage / 100.0).toFloat().coerceIn(0f, 1f) },
                            color = color,
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(999.dp))
                        )
                        Text(
                            text = when {
                                rep.status == "safe" && rep.classesCanBunk > 0 -> "Safe · You can miss ${rep.classesCanBunk} classes"
                                rep.status == "safe" -> "Safe · On threshold edge"
                                rep.reachable && rep.classesToAttend != null -> "Attend next ${rep.classesToAttend} classes to reach $threshold%"
                                else -> "Threshold unreachable with regular classes"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = color
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onMarkAttendance(sem.semesterNumber, sub.id, 1, 1) }, modifier = Modifier.weight(1f)) {
                                Text("+ Attended")
                            }
                            OutlinedButton(onClick = { onMarkAttendance(sem.semesterNumber, sub.id, 0, 1) }, modifier = Modifier.weight(1f)) {
                                Text("+ Missed")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VtuCheckSection(profile: VtuProfile) {
    val (cgpa, _, pct) = remember(profile.semesters) { VtuEngine.calculateCumulativeCgpa(profile.semesters) }
    val ranking = remember(cgpa, profile.usn) {
        VtuSyncCatalog.calculateRanking(cgpa, profile.usn.takeLast(3))
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Class & University Standing", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("Estimated from your CGPA (${String.format(Locale.US, "%.2f", cgpa)} / ${String.format(Locale.US, "%.1f%%", pct)}) against illustrative VTU cohort distributions.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("#${ranking.classRank}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Indigo600)
                        Text("Class Rank of ${ranking.classTotal}", style = MaterialTheme.typography.labelSmall)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("${ranking.percentile}%", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Emerald600)
                        Text("University Rank ~#${ranking.universityRank}", style = MaterialTheme.typography.labelSmall)
                    }
                }
                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                    Text(ranking.performanceDelta, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp), color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
                Text("College Avg: ${ranking.collegeAverageCgpa} · University Top: ${ranking.universityTopCgpa}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun VtuLearnSection() {
    var subTab by remember { mutableStateOf("syllabus") }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = subTab == "syllabus", onClick = { subTab = "syllabus" }, label = { Text("Syllabus") })
            FilterChip(selected = subTab == "pyq", onClick = { subTab = "pyq" }, label = { Text("PYQs") })
            FilterChip(selected = subTab == "notes", onClick = { subTab = "notes" }, label = { Text("Topper Notes") })
        }
        when (subTab) {
            "syllabus" -> VtuSyncCatalog.syllabusList.forEach { syl ->
                SectionCard {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${syl.code} · ${syl.name}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("${syl.scheme} Scheme · ${syl.branch} · Sem ${syl.semester} · ${syl.credits} credits", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        syl.modules.forEach { m ->
                            Text("M${m.moduleNumber}: ${m.title} (${m.hours}h)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                        }
                        if (syl.textbooks.isNotEmpty()) {
                            Text("Books: ${syl.textbooks.joinToString("; ")}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            "pyq" -> VtuSyncCatalog.pyqList.forEach { pyq ->
                SectionCard {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${pyq.subjectCode} · ${pyq.examSession}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("${pyq.type} · ${pyq.difficulty} · ${if (pyq.hasSolutions) "Solved" else "Paper only"}", style = MaterialTheme.typography.labelSmall, color = Emerald600)
                        Text("Frequent: ${pyq.frequentTopics.joinToString(" • ")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            else -> VtuSyncCatalog.resources.forEach { res ->
                SectionCard {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(res.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("${res.subjectCode} · ${res.category} · ★ ${res.rating} · ${res.fileSize}", style = MaterialTheme.typography.labelSmall, color = Indigo600)
                        Text(res.highlight, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun VtuConnectSection() {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Campus Fests & Hackathons", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        VtuSyncCatalog.campusEvents.forEach { ev ->
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(ev.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("${ev.college}, ${ev.city} · ${ev.date}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Text(ev.highlights.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ev.url))) }
                    }) {
                        Text("Open Official Portal")
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.padding(start = 4.dp))
                    }
                }
            }
        }
        Text("Internships & Fellowships", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        VtuSyncCatalog.opportunities.forEach { op ->
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${op.role} · ${op.company}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("${op.location} · ${op.stipend} · Min CGPA ${op.minCgpa}", style = MaterialTheme.typography.labelSmall, color = Emerald600)
                    Text(op.tags.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Text("Student Communities", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        VtuSyncCatalog.communities.forEach { c ->
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(c.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("${c.membersCount} · ${c.activeThreads} active threads", style = MaterialTheme.typography.labelSmall, color = Indigo600)
                    Text("Trending: ${c.trendingTopic}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
