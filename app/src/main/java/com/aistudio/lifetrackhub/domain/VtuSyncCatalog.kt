package com.aistudio.lifetrackhub.domain

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class VtuSyncRanking(
    val classRank: Int,
    val classTotal: Int,
    val universityRank: Int,
    val universityTotal: Int,
    val percentile: Double,
    val collegeAverageCgpa: Double,
    val universityTopCgpa: Double,
    val performanceDelta: String
)

data class VtuSyllabusModule(val moduleNumber: Int, val title: String, val topics: List<String>, val hours: Int)

data class VtuSyllabusItem(
    val id: String,
    val code: String,
    val name: String,
    val scheme: String,
    val branch: String,
    val semester: Int,
    val credits: Int,
    val modules: List<VtuSyllabusModule>,
    val textbooks: List<String>
)

data class VtuPyqItem(
    val id: String,
    val subjectCode: String,
    val subjectName: String,
    val semester: Int,
    val scheme: String,
    val examSession: String,
    val type: String,
    val difficulty: String,
    val hasSolutions: Boolean,
    val downloadCount: Int,
    val frequentTopics: List<String>
)

data class VtuStudyResource(
    val id: String,
    val title: String,
    val subjectCode: String,
    val category: String,
    val author: String,
    val rating: Double,
    val fileSize: String,
    val highlight: String
)

data class VtuCampusEvent(
    val id: String,
    val title: String,
    val college: String,
    val city: String,
    val type: String,
    val date: String,
    val prizePool: String,
    val status: String,
    val url: String,
    val highlights: List<String>
)

data class VtuOpportunity(
    val id: String,
    val role: String,
    val company: String,
    val location: String,
    val stipend: String,
    val type: String,
    val eligibleBranches: List<String>,
    val minCgpa: Double,
    val deadline: String,
    val applyUrl: String,
    val tags: List<String>
)

data class VtuCommunityChannel(
    val id: String,
    val name: String,
    val category: String,
    val membersCount: String,
    val activeThreads: Int,
    val trendingTopic: String
)

object VtuSyncCatalog {
    fun calculateRanking(cgpa: Double, rollStr: String?): VtuSyncRanking {
        val roll = rollStr?.toIntOrNull() ?: 42
        val safeCgpa = (if (cgpa > 0.0) cgpa else 8.5).coerceIn(0.0, 10.0)
        val classTotal = 120 + (roll % 15)
        val classRank = when {
            safeCgpa >= 9.5 -> min(2, max(1, (roll % 2) + 1))
            safeCgpa >= 9.0 -> min(6, max(2, (roll % 5) + 2))
            safeCgpa >= 8.5 -> min(14, max(5, (roll % 8) + 5))
            else -> max(1, ((10.0 - safeCgpa) * 12.0).roundToInt() + (roll % 3))
        }
        val universityTotal = 16850
        val percentile = when {
            safeCgpa >= 9.5 -> 99.85
            safeCgpa >= 9.0 -> 98.2
            safeCgpa >= 8.5 -> 93.4
            safeCgpa >= 8.0 -> 82.5
            safeCgpa >= 7.0 -> 58.0
            else -> max(15.0, (safeCgpa / 10.0) * 60.0)
        }
        val universityRank = max(1, (((100.0 - percentile) / 100.0) * universityTotal).roundToInt())
        val delta = when {
            percentile >= 99.0 -> "Statewide Top 1% · Gold Medalist Contender"
            percentile >= 95.0 -> "Top 5% in VTU Karnataka · Dean's Merit Circle"
            percentile >= 85.0 -> "Top Tier · First Class with Distinction Pace"
            percentile >= 70.0 -> "Consistent First Class Standing"
            else -> "Solid progress · Aim for 8.0+ FCD zone"
        }
        return VtuSyncRanking(
            classRank = classRank,
            classTotal = classTotal,
            universityRank = universityRank,
            universityTotal = universityTotal,
            percentile = ((percentile * 100.0).roundToInt() / 100.0),
            collegeAverageCgpa = 7.42,
            universityTopCgpa = 9.88,
            performanceDelta = delta
        )
    }

