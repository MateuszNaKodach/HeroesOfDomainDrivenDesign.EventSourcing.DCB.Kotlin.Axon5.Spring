package com.dddheroes.heroesofddd.calendar.write

import java.util.*

@JvmInline
value class CalendarId(val raw: String) {

    init {
        require(raw.isNotBlank()) { "Calendar ID cannot be empty" }
    }

    // entity load criteria use id.toString() as the tag value; keep it equal to the stored tag (raw)
    override fun toString(): String = raw

    companion object {
        fun random() = CalendarId(UUID.randomUUID().toString())
    }

}
