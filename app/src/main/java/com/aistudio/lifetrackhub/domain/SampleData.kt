package com.aistudio.lifetrackhub.domain

data class NoteCategoryOption(val id: String, val label: String)

data class TaskTemplateTask(
    val title: String,
    val description: String = "",
    val category: String,
    val priority: String,
    val estimatedMinutes: Int,
    val subtasks: List<String>,
    val tags: List<String>
)

data class TaskTemplate(
    val id: String,
    val name: String,
    val description: String,
    val category: String,
    val priority: String,
    val tasks: List<TaskTemplateTask>
)

object SampleData {
    val DEFAULT_NOTE_CATEGORIES = listOf(
        NoteCategoryOption("Formulas", "Formulas & Math"),
        NoteCategoryOption("Study", "Study & Exams"),
        NoteCategoryOption("Ideas", "Ideas"),
        NoteCategoryOption("Checklist", "Checklist"),
        NoteCategoryOption("Finance", "Finance & Life"),
        NoteCategoryOption("General", "General")
    )

    const val MAX_NOTE_CATEGORY_LENGTH = 24

    fun noteCategoriesFor(notes: List<QuickNote>): List<NoteCategoryOption> {
        val result = DEFAULT_NOTE_CATEGORIES.toMutableList()
        val seen = DEFAULT_NOTE_CATEGORIES.map { it.id.lowercase() }.toMutableSet()
        for (note in notes) {
            val trimmed = note.category.trim()
            if (trimmed.isNotEmpty() && seen.add(trimmed.lowercase())) {
                result.add(NoteCategoryOption(trimmed, trimmed))
            }
        }
        return result
    }