    val syllabusList = listOf(
        VtuSyllabusItem(
            "syl-bcs301", "BCS301", "Mathematics for Computer Science", "2022", "CSE", 3, 4,
            listOf(
                VtuSyllabusModule(1, "Random Variables & Probability", listOf("Discrete & continuous RVs", "Binomial, Poisson, Normal distributions"), 8),
                VtuSyllabusModule(2, "Joint Probability & Markov Chains", listOf("Transition matrix", "Steady-state distributions"), 8),
                VtuSyllabusModule(3, "Statistical Inference", listOf("Student t-test", "Chi-square goodness of fit"), 8),
                VtuSyllabusModule(4, "Combinatorics & Recurrence", listOf("Pigeonhole principle", "Generating functions"), 8),
                VtuSyllabusModule(5, "Graph Theory", listOf("Euler & Hamiltonian paths", "Prim & Kruskal MST"), 8)
            ),
            listOf("Erwin Kreyszig, Advanced Engineering Mathematics", "Kenneth H. Rosen, Discrete Mathematics")
        ),
        VtuSyllabusItem(
            "syl-bcs302", "BCS302", "Digital Design & Computer Organization", "2022", "CSE", 3, 4,
            listOf(
                VtuSyllabusModule(1, "Combinational Logic", listOf("K-map & Quine-McCluskey", "MUX, Decoders, Verilog HDL"), 8),
                VtuSyllabusModule(2, "Sequential Circuits", listOf("Flip-flops, Counters", "Mealy & Moore FSM"), 8),
                VtuSyllabusModule(3, "Machine Instructions", listOf("Addressing modes", "RISC vs CISC"), 8),
                VtuSyllabusModule(4, "Processor Arithmetic", listOf("Booth multiplication", "IEEE 754 floating point"), 8),
                VtuSyllabusModule(5, "Memory & I/O", listOf("Cache mapping, TLB", "DMA & interrupts"), 8)
            ),
            listOf("M. Morris Mano, Digital Design", "Hamacher, Computer Organization")
        ),
        VtuSyllabusItem(
            "syl-bcs303", "BCS303", "Operating Systems Principles", "2022", "CSE", 3, 4,
            listOf(
                VtuSyllabusModule(1, "OS Overview & Processes", listOf("Dual-mode & syscalls", "PCB & IPC"), 8),
                VtuSyllabusModule(2, "Threads & CPU Scheduling", listOf("FCFS, SJF, Round Robin", "Multilevel feedback queues"), 8),
                VtuSyllabusModule(3, "Synchronization & Deadlocks", listOf("Semaphores & Monitors", "Banker's Algorithm"), 8),
                VtuSyllabusModule(4, "Memory & Virtual Memory", listOf("Paging & demand paging", "FIFO, LRU, Optimal replacement"), 8),
                VtuSyllabusModule(5, "File Systems & Storage", listOf("Allocation methods", "SCAN / C-SCAN & RAID"), 8)
            ),
            listOf("Silberschatz, Operating System Concepts", "William Stallings, Operating Systems")
        ),
        VtuSyllabusItem(
            "syl-bcs304", "BCS304", "Data Structures and Applications", "2022", "CSE", 3, 3,
            listOf(
                VtuSyllabusModule(1, "Arrays & Stacks", listOf("Dynamic allocation", "Infix to Postfix, Recursion"), 8),
                VtuSyllabusModule(2, "Queues & Linked Lists", listOf("Circular & Priority queues", "Singly, Circular, Doubly LL"), 8),
                VtuSyllabusModule(3, "Trees & BST", listOf("Traversals & threaded trees", "BST operations"), 8),
                VtuSyllabusModule(4, "Balanced Trees & Heaps", listOf("AVL rotations", "Binary heaps & heapify"), 8),
                VtuSyllabusModule(5, "Graphs & Hashing", listOf("BFS & DFS", "Chaining & Linear probing"), 8)
            ),
            listOf("Horowitz & Sahni, Fundamentals of Data Structures in C")
        ),
        VtuSyllabusItem(
            "syl-21ec32", "21EC32", "Digital System Design using Verilog", "2021", "ECE", 3, 4,
            listOf(
                VtuSyllabusModule(1, "Combinational Logic", listOf("Quine-McCluskey", "Verilog operators"), 8),
                VtuSyllabusModule(2, "Behavioral Modeling", listOf("Always blocks", "Blocking vs non-blocking"), 8),
                VtuSyllabusModule(3, "Sequential Design", listOf("Mealy/Moore in Verilog", "Counter synthesis"), 8),
                VtuSyllabusModule(4, "Registers & Memories", listOf("Universal shift registers", "RAM/ROM & PLA"), 8),
                VtuSyllabusModule(5, "CPLD & FPGA", listOf("CLB, LUT & routing channels"), 8)
            ),
            listOf("Samir Palnitkar, Verilog HDL")
        )
    )

