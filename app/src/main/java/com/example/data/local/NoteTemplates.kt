package com.example.data.local

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class TemplateCategory(val label: String) {
    ALL("All"),
    WORK("Work"),
    STUDY("Study"),
    PERSONAL("Personal")
}

data class NoteTemplateSpec(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: TemplateCategory,
    val folder: String,
    val paperTemplate: PaperTemplate,
    val cardTint: NoteCardTint,
    val tags: List<String>,
    val defaultNoteTitle: (todayIso: String) -> String,
    val bodyBuilder: (todayIso: String) -> String,
    val starterChecklist: List<String>,
    val setPlannerDateToday: Boolean = false
)

object NoteTemplateCatalog {

    fun todayIso(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    val templates: List<NoteTemplateSpec> = listOf(
        NoteTemplateSpec(
            id = "meeting_minutes",
            title = "Meeting Minutes",
            subtitle = "Agenda, attendees, decisions & action owners",
            category = TemplateCategory.WORK,
            folder = "Work",
            paperTemplate = PaperTemplate.LINED,
            cardTint = NoteCardTint.SKY,
            tags = listOf("meeting", "work"),
            defaultNoteTitle = { today -> "Meeting Minutes — $today" },
            bodyBuilder = { today ->
                """
                # Meeting Minutes ($today)

                **Project / Topic:** 
                **Attendees:** 

                ## Agenda
                - Review progress & milestones
                - Open blockers & questions

                ## Key Decisions
                - ==Decision 1==: 
                - ==Decision 2==: 

                ## Discussion Notes
                - 

                > Next sync scheduled for: 
                """.trimIndent()
            },
            starterChecklist = listOf(
                "Send meeting recap to attendees",
                "Confirm owners & due dates for action items",
                "Book follow-up check-in"
            ),
            setPlannerDateToday = true
        ),
        NoteTemplateSpec(
            id = "habit_tracker",
            title = "Habit Tracker",
            subtitle = "7-day routine log, streaks & weekly reflection",
            category = TemplateCategory.PERSONAL,
            folder = "Personal",
            paperTemplate = PaperTemplate.GRID,
            cardTint = NoteCardTint.MINT,
            tags = listOf("habits", "tracker"),
            defaultNoteTitle = { today -> "Habit Tracker — Week of $today" },
            bodyBuilder = { today ->
                """
                # Weekly Habit Tracker ($today)

                ## Core Habits (Mon – Sun)
                - **Hydration (2L)**: [ ] [ ] [ ] [ ] [ ] [ ] [ ]
                - **30m Focus Study / Reading**: [ ] [ ] [ ] [ ] [ ] [ ] [ ]
                - **Movement / Walk**: [ ] [ ] [ ] [ ] [ ] [ ] [ ]
                - **Sleep by 11 PM**: [ ] [ ] [ ] [ ] [ ] [ ] [ ]

                ## Morning & Evening Anchors
                - *Morning:* Review top 3 priorities before checking messages
                - *Evening:* 5-minute journal & prep tomorrow

                > Small daily wins compound into big breakthroughs.
                """.trimIndent()
            },
            starterChecklist = listOf(
                "Complete morning routine",
                "Log today's habit checkboxes",
                "Review weekly consistency on Sunday"
            ),
            setPlannerDateToday = true
        ),
        NoteTemplateSpec(
            id = "book_summary",
            title = "Book Summary",
            subtitle = "Core thesis, top takeaways & favorite quotes",
            category = TemplateCategory.STUDY,
            folder = "Study",
            paperTemplate = PaperTemplate.LINED,
            cardTint = NoteCardTint.SUN,
            tags = listOf("books", "reading"),
            defaultNoteTitle = { "Book Summary — " },
            bodyBuilder = { today ->
                """
                # Book Summary

                **Author:** 
                **Started / Finished:** $today
                **Rating:** ★★★★☆

                ## Core Thesis (In 2 Sentences)
                - 

                ## Top 3 Takeaways
                1. **Idea #1:** 
                2. **Idea #2:** 
                3. **Idea #3:** 

                ## Favorite Quotes
                > "Paste a memorable quote or passage here."

                ## How I Will Apply This
                - ==Action step==: 
                """.trimIndent()
            },
            starterChecklist = listOf(
                "Capture top 3 takeaways",
                "Highlight favorite quotes",
                "Generate AI study flashcards for key concepts"
            )
        ),
        NoteTemplateSpec(
            id = "class_syllabus",
            title = "Class Syllabus",
            subtitle = "Instructor, grading weights & exam timeline",
            category = TemplateCategory.STUDY,
            folder = "Study",
            paperTemplate = PaperTemplate.CORNELL,
            cardTint = NoteCardTint.LAVENDER,
            tags = listOf("syllabus", "class", "study"),
            defaultNoteTitle = { "Class Syllabus — " },
            bodyBuilder = { _ ->
                """
                # Course Syllabus Overview

                **Course Code & Title:** 
                **Instructor & Office Hours:** 
                **Location / Link:** 

                ## Grading Breakdown
                - **Exams / Midterms:** 40%
                - **Assignments & Labs:** 35%
                - **Final Project:** 20%
                - **Participation:** 5%

                ## Key Deadlines & Exam Dates
                - ==Midterm 1:== 
                - ==Project Proposal:== 
                - ==Final Exam:== 

                ## Required Textbooks & Resources
                - 
                """.trimIndent()
            },
            starterChecklist = listOf(
                "Add midterm & final dates to Digital Planner",
                "Download course slides or PDF reader pack",
                "Note professor office hours"
            )
        ),
        NoteTemplateSpec(
            id = "project_brief",
            title = "Project Brief",
            subtitle = "Goals, scope, milestones & open risks",
            category = TemplateCategory.WORK,
            folder = "Work",
            paperTemplate = PaperTemplate.DOTTED,
            cardTint = NoteCardTint.BERRY,
            tags = listOf("project", "work"),
            defaultNoteTitle = { today -> "Project Brief — $today" },
            bodyBuilder = { today ->
                """
                # Project Brief ($today)

                ## Objective
                - What problem are we solving and why now?

                ## Scope & Deliverables
                - **In Scope:** 
                - **Out of Scope:** 

                ## Milestones
                1. Discovery & Design — 
                2. Build & Review — 
                3. Launch & Measure — 

                ## Risks & Open Questions
                - ==Key Risk:== 
                """.trimIndent()
            },
            starterChecklist = listOf(
                "Align on project goals & success metrics",
                "Break milestones into weekly tasks",
                "Share brief with stakeholders"
            )
        ),
        NoteTemplateSpec(
            id = "cornell_lecture",
            title = "Cornell Lecture",
            subtitle = "Cue questions, structured notes & summary",
            category = TemplateCategory.STUDY,
            folder = "Study",
            paperTemplate = PaperTemplate.CORNELL,
            cardTint = NoteCardTint.LAVENDER,
            tags = listOf("cornell", "lecture"),
            defaultNoteTitle = { today -> "Cornell Lecture — $today" },
            bodyBuilder = { today ->
                """
                # Lecture Notes ($today)

                ## Cue Questions
                - What is the central mechanism or formula?
                - Why does this matter in practice?

                ## Main Notes
                - ==Key Definition==: 
                - Supporting example: 

                ## Bottom Summary
                > Summarize the entire lecture in 2–3 clear sentences.
                """.trimIndent()
            },
            starterChecklist = listOf(
                "Review cue questions within 24 hours",
                "Switch to Sketch tab for Cornell diagramming",
                "Generate AI flashcards from this lecture"
            ),
            setPlannerDateToday = true
        ),
        NoteTemplateSpec(
            id = "recipe_card",
            title = "Recipe Card",
            subtitle = "Prep time, ingredients & step-by-step method",
            category = TemplateCategory.PERSONAL,
            folder = "Personal",
            paperTemplate = PaperTemplate.LINED,
            cardTint = NoteCardTint.CREAM,
            tags = listOf("recipe", "cooking"),
            defaultNoteTitle = { "Recipe — " },
            bodyBuilder = { _ ->
                """
                # Recipe Title

                **Prep Time:** 15 min  •  **Cook Time:** 25 min  •  **Servings:** 2

                ## Ingredients
                - 
                - 

                ## Instructions
                1. Prep and measure all ingredients.
                2. 
                3. 

                > Chef's note / substitution tip:
                """.trimIndent()
            },
            starterChecklist = listOf(
                "Check pantry for key ingredients",
                "Buy fresh produce"
            )
        ),
        NoteTemplateSpec(
            id = "daily_focus",
            title = "Daily Focus Plan",
            subtitle = "Top 3 priorities, time blocks & evening wins",
            category = TemplateCategory.PERSONAL,
            folder = "Personal",
            paperTemplate = PaperTemplate.LINED,
            cardTint = NoteCardTint.SUN,
            tags = listOf("planner", "daily"),
            defaultNoteTitle = { today -> "Daily Focus — $today" },
            bodyBuilder = { today ->
                """
                # Daily Focus ($today)

                ## Top 3 Priorities
                1. **Priority #1:** 
                2. **Priority #2:** 
                3. **Priority #3:** 

                ## Time Blocks
                - `09:00` — Deep focus block
                - `13:00` — Meetings & errands
                - `17:00` — Review & wrap-up

                ## Gratitude & Wins
                > What made today meaningful?
                """.trimIndent()
            },
            starterChecklist = listOf(
                "Complete Priority #1 first",
                "Take a 10-minute screen break",
                "Write evening reflection"
            ),
            setPlannerDateToday = true
        )
    )
}
