package com.aistudio.lifetrackhub.domain

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class SchemeGradeRule(
    val letter: String,
    val points: Int,
    val minMarks: Int,
    val maxMarks: Int
)

data class VtuSchemeConfig(
    val scheme: String,
    val name: String,
    val grades: List<SchemeGradeRule>,
    val minSeeTheory: Int = 18,
    val minTotalPercent: Int = 40,
    val minCieTheory: Int = 20
)

data class VtuAttendanceReport(
    val percentage: Double,
    val status: String, // safe, warning, danger
    val classesCanBunk: Int,
    val classesToAttend: Int?,
    val reachable: Boolean,
    val threshold: Int
)

data class SeeTarget(
    val grade: String,
    val points: Int,
    val neededSee50: Int,
    val neededSee100: Int,
    val achievable: Boolean
)

data class SeeTargetBreakdown(
    val cie: Int,
    val cieEligible: Boolean,
    val minSeeToPass: Int,
    val targets: List<SeeTarget>
)

data class DecodedUsn(
    val valid: Boolean,
    val usn: String,
    val regionName: String = "",
    val collegeCode: String = "",
    val collegeName: String = "",
    val admissionYear: Int? = null,
    val batch: String = "",
    val branchCode: String = "",
    val branchName: String = "",
    val estimatedScheme: String = "2022",
    val rollNumber: String = ""
)

data class ParsedVtuResult(
    val extractedSubjects: List<VtuSubjectRecord>,
    val skippedCount: Int,
    val schemeWarning: String? = null,
    val extractedUsn: String? = null,
    val extractedSem: Int? = null,
    val extractedStudentName: String? = null
)

object VtuEngine {
    val SCHEMES = listOf("2022", "2021", "2018")

    val BRANCHES = listOf(
        "Computer Science & Engg (CSE)",
        "Information Science & Engg (ISE)",
        "Artificial Intelligence & ML (AIML)",
        "Electronics & Communication (ECE)",
        "Electrical & Electronics (EEE)",
        "Mechanical Engineering (ME)",
        "Civil Engineering (CV)"
    )

    private val SCHEME_CONFIGS: Map<String, VtuSchemeConfig> = mapOf(
        "2022" to VtuSchemeConfig(
            scheme = "2022",
            name = "VTU 2022 Scheme (CBCS)",
            grades = listOf(
                SchemeGradeRule("O", 10, 90, 100),
                SchemeGradeRule("A+", 9, 80, 89),
                SchemeGradeRule("A", 8, 70, 79),
                SchemeGradeRule("B+", 7, 60, 69),
                SchemeGradeRule("B", 6, 55, 59),
                SchemeGradeRule("C", 5, 50, 54),
                SchemeGradeRule("P", 4, 40, 49),
                SchemeGradeRule("F", 0, 0, 39)
            )
        ),
        "2021" to VtuSchemeConfig(
            scheme = "2021",
            name = "VTU 2021 Scheme (CBCS)",
            grades = listOf(
                SchemeGradeRule("S", 10, 90, 100),
                SchemeGradeRule("A", 9, 80, 89),
                SchemeGradeRule("B", 8, 70, 79),
                SchemeGradeRule("C", 7, 60, 69),
                SchemeGradeRule("D", 6, 55, 59),
                SchemeGradeRule("E", 4, 40, 54),
                SchemeGradeRule("F", 0, 0, 39)
            )
        ),
        "2018" to VtuSchemeConfig(
            scheme = "2018",
            name = "VTU 2018 Scheme (CBCS)",
            grades = listOf(
                SchemeGradeRule("S+", 10, 90, 100),
                SchemeGradeRule("S", 9, 80, 89),
                SchemeGradeRule("A", 8, 70, 79),
                SchemeGradeRule("B", 7, 60, 69),
                SchemeGradeRule("C", 6, 50, 59),
                SchemeGradeRule("D", 5, 45, 49),
                SchemeGradeRule("E", 4, 40, 44),
                SchemeGradeRule("F", 0, 0, 39)
            )
        )
    )