    val pyqList = listOf(
        VtuPyqItem("pyq-1", "BCS301", "Mathematics for Computer Science", 3, "2022", "June / July 2024", "Regular", "Moderate", true, 14820,
            listOf("Normal distribution word problems", "Markov chain steady-state matrix", "Student t-test proof", "Prim vs Kruskal MST")),
        VtuPyqItem("pyq-2", "BCS301", "Mathematics for Computer Science", 3, "2022", "Official Model QP 2024", "Model", "Moderate", true, 19500,
            listOf("10-question choice structure", "Step-marking blueprint")),
        VtuPyqItem("pyq-3", "BCS304", "Data Structures and Applications", 3, "2022", "June / July 2024", "Regular", "Moderate", true, 22400,
            listOf("Infix to Postfix trace", "Circular queue overflow checks", "AVL double rotations", "BFS vs DFS")),
        VtuPyqItem("pyq-4", "BCS302", "Digital Design & Computer Org.", 3, "2022", "June / July 2024", "Regular", "Challenging", true, 18350,
            listOf("Quine-McCluskey prime implicants", "Booth's signed multiplication", "Cache mapping splits", "DMA arbitration")),
        VtuPyqItem("pyq-5", "BCS303", "Operating Systems Principles", 3, "2022", "June / July 2024", "Regular", "Moderate", true, 17200,
            listOf("Dining Philosophers semaphores", "Banker's safety sequence", "LRU vs Optimal faults", "SCAN & C-SCAN disk arm")),
        VtuPyqItem("pyq-6", "21EC32", "Digital System Design (Verilog)", 3, "2021", "Jan / Feb 2024", "Regular", "Moderate", true, 9400,
            listOf("Verilog sequence detector", "CPLD vs FPGA comparison", "Carry Lookahead adder"))
    )

    val resources = listOf(
        VtuStudyResource("res-1", "Data Structures Complete Handwritten Topper Notes", "BCS304", "Topper Notes", "VTU Batch Toppers (9.92 CGPA)", 4.9, "14.2 MB", "Verified C code snippets, tree rotations, and proofs."),
        VtuStudyResource("res-2", "3rd Sem Mathematics Formula Sheet & Tables", "BCS301", "Formula Sheet", "RVCE / MSRIT Collaborative", 4.95, "4.8 MB", "All distributions, Markov steps & graph theorems in 8 pages."),
        VtuStudyResource("res-3", "Operating Systems 3-Day Exam Pass Kit", "BCS303", "Question Bank", "VTU Sync Academic Panel", 4.85, "9.6 MB", "25 must-solve questions, Banker's & paging drills."),
        VtuStudyResource("res-4", "DDCO & Verilog Lab Viva 100 Questions", "BCS302", "Viva Guide", "VTU Lab Examiners Forum", 4.8, "3.1 MB", "Flip-flops, MUX & synthesis warning viva Q&A."),
        VtuStudyResource("res-5", "Data Structures Lab Manual (Programs 1-12)", "BCSL305", "Lab Manual", "VTU Board of Studies CSE", 4.9, "6.4 MB", "Tested GCC lab cycle programs with edge-case outputs.")
    )