    val TASK_TEMPLATES = listOf(
        TaskTemplate(
            id = "exam-mastery-sprint",
            name = "Academic Exam Prep Sprint",
            description = "Structured 3-step preparation cycle for university midterms and finals.",
            category = "study",
            priority = "urgent",
            tasks = listOf(
                TaskTemplateTask(
                    title = "Review Course Syllabus & Blueprint Weightage",
                    description = "Map high-weightage modules, identify weak topics, and gather formula sheets.",
                    category = "study",
                    priority = "high",
                    estimatedMinutes = 45,
                    subtasks = listOf(
                        "Highlight top 3 recurring module topics",
                        "Consolidate handwritten formula cheat-sheet",
                        "Bookmark tricky theorem proofs"
                    ),
                    tags = listOf("study", "examprep", "revision")
                ),
                TaskTemplateTask(
                    title = "Solve Past 3 Years University Question Papers",
                    description = "Timed practice on previous examination questions under test conditions.",
                    category = "study",
                    priority = "urgent",
                    estimatedMinutes = 90,
                    subtasks = listOf(
                        "Attempt 2023 SEE question paper Section A & B",
                        "Check marking scheme against self-solutions",
                        "Redo missed numerical questions"
                    ),
                    tags = listOf("study", "pyq", "practice")
                ),
                TaskTemplateTask(
                    title = "Conduct Final Mock Test & Fast Recap",
                    description = "Rapid flashcard review and summary memory retrieval.",
                    category = "study",
                    priority = "high",
                    estimatedMinutes = 60,
                    subtasks = listOf(
                        "Review all module 1-5 definitions",
                        "Practice 2 complex derivation diagrams",
                        "Pack exam hall essentials (calculator, ID card, admit pass)"
                    ),
                    tags = listOf("study", "mocktest")
                )
            )
        ),
        TaskTemplate(
            id = "weekly-sunday-reset",
            name = "Weekly Productivity Reset",
            description = "Clear cognitive backlog, organize calendar, and review finances.",
            category = "personal",
            priority = "medium",
            tasks = listOf(
                TaskTemplateTask(
                    title = "Zero Out Digital Inboxes & Class Portals",
                    description = "Archive emails, check assignments due this week, clear downloads.",
                    category = "personal",
                    priority = "medium",
                    estimatedMinutes = 30,
                    subtasks = listOf(
                        "Check college portal / LMS announcements",
                        "Clear inbox to 0 unread messages",
                        "Organize files into folders"
                    ),
                    tags = listOf("reset", "inboxzero")
                ),
                TaskTemplateTask(
                    title = "Weekly Financial Spending Review",
                    description = "Audit expenses, track budget surplus, set savings targets.",
                    category = "finance",
                    priority = "medium",
                    estimatedMinutes = 20,
                    subtasks = listOf(
                        "Log pending offline cash receipts",
                        "Review weekly discretionary budget remaining"
                    ),
                    tags = listOf("finance", "budget")
                ),
                TaskTemplateTask(
                    title = "Schedule Top 3 Priority Milestones for the Week",
                    description = "Time-block deep work sessions before Monday begins.",
                    category = "work",
                    priority = "high",
                    estimatedMinutes = 25,
                    subtasks = listOf(
                        "Identify #1 needle-moving task for the week",
                        "Block 2-hour morning deep work slots"
                    ),
                    tags = listOf("planning", "deepwork")
                )
            )
        ),
        TaskTemplate(
            id = "engineering-project-sprint",
            name = "Software / Project Build Sprint",
            description = "Systematic workflow from architecture to clean deployment.",
            category = "project",
            priority = "high",
            tasks = listOf(
                TaskTemplateTask(
                    title = "System Architecture & Schema Design",
                    description = "Define database entities, API contracts, and wireframes.",
                    category = "project",
                    priority = "high",
                    estimatedMinutes = 60,
                    subtasks = listOf(
                        "Draft database schema tables & relations",
                        "Define REST API contracts",
                        "Create UI component mockups"
                    ),
                    tags = listOf("project", "architecture")
                ),
                TaskTemplateTask(
                    title = "Core Backend Logic & Service Implementation",
                    description = "Build routes, data validation, and unit tests.",
                    category = "project",
                    priority = "urgent",
                    estimatedMinutes = 120,
                    subtasks = listOf(
                        "Implement CRUD repository handlers",
                        "Add payload validation",
                        "Run automated test cases"
                    ),
                    tags = listOf("project", "backend")
                ),
                TaskTemplateTask(
                    title = "Frontend Integration & Production Deployment",
                    description = "Wire state handlers, verify edge cases, and ship.",
                    category = "project",
                    priority = "high",
                    estimatedMinutes = 90,
                    subtasks = listOf(
                        "Connect UI states with services",
                        "Audit responsive layout",
                        "Verify release build"
                    ),
                    tags = listOf("project", "shipping")
                )
            )
        )
    )

    fun emptyData(): UserAppData = UserAppData(
        vtuProfile = VtuEngine.initialProfile(),
        version = 1,
        lastUpdated = 0L
    )