    val COLLEGE_MAP = mapOf(
        "MS" to "Ramaiah Institute of Technology, Bengaluru",
        "RV" to "RV College of Engineering, Bengaluru",
        "BM" to "BMS College of Engineering, Bengaluru",
        "BY" to "BMS Institute of Technology & Management, Bengaluru",
        "DS" to "Dayananda Sagar College of Engineering, Bengaluru",
        "SI" to "Siddaganga Institute of Technology, Tumakuru",
        "PE" to "PES Institute of Technology / PES University",
        "MV" to "Sir M. Visvesvaraya Institute of Technology, Bengaluru",
        "NH" to "New Horizon College of Engineering, Bengaluru",
        "CR" to "CMR Institute of Technology, Bengaluru",
        "RN" to "RNS Institute of Technology, Bengaluru",
        "NE" to "National Institute of Engineering, Mysuru",
        "SJ" to "SJCE / JSS Science & Technology University, Mysuru",
        "KL" to "KLE Technological University, Belagavi",
        "SD" to "SDM College of Engineering & Technology, Dharwad",
        "KA" to "KLS Gogte Institute of Tech, Belagavi"
    )

    val BRANCH_MAP = mapOf(
        "CS" to "Computer Science & Engg (CSE)",
        "IS" to "Information Science & Engg (ISE)",
        "AI" to "Artificial Intelligence & ML (AIML)",
        "AD" to "Artificial Intelligence & Data Science (AIDS)",
        "EC" to "Electronics & Communication (ECE)",
        "EE" to "Electrical & Electronics (EEE)",
        "ME" to "Mechanical Engineering (ME)",
        "CV" to "Civil Engineering (CV)",
        "CD" to "Computer Science & Design (CSD)",
        "CY" to "Cyber Security (CY)"
    )

    fun getSchemeConfig(scheme: String?): VtuSchemeConfig =
        SCHEME_CONFIGS[scheme] ?: SCHEME_CONFIGS.getValue("2022")

    fun gradeFromTotalMarks(totalMarks100: Double, scheme: String? = "2022"): Pair<String, Int> {
        val rounded = totalMarks100.roundToInt()
        val cfg = getSchemeConfig(scheme)
        for (g in cfg.grades) {
            if (rounded >= g.minMarks) return g.letter to g.points
        }
        return "F" to 0
    }

    /** Official VTU formula: Percentage (%) = (CGPA - 0.75) * 10 */
    fun cgpaToPercentage(cgpa: Double): Double {
        if (cgpa <= 0.0) return 0.0
        val pct = (cgpa - 0.75) * 10.0
        return ((pct.coerceIn(0.0, 100.0)) * 100.0).roundToInt() / 100.0
    }

    fun degreeClassTitle(cgpa: Double): String = when {
        cgpa >= 7.75 -> "First Class with Distinction (FCD)"
        cgpa >= 6.75 -> "First Class (FC)"
        cgpa >= 5.75 -> "Second Class (SC)"
        cgpa >= 4.0 -> "Pass Class"
        else -> "Needs Improvement / Arrear"
    }

    fun calculateSgpa(subjects: List<VtuSubjectRecord>, scheme: String? = "2022"): Pair<Double, Double> {
        val cfg = getSchemeConfig(scheme)
        var totalCredits = 0.0
        var totalPoints = 0.0
        for (s in subjects) {
            if (s.credits <= 0.0) continue
            val gp: Int = if (s.cieMarks != null || s.seeMarks != null) {
                val cie = s.cieMarks ?: 0
                val see = s.seeMarks ?: 0
                val total = cie + see
                if (see < cfg.minSeeTheory || total < cfg.minTotalPercent) 0
                else s.gradePoint ?: gradeFromTotalMarks(total.toDouble(), scheme).second
            } else {
                s.gradePoint ?: continue
            }
            totalCredits += s.credits
            totalPoints += s.credits * gp
        }
        val sgpa = if (totalCredits > 0.0) ((totalPoints / totalCredits) * 100.0).roundToInt() / 100.0 else 0.0
        return sgpa to totalCredits
    }

