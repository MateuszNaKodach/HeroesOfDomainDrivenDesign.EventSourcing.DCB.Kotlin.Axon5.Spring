package com.dddheroes.heroesofddd.calendar.write

import com.dddheroes.heroesofddd.EventTags
import com.dddheroes.heroesofddd.calendar.events.CalendarEvent
import com.dddheroes.heroesofddd.calendar.events.DayFinished
import com.dddheroes.heroesofddd.calendar.events.DayStarted
import com.dddheroes.heroesofddd.shared.domain.HeroesEvent
import com.dddheroes.sdk.application.CommandHandlerResult
import com.dddheroes.sdk.application.resultOf
import com.dddheroes.sdk.application.toCommandResult
import org.axonframework.eventsourcing.annotation.EventSourcingHandler
import org.axonframework.eventsourcing.annotation.reflection.ForcedEntityCreator
import org.axonframework.extension.spring.stereotype.EventSourced
import org.axonframework.extensions.kotlin.AxonMetadata
import org.axonframework.messaging.commandhandling.annotation.Command
import org.axonframework.messaging.commandhandling.annotation.CommandHandler
import org.axonframework.messaging.eventhandling.gateway.EventAppender
import org.axonframework.modelling.annotation.InjectEntity
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression
import org.springframework.stereotype.Component

////////////////////////////////////////////
////////// Domain
///////////////////////////////////////////

sealed interface CalendarCommand

@Command(namespace = "Calendar", name = "StartDay", version = "1.0.0")
data class StartDay(
    @get:JvmName("getCalendarId")
    val calendarId: CalendarId,
    val month: Month,
    val week: Week,
    val day: Day,
) : CalendarCommand

@Command(namespace = "Calendar", name = "FinishDay", version = "1.0.0")
data class FinishDay(
    @get:JvmName("getCalendarId")
    val calendarId: CalendarId,
    val month: Month,
    val week: Week,
    val day: Day,
) : CalendarCommand

private data class State(
    val currentMonth: Month?,
    val currentWeek: Week?,
    val currentDay: Day?,
    val lastMonth: Month?,
    val lastWeek: Week?,
    val lastDay: Day?,
)

private val initialState = State(
    currentMonth = null, currentWeek = null, currentDay = null,
    lastMonth = null, lastWeek = null, lastDay = null
)

private fun decide(command: CalendarCommand, state: State): List<HeroesEvent> = when (command) {
    is StartDay -> decide(command, state)
    is FinishDay -> decide(command, state)
}

private fun decide(command: StartDay, state: State): List<HeroesEvent> {
    if (state.lastDay == null || state.lastWeek == null || state.lastMonth == null) {
        return listOf(
            DayStarted(
                calendarId = command.calendarId,
                month = command.month,
                week = command.week,
                day = command.day
            )
        )
    }

    val lastDay = state.lastDay
    val lastWeek = state.lastWeek
    val lastMonth = state.lastMonth

    val expectedDay = lastDay.next()
    val weekRollover = lastDay.isLast
    val expectedWeek = if (weekRollover) lastWeek.next() else lastWeek
    val monthRollover = weekRollover && lastWeek.isLast
    val expectedMonth = if (monthRollover) lastMonth.next() else lastMonth

    if (command.day != expectedDay || command.week != expectedWeek || command.month != expectedMonth) {
        throw IllegalStateException("Cannot skip days")
    }

    return listOf(
        DayStarted(
            calendarId = command.calendarId,
            month = command.month,
            week = command.week,
            day = command.day
        )
    )
}

private fun decide(command: FinishDay, state: State): List<HeroesEvent> {
    if (state.currentDay == null || state.currentWeek == null || state.currentMonth == null) {
        throw IllegalStateException("Can only finish current day")
    }

    val isCurrentDay = command.month == state.currentMonth
            && command.week == state.currentWeek
            && command.day == state.currentDay

    if (!isCurrentDay) {
        throw IllegalStateException("Can only finish current day")
    }

    return listOf(
        DayFinished(
            calendarId = command.calendarId,
            month = command.month,
            week = command.week,
            day = command.day
        )
    )
}

private fun evolve(state: State, event: CalendarEvent): State = when (event) {
    is DayStarted -> state.copy(
        currentMonth = event.month,
        currentWeek = event.week,
        currentDay = event.day,
        lastMonth = event.month,
        lastWeek = event.week,
        lastDay = event.day
    )

    is DayFinished -> state.copy(
        currentMonth = null,
        currentWeek = null,
        currentDay = null
    )
}

////////////////////////////////////////////
////////// Application
///////////////////////////////////////////

@ConditionalOnExpression("\${slices.calendar.write.startday.enabled:false} or \${slices.calendar.write.finishday.enabled:false}")
@EventSourced(tagKey = EventTags.CALENDAR_ID, idType = CalendarId::class)
private class CalendarEventSourcedState private constructor(val state: State) {

    @ForcedEntityCreator
    constructor() : this(initialState)

    @EventSourcingHandler
    fun evolve(event: DayStarted) = CalendarEventSourcedState(evolve(state, event))

    @EventSourcingHandler
    fun evolve(event: DayFinished) = CalendarEventSourcedState(evolve(state, event))
}

@ConditionalOnExpression("\${slices.calendar.write.startday.enabled:false} or \${slices.calendar.write.finishday.enabled:false}")
@Component
private class CalendarCommandHandler {

    @CommandHandler
    fun handle(
        command: CalendarCommand,
        metadata: AxonMetadata,
        @InjectEntity(idProperty = EventTags.CALENDAR_ID) eventSourced: CalendarEventSourcedState,
        eventAppender: EventAppender
    ): CommandHandlerResult = resultOf {
        val events = decide(command, eventSourced.state)
        eventAppender.append(events, metadata)
        events.toCommandResult()
    }

}