    val campusEvents = listOf(
        VtuCampusEvent("ev-1", "PhaseShift: Tech Symposium & Hackathon", "BMS College of Engineering", "Bengaluru", "Tech Fest", "Annual Autumn Edition", "See official portal", "Check Official Site", "https://bmsce.ac.in", listOf("36-Hour Hackathon", "Robotics & Drone GP")),
        VtuCampusEvent("ev-2", "8th Mile: Grand Tech Fest & CodeStorm", "RV College of Engineering", "Bengaluru", "Coding Contest", "Annual Edition", "See official portal", "Check Official Site", "https://rvce.edu.in", listOf("ICPC-style CodeStorm", "CyberSecurity CTF")),
        VtuCampusEvent("ev-3", "VTU Central \"Jnana Sangama\" Youth Fest", "VTU Headquarters", "Belagavi", "Cultural & Tech", "Dec 02 – 05, 2026", "₹3,00,000 + Trophy", "Registration Open", "https://vtu.ac.in", listOf("State-Level Inter-Collegiate", "Sustainable Engineering Expo")),
        VtuCampusEvent("ev-4", "Siddaganga Innovate Hack & Drone Challenge", "SIT Tumakuru", "Tumakuru", "Robotics", "Nov 18 – 20, 2026", "₹1,20,000", "Starting Soon", "https://sit.ac.in", listOf("Agritech IoT Challenge", "Autonomous Drone Sprint"))
    )

    val opportunities = listOf(
        VtuOpportunity("op-1", "SDE Intern", "Bengaluru Engineering R&D Teams", "Bengaluru (Hybrid)", "Role dependent", "Summer Internship", listOf("CSE", "ISE", "AIML", "ECE"), 7.5, "Rolling cycle", "https://internshala.com", listOf("Kotlin", "React", "DSA", "SQL")),
        VtuOpportunity("op-2", "Graduate Engineer Trainee (Embedded)", "Automotive Engineering Global Center", "Whitefield, Bengaluru", "₹7.8 LPA CTC", "Full-Time GET", listOf("ECE", "EEE", "CSE", "ME"), 7.0, "Nov 15, 2026", "https://naukri.com", listOf("Embedded C", "AUTOSAR", "RTOS")),
        VtuOpportunity("op-3", "Summer Research Student Fellowship", "Indian Institute of Science (IISc)", "Malleswaram, Bengaluru", "₹20,000/mo + Stay", "Research Fellowship", listOf("All Branches"), 8.5, "Dec 10, 2026", "https://iisc.ac.in", listOf("Research", "HPC", "Faculty Mentorship")),
        VtuOpportunity("op-4", "Mobile App Project Gig", "VTU Alumni Tech Network", "Remote", "Milestone based", "Freelance Project", listOf("Any Branch"), 0.0, "Rolling", "https://github.com", listOf("Compose", "Firebase", "TypeScript"))
    )

    val communities = listOf(
        VtuCommunityChannel("c-1", "VTU CSE & ISE Developers Lounge", "Department", "34,200 students", 142, "3rd Sem DS Lab verified code & viva questions"),
        VtuCommunityChannel("c-2", "AI, ML & Data Science Circle", "Department", "18,500 students", 89, "Hackathon team formation tracks"),
        VtuCommunityChannel("c-3", "Circuits, ECE & Embedded Hardware", "Department", "22,100 students", 76, "Verilog testbench timing simulations"),
        VtuCommunityChannel("c-4", "Placements & Off-Campus Drives", "Career", "48,900 students", 215, "Tier-1 product hiring patterns & DSA roadmaps")
    )
}