    /** Per VTU 2021-22 rules, CGPA excludes F-grade (0-point) courses until cleared. */
    fun calculateCumulativeCgpa(semesters: List<VtuSemesterData>): Triple<Double, Double, Double> {
        var passedCredits = 0.0
        var weightedPoints = 0.0
        for (sem in semesters) {
            val cfg = getSchemeConfig(sem.scheme)
            if (sem.subjects.isNotEmpty()) {
                for (sub in sem.subjects) {
                    if (sub.credits <= 0.0) continue
                    val gp = sub.gradePoint ?: if (sub.cieMarks != null || sub.seeMarks != null) {
                        val see = sub.seeMarks ?: 0
                        val total = (sub.cieMarks ?: 0) + see
                        if (see < cfg.minSeeTheory || total < cfg.minTotalPercent) 0
                        else gradeFromTotalMarks(total.toDouble(), sem.scheme).second
                    } else null
                    if (gp != null && gp > 0) {
                        passedCredits += sub.credits
                        weightedPoints += sub.credits * gp
                    }
                }
            } else if ((sem.sgpa ?: 0.0) > 0.0 && (sem.totalCredits ?: 0.0) > 0.0) {
                val cr = sem.totalCredits ?: 0.0
                passedCredits += cr
                weightedPoints += cr * (sem.sgpa ?: 0.0)
            }
        }
        val cgpa = if (passedCredits > 0.0) ((weightedPoints / passedCredits) * 100.0).roundToInt() / 100.0 else 0.0
        return Triple(cgpa, passedCredits, cgpaToPercentage(cgpa))
    }

    fun calculateAttendanceReport(attended: Int, total: Int, threshold: Int = 85): VtuAttendanceReport {
        if (total <= 0) {
            return VtuAttendanceReport(100.0, "safe", 0, 0, true, threshold)
        }
        val rawPct = (attended.toDouble() / total.toDouble()) * 100.0
        val roundedPct = (rawPct * 10.0).roundToInt() / 10.0
        val status = when {
            rawPct < 75.0 -> "danger"
            rawPct < threshold.toDouble() -> "warning"
            else -> "safe"
        }
        val canBunk = if (rawPct >= threshold.toDouble() && threshold > 0) {
            max(0, floor((attended * 100.0) / threshold.toDouble() - total).toInt())
        } else 0

        var needed: Int? = 0
        var reachable = true
        if (rawPct < threshold.toDouble()) {
            if (threshold >= 100 && attended < total) {
                reachable = false; needed = null
            } else {
                val num = threshold * total - 100 * attended
                val den = 100 - threshold
                val count = if (den > 0) max(0, ceil(num.toDouble() / den.toDouble()).toInt()) else 0
                if (count > 500) {
                    reachable = false; needed = null
                } else {
                    needed = count
                }
            }
        }
        return VtuAttendanceReport(roundedPct, status, canBunk, needed, reachable, threshold)
    }

    fun calculateSeeTargets(cieOutOf50: Int, scheme: String? = "2022"): SeeTargetBreakdown {
        val cfg = getSchemeConfig(scheme)
        val cie = cieOutOf50.coerceIn(0, 50)
        val cieEligible = cie >= cfg.minCieTheory
        val minSeeToPass = max(cfg.minSeeTheory, max(0, cfg.minTotalPercent - cie)).coerceAtMost(50)
        val targets = cfg.grades.filter { it.letter != "F" }.map { g ->
            val neededRaw = max(cfg.minSeeTheory, g.minMarks - cie)
            val achievable = neededRaw <= 50
            val clamped = min(50, max(cfg.minSeeTheory, neededRaw))
            SeeTarget(g.letter, g.points, clamped, clamped * 2, achievable)
        }
        return SeeTargetBreakdown(cie, cieEligible, minSeeToPass, targets)
    }

