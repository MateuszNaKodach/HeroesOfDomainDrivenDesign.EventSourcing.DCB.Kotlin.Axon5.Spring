package com.dddheroes.heroesofddd.calendar.write.finishday

import com.dddheroes.heroesofddd.calendar.write.CalendarId
import com.dddheroes.heroesofddd.calendar.write.Day
import com.dddheroes.heroesofddd.calendar.write.Month
import com.dddheroes.heroesofddd.calendar.write.Week
import com.dddheroes.heroesofddd.shared.application.GameMetadata
import com.dddheroes.heroesofddd.shared.domain.identifiers.GameId
import com.dddheroes.heroesofddd.shared.domain.identifiers.PlayerId
import com.dddheroes.heroesofddd.shared.restapi.Headers
import com.dddheroes.sdk.application.CommandHandlerResult
import com.dddheroes.sdk.restapi.toResponseEntity
import org.axonframework.messaging.commandhandling.gateway.CommandGateway
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import java.util.concurrent.CompletableFuture

typealias FinishDay = com.dddheroes.heroesofddd.calendar.write.FinishDay

////////////////////////////////////////////
////////// Presentation
///////////////////////////////////////////

@ConditionalOnProperty(prefix = "slices.calendar", name = ["write.finishday.enabled"])
@RestController
@RequestMapping("games/{gameId}")
private class FinishDayRestApi(private val commandGateway: CommandGateway) {

    data class Body(val month: Int, val week: Int, val day: Int)

    @PostMapping("/calendar/days/finish")
    fun postFinishDay(
        @RequestHeader(Headers.PLAYER_ID) playerId: String,
        @PathVariable gameId: String,
        @RequestBody requestBody: Body
    ): CompletableFuture<ResponseEntity<Any>> {
        val command = FinishDay(
            calendarId = CalendarId(gameId),
            month = Month(requestBody.month),
            week = Week(requestBody.week),
            day = Day(requestBody.day)
        )

        val gameId = GameId(gameId)
        val playerId = PlayerId(playerId)
        val metadata = GameMetadata.with(gameId, playerId)

        return commandGateway.send(command, metadata)
            .resultAs(CommandHandlerResult::class.java)
            .toResponseEntity()
    }
}
