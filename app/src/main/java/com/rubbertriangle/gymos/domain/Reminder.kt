package com.rubbertriangle.gymos.domain

import java.time.LocalDateTime
import java.time.LocalTime

/** Próximo aviso estrictamente posterior a [now]. [days]: 1 = lunes … 7 = domingo. */
fun nextReminder(days: Set<Int>, time: LocalTime, now: LocalDateTime): LocalDateTime? =
    (0..7).map { now.toLocalDate().plusDays(it.toLong()).atTime(time) }
        .firstOrNull { it.isAfter(now) && it.dayOfWeek.value in days }