    fun decodeUsn(raw: String): DecodedUsn {
        val cleaned = raw.trim().uppercase()
        val match = Regex("^([1-4])([A-Z]{2})([0-9]{2})([A-Z]{2,3})([0-9]{3})$").matchEntire(cleaned)
            ?: return DecodedUsn(valid = false, usn = cleaned)
        val (reg, coll, yrStr, br, roll) = match.destructured
        val yr = yrStr.toIntOrNull() ?: 22
        val fullYear = 2000 + yr
        val estScheme = when {
            yr >= 22 -> "2022"
            yr == 21 -> "2021"
            else -> "2018"
        }
        val region = when (reg) {
            "1" -> "Belagavi / Bengaluru North"
            "2" -> "Belagavi / Mysuru"
            "3" -> "Bengaluru South / Tumakuru"
            "4" -> "Kalaburagi Region"
            else -> "VTU Karnataka"
        }
        return DecodedUsn(
            valid = true,
            usn = cleaned,
            regionName = region,
            collegeCode = coll,
            collegeName = COLLEGE_MAP[coll] ?: "VTU Affiliated College ($coll)",
            admissionYear = fullYear,
            batch = "$fullYear - ${fullYear + 4}",
            branchCode = br,
            branchName = BRANCH_MAP[br] ?: "Engineering ($br)",
            estimatedScheme = estScheme,
            rollNumber = roll
        )
    }

    fun lookupPreseededStudent(usnRaw: String): VtuProfile? {
        val usn = usnRaw.trim().uppercase()
        return when (usn) {
            "1MS22CS084" -> VtuProfile(
                usn = "1MS22CS084",
                studentName = "Rahul Sharma",
                fatherName = "Manoj Sharma",
                collegeCode = "MS",
                collegeName = "Ramaiah Institute of Technology, Bengaluru",
                branchCode = "CS",
                branch = "Computer Science & Engg (CSE)",
                scheme = "2022",
                admissionYear = 2022,
                batch = "2022 - 2026",
                currentSemester = 3,
                targetCgpa = 9.0,
                attendanceThreshold = 85,
                rankInClass = 8,
                lastSyncedAt = System.currentTimeMillis(),
                semesters = listOf(
                    VtuSemesterData(
                        semesterNumber = 3,
                        scheme = "2022",
                        branch = "Computer Science & Engg (CSE)",
                        subjects = defaultSubjectsForSemester(3)
                    )
                )
            )
            "1RV21EC015" -> VtuProfile(
                usn = "1RV21EC015",
                studentName = "Sneha Kulkarni",
                fatherName = "Ramesh Kulkarni",
                collegeCode = "RV",
                collegeName = "RV College of Engineering, Bengaluru",
                branchCode = "EC",
                branch = "Electronics & Communication (ECE)",
                scheme = "2021",
                admissionYear = 2021,
                batch = "2021 - 2025",
                currentSemester = 4,
                targetCgpa = 9.25,
                attendanceThreshold = 85,
                rankInClass = 3,
                lastSyncedAt = System.currentTimeMillis(),
                semesters = listOf(
                    VtuSemesterData(
                        semesterNumber = 4,
                        scheme = "2021",
                        branch = "Electronics & Communication (ECE)",
                        subjects = listOf(
                            VtuSubjectRecord("vtu-ec41", "21MAT41", "Complex Analysis & Numerical Methods", 3.0, 49, 47, 10, "S", 38, 40),
                            VtuSubjectRecord("vtu-ec42", "21EC42", "Signals and Systems", 4.0, 48, 45, 10, "S", 36, 40),
                            VtuSubjectRecord("vtu-ec43", "21EC43", "Microcontroller & Embedded Systems", 4.0, 46, 44, 10, "S", 35, 42),
                            VtuSubjectRecord("vtu-ec44", "21ECL45", "Microcontroller Lab", 1.5, 50, 49, 10, "S", 14, 14)
                        )
                    )
                )
            )
            "1BM23AI045" -> VtuProfile(
                usn = "1BM23AI045",
                studentName = "Aditya Rao",
                fatherName = "Srinivas Rao",
                collegeCode = "BM",
                collegeName = "BMS College of Engineering, Bengaluru",
                branchCode = "AI",
                branch = "Artificial Intelligence & ML (AIML)",
                scheme = "2022",
                admissionYear = 2023,
                batch = "2023 - 2027",
                currentSemester = 3,
                targetCgpa = 9.0,
                attendanceThreshold = 85,
                rankInClass = 6,
                lastSyncedAt = System.currentTimeMillis(),
                semesters = listOf(
                    VtuSemesterData(
                        semesterNumber = 3,
                        scheme = "2022",
                        branch = "Artificial Intelligence & ML (AIML)",
                        subjects = defaultSubjectsForSemester(3)
                    )
                )
            )
            else -> null
        }
    }

