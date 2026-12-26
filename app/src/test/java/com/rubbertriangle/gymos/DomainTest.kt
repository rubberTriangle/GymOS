package com.rubbertriangle.gymos

import com.rubbertriangle.gymos.domain.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class DomainTest {
    private val bench = Exercise("b", "Banca", mode = "total")
    private fun w(day: Long, vararg sets: Pair<Int, Int>) = Workout("w$day", start = millis(LocalDate.ofEpochDay(day)),
        exercises = listOf(WorkoutExercise(exId = "b", sets = sets.map { SetEntry(done = true, weight = it.first.toDouble(), reps = it.second.toDouble()) })))
    private val t = Target(sets = 3, min = 8.0, max = 12.0)

    @Test fun oneRepMax() {
        assertEquals(133.33, e1rm(100.0, 10.0, "epley"), 0.01)
        assertEquals(133.33, e1rm(100.0, 10.0, "brzycki"), 0.01)
        assertEquals(100.0, e1rm(100.0, 1.0, "epley"), 0.0)
        assertEquals(80.0, nrm(e1rm(80.0, 5.0, "brzycki"), 5, "brzycki"), 0.01)
    }
    @Test fun volume() {
        val s = SetEntry(done = true, weight = 20.0, reps = 10.0)
        assertEquals(400.0, setVolume(bench.copy(mode = "perHand"), s, null), 0.0)
        assertEquals(400.0, setVolume(bench.copy(mode = "perHand", unilateral = true), s, null), 0.0)
        assertEquals(1000.0, setVolume(bench.copy(mode = "bodyweight"), s, 80.0), 0.0)
        assertEquals(600.0, setVolume(bench.copy(mode = "assisted"), s, 80.0), 0.0)
    }
    @Test fun personalRecords() {
        val pr = records(listOf(w(1, 60 to 10), w(2, 70 to 8)), bench, "epley").filter { it.kind == "weight" }
        assertEquals(listOf(60.0 to null, 70.0 to 60.0), pr.map { it.value to it.prev })
    }
    @Test fun progression() {
        val up = advise(listOf(w(1, 60 to 12, 60 to 12, 60 to 12)), bench, "epley", t)
        assertEquals("subir" to 62.5, up.action to up.weight)
        assertEquals("reps", advise(listOf(w(1, 60 to 12, 60 to 10, 60 to 9)), bench, "epley", t).action)
        assertEquals("bajar", advise(listOf(w(1, 60 to 6, 60 to 5, 60 to 5)), bench, "epley", t).action)
    }
    @Test fun platesAndStreak() {
        assertEquals(listOf(25.0, 15.0), platesFor(100.0, 20.0, Settings().plates).side)
        assertFalse(platesFor(101.0, 20.0, Settings().plates).exact)
        assertEquals(2, streak(listOf(w(20000, 1 to 1), w(19993, 1 to 1)), LocalDate.ofEpochDay(20001)))
    }
    @Test fun catalogAndTemplates() {
        assertEquals(EXERCISES.size, EXERCISES.map { it.id }.toSet().size)
        TEMPLATES.forEach { assertTrue(it.routine().days.isNotEmpty()) }
    }
    @Test fun supersets() {
        val l = listOf("a", "b", "c").map { WorkoutExercise(exId = it) }
        val linked = toggleLink(toggleLink(l, 0), 1)
        assertEquals(1, linked.map { it.group }.toSet().size)
        assertNotEquals(toggleLink(linked, 0)[0].group, toggleLink(linked, 0)[1].group)
    }
    @Test fun backupRoundTrip() {
        val recs = listOf(Rec("w1", "workout", 5, false, w(1, 60 to 10)), Rec("x", "routine", 6, true, null), Rec("settings", "settings", 7, false, Settings(unit = "lb")))
        assertEquals(recs, readBackup(writeBackup(recs)))
        assertThrows(IllegalArgumentException::class.java) { readBackup("{\"app\":\"otra\"}") }
    }

    @Test fun nextReminderSkipsToTheNextChosenDay() {
        val time = java.time.LocalTime.of(18, 0)
        val friday = java.time.LocalDateTime.of(2026, 12, 25, 13, 0)
        org.junit.Assert.assertEquals(friday.withHour(18), nextReminder(setOf(5), time, friday))
        org.junit.Assert.assertEquals(friday.withHour(18).plusDays(7), nextReminder(setOf(5), time, friday.withHour(18)))
        org.junit.Assert.assertEquals(friday.withHour(18).plusDays(3), nextReminder(setOf(1), time, friday))
        org.junit.Assert.assertNull(nextReminder(emptySet(), time, friday))
    }
}

