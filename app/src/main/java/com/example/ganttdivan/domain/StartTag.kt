package com.example.ganttdivan.domain

import java.time.LocalDate
import java.time.format.DateTimeParseException

/**
 * Gestion de la balise `[start=YYYY-MM-DD]` placée dans la description d'une tâche Todoist.
 */
object StartTag {
    private val TAG = Regex("""\[start=(\d{4}-\d{2}-\d{2})]""", RegexOption.IGNORE_CASE)

    /** Première balise valide de la description, ou null. */
    fun parse(description: String?): LocalDate? {
        if (description.isNullOrEmpty()) return null
        return TAG.findAll(description).firstNotNullOfOrNull {
            try {
                LocalDate.parse(it.groupValues[1])
            } catch (_: DateTimeParseException) {
                null
            }
        }
    }

    /**
     * Remplace la première balise par la nouvelle date, ou l'ajoute à la fin de la description,
     * sans modifier le reste du texte.
     */
    fun upsert(description: String?, start: LocalDate): String {
        val tag = "[start=$start]"
        val text = description.orEmpty()
        val match = TAG.find(text)
        return when {
            match != null -> text.replaceRange(match.range, tag)
            text.isEmpty() -> tag
            text.endsWith("\n") -> text + tag
            else -> "$text\n$tag"
        }
    }
}