    fun initialData(now: Long = System.currentTimeMillis()): UserAppData {
        val today = DateUtils.todayString()
        val tasks = listOf(
            TaskItem(
                id = "task-1",
                title = "Submit Calculus Assignment 4",
                description = "Finish problems 12 through 20 on multivariable integration.",
                category = "study",
                priority = "high",
                dueDate = DateUtils.offsetDateString(1),
                dueTime = "18:00",
                starred = true,
                estimatedMinutes = 80,
                subtasks = listOf(
                    Subtask("st-1", "Review double integrals theorem", true, 20),
                    Subtask("st-2", "Solve problems 12 to 16", false, 45),
                    Subtask("st-3", "Typeset or scan solutions to PDF", false, 15)
                ),
                createdAt = now - 3_600_000L,
                updatedAt = now - 3_600_000L
            ),
            TaskItem(
                id = "task-2",
                title = "Pay Apartment Electricity & Internet Bill",
                description = "Check billing portal and send transfer before late fee kicks in.",
                category = "finance",
                priority = "urgent",
                dueDate = today,
                dueTime = "20:00",
                estimatedMinutes = 15,
                subtasks = listOf(
                    Subtask("st-4", "Verify meter reading amount", true, 5),
                    Subtask("st-5", "Execute bank online payment", false, 5)
                ),
                createdAt = now - 7_200_000L,
                updatedAt = now - 7_200_000L
            ),
            TaskItem(
                id = "task-3",
                title = "Prepare flashcards for Biology midterm",
                description = "Cellular respiration, photosynthesis cycle, and enzyme kinetics.",
                category = "study",
                priority = "medium",
                dueDate = DateUtils.offsetDateString(2),
                estimatedMinutes = 60,
                subtasks = listOf(
                    Subtask("st-6", "Digest chapter 8 summary", true, 30),
                    Subtask("st-7", "Generate 25 digital flashcards", false, 30)
                ),
                createdAt = now - 14_400_000L,
                updatedAt = now - 14_400_000L
            ),
            TaskItem(
                id = "task-4",
                title = "Grocery restock: Protein, produce, oats",
                description = "Weekly healthy meal-prep essentials.",
                category = "personal",
                priority = "low",
                dueDate = DateUtils.offsetDateString(1),
                completed = true,
                status = "done",
                completedAt = now - 1_800_000L,
                subtasks = listOf(
                    Subtask("st-8", "Check fridge inventory", true, 5),
                    Subtask("st-9", "Buy spinach, paneer, Greek yogurt", true, 25)
                ),
                createdAt = now - 28_800_000L,
                updatedAt = now - 1_800_000L
            )
        )

        val transactions = listOf(
            TransactionItem(
                id = "tx-1",
                title = "Part-time Tutoring Stipend",
                amount = 4500.0,
                type = "income",
                category = "Salary & Wages",
                date = DateUtils.offsetDateString(-2),
                paymentMethod = "Bank Transfer",
                notes = "Bi-weekly calculus tutoring sessions payout",
                createdAt = now - 2 * 86_400_000L,
                updatedAt = now - 2 * 86_400_000L
            ),
            TransactionItem(
                id = "tx-2",
                title = "Monthly Textbooks & Lab Workbook",
                amount = 785.0,
                type = "expense",
                category = "Books & Supplies",
                date = DateUtils.offsetDateString(-3),
                paymentMethod = "Card",
                notes = "Required lab manual for Chemistry",
                createdAt = now - 3 * 86_400_000L,
                updatedAt = now - 3 * 86_400_000L
            ),
            TransactionItem(
                id = "tx-3",
                title = "Weekly Grocery Haul",
                amount = 642.0,
                type = "expense",
                category = "Groceries",
                date = DateUtils.offsetDateString(-1),
                paymentMethod = "UPI",
                notes = "Weekly fresh food supplies",
                createdAt = now - 86_400_000L,
                updatedAt = now - 86_400_000L
            ),
            TransactionItem(
                id = "tx-4",
                title = "Campus Dining Lunch & Coffee",
                amount = 185.0,
                type = "expense",
                category = "Food & Dining",
                date = today,
                paymentMethod = "UPI",
                notes = "Library study session fuel",
                createdAt = now - 10_000_000L,
                updatedAt = now - 10_000_000L
            )
        )

        val exams = listOf(
            ExamReminder(
                id = "exam-1",
                subject = "Data Structures & Algorithms",
                courseCode = "BCS304",
                examDate = DateUtils.offsetDateString(4),
                examTime = "09:00",
                roomOrVenue = "Hall B - Tech Center",
                targetScore = "92% (O)",
                status = "studying",
                topics = listOf(
                    ExamTopic("top-1", "Binary Search Trees & AVL rotations", true),
                    ExamTopic("top-2", "Graph Traversals (BFS, DFS, Dijkstra)", true),
                    ExamTopic("top-3", "Dynamic Programming (Knapsack, Memoization)", false),
                    ExamTopic("top-4", "Hash Table Collisions & Time Complexity", false)
                ),
                createdAt = now - 86_400_000L,
                updatedAt = now - 86_400_000L
            ),
            ExamReminder(
                id = "exam-2",
                subject = "Digital Design & Computer Organization",
                courseCode = "BCS302",
                examDate = DateUtils.offsetDateString(9),
                examTime = "13:30",
                roomOrVenue = "Science Annex 104",
                targetScore = "88% (A+)",
                status = "reviewing",
                topics = listOf(
                    ExamTopic("top-5", "Boolean Algebra & K-Map Reduction", true),
                    ExamTopic("top-6", "Sequential Circuits & Flip-Flops", true),
                    ExamTopic("top-7", "Pipelining & Memory Hierarchy", false)
                ),
                createdAt = now - 2 * 86_400_000L,
                updatedAt = now - 2 * 86_400_000L
            ),
            ExamReminder(
                id = "exam-3",
                subject = "Operating Systems",
                courseCode = "BCS303",
                examDate = DateUtils.offsetDateString(14),
                examTime = "11:00",
                roomOrVenue = "Main Block Room 208",
                targetScore = "90% (O)",
                status = "not_started",
                topics = listOf(
                    ExamTopic("top-8", "CPU Scheduling Algorithms", false),
                    ExamTopic("top-9", "Process Synchronization & Deadlocks", false),
                    ExamTopic("top-10", "Paging & Virtual Memory", false)
                ),
                createdAt = now - 3 * 86_400_000L,
                updatedAt = now - 3 * 86_400_000L
            )
        )

        val habits = listOf(
            HabitItem(
                id = "habit-1",
                name = "Active Study (2+ Hours)",
                category = "Study",
                targetDaysPerWeek = 6,
                completedDates = listOf(
                    DateUtils.offsetDateString(-3),
                    DateUtils.offsetDateString(-2),
                    DateUtils.offsetDateString(-1),
                    today
                ),
                bestStreak = 12,
                createdAt = now - 10 * 86_400_000L,
                updatedAt = now
            ),
            HabitItem(
                id = "habit-2",
                name = "Track Every Rupee Spent",
                category = "Finance",
                targetDaysPerWeek = 7,
                completedDates = listOf(
                    DateUtils.offsetDateString(-2),
                    DateUtils.offsetDateString(-1),
                    today
                ),
                bestStreak = 21,
                createdAt = now - 15 * 86_400_000L,
                updatedAt = now
            ),
            HabitItem(
                id = "habit-3",
                name = "Physical Workout / 7K Steps",
                category = "Health",
                targetDaysPerWeek = 5,
                completedDates = listOf(DateUtils.offsetDateString(-1), today),
                bestStreak = 7,
                createdAt = now - 8 * 86_400_000L,
                updatedAt = now
            ),
            HabitItem(
                id = "habit-4",
                name = "Drink 2 Liters Water",
                category = "Health",
                targetDaysPerWeek = 7,
                completedDates = listOf(DateUtils.offsetDateString(-1), today),
                bestStreak = 14,
                createdAt = now - 12 * 86_400_000L,
                updatedAt = now
            )
        ).map { HabitScoringEngine.recalculate(it) }

        val notes = listOf(
            QuickNote(
                id = "note-1",
                title = "Calculus Integration by Parts Formula",
                content = "∫ u dv = uv - ∫ v du.\nLIATE rule for choosing u:\n- L: Logarithmic\n- I: Inverse trigonometric\n- A: Algebraic\n- T: Trigonometric\n- E: Exponential",
                category = "Formulas",
                pinned = true,
                createdAt = now - 86_400_000L,
                contentUpdatedAt = now - 86_400_000L,
                updatedAt = now - 86_400_000L
            ),
            QuickNote(
                id = "note-2",
                title = "50/30/20 Budgeting Rule",
                content = "- 50% Needs (Rent, utilities, basic groceries)\n- 30% Wants (Dining out, entertainment, shopping)\n- 20% Financial Goals (Emergency savings, tuition fees)",
                category = "Finance",
                pinned = true,
                createdAt = now - 172_800_000L,
                contentUpdatedAt = now - 172_800_000L,
                updatedAt = now - 172_800_000L
            )
        )

        return UserAppData(
            tasks = tasks,
            transactions = transactions,
            budget = BudgetSettings(monthlyBudget = 8000.0, savingsGoal = 2000.0),
            exams = exams,
            habits = habits,
            notes = notes,
            vtuProfile = VtuEngine.initialProfile(),
            lastUpdated = now,
            version = 1
        )
    }
}