class LanguageTest {
    @Test fun englishCatalogAndTemplatesKeepTheSameIds() {
        val lang = com.rubbertriangle.gymos.domain.Lang
        val spanish = com.rubbertriangle.gymos.domain.TEMPLATES.first().routine()
        lang.en = true
        try {
            val all = com.rubbertriangle.gymos.domain.EXERCISES.map { com.rubbertriangle.gymos.domain.localized(it) }
            org.junit.Assert.assertEquals("Bench press", all.first { it.id == "press-banca" }.name)
            org.junit.Assert.assertEquals("Rowing machine", all.first { it.id == "remo-ergometro" }.name)
            org.junit.Assert.assertEquals("Chest", com.rubbertriangle.gymos.domain.tv("Pecho"))
            val english = com.rubbertriangle.gymos.domain.TEMPLATES.first().routine()
            org.junit.Assert.assertEquals(spanish.days.flatMap { d -> d.items.map { it.exId } }, english.days.flatMap { d -> d.items.map { it.exId } })
        } finally { lang.en = false }
    }
}

class ExerciseImagesTest {
    @Test fun everyDrawingBelongsToAnExerciseAndHasBothFrames() {
        val ids = com.rubbertriangle.gymos.domain.EXERCISES.map { it.id }.toSet()
        val names = java.io.File("src/main/assets/exercises").list().orEmpty().filter { it.endsWith(".webp") }
        org.junit.Assert.assertEquals(108, names.size)
        for (name in names) {
            val id = name.removeSuffix(".webp").dropLast(2)
            org.junit.Assert.assertTrue(name, id in ids)
            org.junit.Assert.assertTrue(id, "$id-1.webp" in names && "$id-2.webp" in names)
        }
    }
}

class PlanningTest {
    private fun move(list: List<Pair<String, String?>>, from: Int, to: Int) =
        com.rubbertriangle.gymos.domain.reorder(list, from, to, { it.second }) { x, g -> x.first to g }

    @Test fun reorderKeepsOrBreaksSupersets() {
        val list = listOf("a" to "g", "b" to "g", "c" to null)
        org.junit.Assert.assertEquals(listOf("b" to "g", "a" to "g", "c" to null), move(list, 0, 1))
        org.junit.Assert.assertEquals(listOf("b" to null, "c" to null, "a" to null), move(list, 0, 2))
        org.junit.Assert.assertEquals(list, move(list, 0, 9))
    }
}

class CatalogTest {
    private val all = com.rubbertriangle.gymos.domain.EXERCISES

    @Test fun everyRowOfTheSpreadsheetIsIncludedOnce() {
        org.junit.Assert.assertEquals((1..1000).toList(), all.mapNotNull { it.number }.sorted())
        org.junit.Assert.assertEquals(all.size, all.map { it.id }.toSet().size)
        org.junit.Assert.assertEquals(all.size, all.map { com.rubbertriangle.gymos.domain.plain(it.name) }.toSet().size)
    }

    @Test fun valuesAreKnownAndOldIdsSurvive() {
        all.forEach {
            org.junit.Assert.assertTrue(it.name, it.primary in com.rubbertriangle.gymos.domain.MUSCLES)
            org.junit.Assert.assertTrue(it.name, it.secondary.all { m -> m in com.rubbertriangle.gymos.domain.MUSCLES })
            org.junit.Assert.assertTrue(it.name, it.equipment in com.rubbertriangle.gymos.domain.EQUIPMENT)
            org.junit.Assert.assertTrue(it.name, it.level in com.rubbertriangle.gymos.domain.LEVELS)
        }
        org.junit.Assert.assertEquals("Press de banca plano con barra", all.first { it.id == "press-banca" }.alt)
    }
}