    fun parseVtuResultText(text: String, scheme: String = "2022"): ParsedVtuResult {
        val cfg = getSchemeConfig(scheme)
        val extracted = mutableListOf<VtuSubjectRecord>()
        var skipped = 0
        var hasOutOfRange = false
        val usn = Regex("([1-4][A-Z]{2}[0-9]{2}[A-Z]{2,3}[0-9]{3})", RegexOption.IGNORE_CASE)
            .find(text)?.value?.uppercase()
        val sem = Regex("semester\\s*[:\\-]?\\s*([1-8])", RegexOption.IGNORE_CASE)
            .find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val name = Regex("(?:Student\\s*Name|Candidate\\s*Name|Name)\\s*[:\\-]?\\s*([A-Za-z .]{3,40})", RegexOption.IGNORE_CASE)
            .find(text)?.groupValues?.getOrNull(1)?.trim()

        val codeRegex = Regex("\\b([0-9]{2}[A-Z]{2,4}[0-9]{2,3}|B[A-Z]{2,4}[0-9]{2,3}|[A-Z]{2,4}[0-9]{2,3})\\b", RegexOption.IGNORE_CASE)
        val numRegex = Regex("\\b\\d{1,3}\\b")

        for (rawLine in text.lineSequence()) {
            val line = rawLine.trim()
            if (line.isBlank()) continue
            val match = codeRegex.find(line) ?: continue
            val code = match.value.uppercase()
            val after = line.substring(match.range.last + 1)
            val nums = numRegex.findAll(after).mapNotNull { it.value.toIntOrNull() }.filter { it in 0..100 }.toList()
            if (nums.size < 2) {
                skipped++
                continue
            }
            val cie = nums[0]
            val see = nums[1]
            if (cie > 50 || see > 50) hasOutOfRange = true
            val isLab = code.contains("L") || line.contains("lab", ignoreCase = true)
            val credits = if (isLab) 1.5 else 4.0
            val cleanName = after
                .replace(numRegex, "")
                .replace(Regex("\\b(P|F|PASS|FAIL|AB)\\b", RegexOption.IGNORE_CASE), "")
                .replace(Regex("[\\t|\\-,]"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
                .ifBlank { "Course $code" }
            val total = cie + see
            val failed = see < cfg.minSeeTheory || total < cfg.minTotalPercent
            val grade = if (failed) "F" to 0 else gradeFromTotalMarks(total.toDouble(), scheme)
            extracted.add(
                VtuSubjectRecord(
                    id = DateUtils.newId("vtu-$code"),
                    code = code,
                    name = cleanName,
                    credits = credits,
                    cieMarks = cie,
                    seeMarks = see,
                    gradeLetter = grade.first,
                    gradePoint = grade.second,
                    attendedClasses = 0,
                    totalClasses = 0
                )
            )
        }
        return ParsedVtuResult(
            extractedSubjects = extracted,
            skippedCount = skipped,
            schemeWarning = if (hasOutOfRange) "Some marks exceed 50. Please verify before finalizing SGPA." else null,
            extractedUsn = usn,
            extractedSem = sem,
            extractedStudentName = name
        )
    }

    fun defaultSubjectsForSemester(semester: Int): List<VtuSubjectRecord> = when (semester) {
        3 -> listOf(
            VtuSubjectRecord("vtu-301", "BCS301", "Mathematics for Computer Science", 4.0, 44, 42, 9, "A+", 39, 42),
            VtuSubjectRecord("vtu-302", "BCS302", "Digital Design & Computer Org.", 4.0, 38, 39, 8, "A", 33, 40),
            VtuSubjectRecord("vtu-303", "BCS303", "Operating Systems", 4.0, 43, 44, 9, "A+", 35, 38),
            VtuSubjectRecord("vtu-304", "BCS304", "Data Structures and Applications", 3.0, 42, 41, 9, "A+", 32, 36),
            VtuSubjectRecord("vtu-305", "BCSL305", "Data Structures Laboratory", 1.5, 49, 48, 10, "O", 12, 12),
            VtuSubjectRecord("vtu-306", "BCSE306", "OOP with Java", 3.0, 41, 37, 8, "A", 26, 32),
            VtuSubjectRecord("vtu-307", "BNSK307", "Social Connect & Responsibility", 1.0, 48, 48, 10, "O", 10, 10)
        )
        5 -> listOf(
            VtuSubjectRecord("vtu-501", "BCS501", "Software Engg & Project Mgmt", 3.0, 42, 41, 9, "A+", 32, 36),
            VtuSubjectRecord("vtu-502", "BCS502", "Computer Networks", 4.0, 40, 42, 9, "A+", 38, 48),
            VtuSubjectRecord("vtu-503", "BCS503", "Theory of Computation", 4.0, 44, 43, 9, "A+", 42, 46),
            VtuSubjectRecord("vtu-504", "BCSL504", "Computer Networks Laboratory", 1.0, 48, 47, 10, "O", 14, 15),
            VtuSubjectRecord("vtu-505", "BCS515A", "Cloud Computing Elective", 3.0, 39, 38, 8, "A", 24, 35)
        )
        else -> listOf(
            VtuSubjectRecord("vtu-${semester}01", "ESC${semester}01", "Core Engineering Subject I", 4.0, 40, 40, 9, "A+", 32, 36),
            VtuSubjectRecord("vtu-${semester}02", "PCC${semester}02", "Core Engineering Subject II", 4.0, 42, 43, 9, "A+", 34, 36),
            VtuSubjectRecord("vtu-${semester}03", "PEC${semester}03", "Professional Elective", 3.0, 38, 38, 8, "A", 28, 32),
            VtuSubjectRecord("vtu-${semester}04", "LAB${semester}04", "Core Engineering Lab", 1.5, 47, 48, 10, "O", 12, 12)
        )
    }

    fun initialProfile(): VtuProfile {
        val sem3Subjects = defaultSubjectsForSemester(3)
        val (sgpa, totalCredits) = calculateSgpa(sem3Subjects, "2022")
        return VtuProfile(
            usn = "1MS22CS084",
            studentName = "Student",
            collegeCode = "MS",
            collegeName = "Ramaiah Institute of Technology, Bengaluru",
            branchCode = "CS",
            branch = "Computer Science & Engg (CSE)",
            scheme = "2022",
            currentSemester = 3,
            admissionYear = 2022,
            batch = "2022 - 2026",
            targetCgpa = 8.5,
            attendanceThreshold = 85,
            semesters = listOf(
                VtuSemesterData(
                    semesterNumber = 3,
                    scheme = "2022",
                    branch = "Computer Science & Engg (CSE)",
                    subjects = sem3Subjects,
                    sgpa = sgpa,
                    totalCredits = totalCredits
                )
            )
        )
    }
}
