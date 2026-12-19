package com.example.ganttdivan.data

/** Palette nommée de Todoist → ARGB. */
object TodoistColors {
    private val map = mapOf(
        "berry_red" to 0xFFB8255F, "red" to 0xFFDC4C3E, "orange" to 0xFFC77100,
        "yellow" to 0xFFB29104, "olive_green" to 0xFF949C31, "lime_green" to 0xFF65A33A,
        "green" to 0xFF369307, "mint_green" to 0xFF42A393, "teal" to 0xFF148FAD,
        "sky_blue" to 0xFF319DC0, "light_blue" to 0xFF6988A4, "blue" to 0xFF4180FF,
        "grape" to 0xFF692EC2, "violet" to 0xFFCA3FEE, "lavender" to 0xFFA4698C,
        "magenta" to 0xFFE05095, "salmon" to 0xFFC9766F, "charcoal" to 0xFF808080,
        "grey" to 0xFF999999, "taupe" to 0xFF8F7A69,
    )

    fun argb(name: String): Long = map[name] ?: 0xFF808080
}
