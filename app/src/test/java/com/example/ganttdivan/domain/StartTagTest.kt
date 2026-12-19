package com.example.ganttdivan.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class StartTagTest {
    private val d = LocalDate.of(2026, 12, 21)

    @Test fun parse_absent() {
        assertNull(StartTag.parse(null))
        assertNull(StartTag.parse(""))
        assertNull(StartTag.parse("Rien ici [start=]"))
    }

    @Test fun parse_present_anywhere() {
        assertEquals(LocalDate.of(2026, 1, 5), StartTag.parse("Note\n[start=2026-01-05] suite"))
        assertEquals(LocalDate.of(2026, 1, 5), StartTag.parse("[START=2026-01-05]"))
    }

    @Test fun parse_invalid_date_is_ignored_and_next_tag_used() {
        assertEquals(LocalDate.of(2026, 3, 1), StartTag.parse("[start=2026-02-31] [start=2026-03-01]"))
    }

    @Test fun upsert_replaces_without_touching_rest() {
        val desc = "Avant [start=2026-01-05] après\nligne 2"
        assertEquals("Avant [start=2026-12-21] après\nligne 2", StartTag.upsert(desc, d))
    }

    @Test fun upsert_only_first_tag() {
        assertEquals("[start=2026-12-21][start=2026-01-02]", StartTag.upsert("[start=2026-01-01][start=2026-01-02]", d))
    }

    @Test fun upsert_appends() {
        assertEquals("[start=2026-12-21]", StartTag.upsert(null, d))
        assertEquals("[start=2026-12-21]", StartTag.upsert("", d))
        assertEquals("Texte\n[start=2026-12-21]", StartTag.upsert("Texte", d))
        assertEquals("Texte\n[start=2026-12-21]", StartTag.upsert("Texte\n", d))
    }

    @Test fun upsert_then_parse_roundtrip() {
        assertEquals(d, StartTag.parse(StartTag.upsert("x [start=2020-01-01] y", d)))
    }
}
