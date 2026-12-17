package com.dddheroes.heroesofddd

import com.dddheroes.heroesofddd.armies.events.CreatureAddedToArmy
import com.dddheroes.heroesofddd.armies.write.addcreaturetoarmy.AddCreatureToArmy
import com.dddheroes.heroesofddd.astrologers.events.WeekSymbolProclaimed
import com.dddheroes.heroesofddd.astrologers.write.AstrologersId
import com.dddheroes.heroesofddd.astrologers.write.MonthWeek
import com.dddheroes.heroesofddd.astrologers.write.WeekSymbol
import com.dddheroes.heroesofddd.astrologers.write.proclaimweeksymbol.ProclaimWeekSymbol
import com.dddheroes.heroesofddd.calendar.events.DayStarted
import com.dddheroes.heroesofddd.calendar.write.CalendarId
import com.dddheroes.heroesofddd.calendar.write.Day
import com.dddheroes.heroesofddd.calendar.write.Month
import com.dddheroes.heroesofddd.calendar.write.Week
import com.dddheroes.heroesofddd.calendar.write.startday.StartDay
import com.dddheroes.heroesofddd.creaturerecruitment.events.DwellingBuilt
import com.dddheroes.heroesofddd.creaturerecruitment.write.builddwelling.BuildDwelling
import com.dddheroes.heroesofddd.resourcespool.events.ResourcesDeposited
import com.dddheroes.heroesofddd.resourcespool.write.withdrawresources.WithdrawResources
import com.dddheroes.heroesofddd.shared.domain.identifiers.ArmyId
import com.dddheroes.heroesofddd.shared.domain.identifiers.CreatureId
import com.dddheroes.heroesofddd.shared.domain.identifiers.DwellingId
import com.dddheroes.heroesofddd.shared.domain.identifiers.ResourcesPoolId
import com.dddheroes.heroesofddd.shared.domain.valueobjects.Quantity
import com.dddheroes.heroesofddd.shared.domain.valueobjects.ResourceType
import com.dddheroes.heroesofddd.shared.domain.valueobjects.Resources
import org.assertj.core.api.Assertions.assertThat
import org.axonframework.common.property.PropertyAccessStrategy
import org.axonframework.eventsourcing.eventstore.AnnotationBasedTagResolver
import org.axonframework.messaging.core.MessageType
import org.axonframework.messaging.eventhandling.GenericEventMessage
import org.axonframework.messaging.eventstreaming.Tag
import org.junit.jupiter.api.Test

/**
 * Probe: for each entity id type, the tag an event is stored with must equal the tag the entity loads by.
 * The event tag comes from AnnotationBasedTagResolver (what the event store appends). The load tag is
 * `id.toString()` of the id read from the command's idProperty through PropertyAccessStrategy
 * (PropertyBasedEntityIdResolver, then AnnotationBasedEventCriteriaResolver `Tag.of(key, id.toString())`).
 * Runs unchanged with and without axon-kotlin, so it compares old and new tag values directly.
 */
class EntityTagValuesProbeTest {

    private val raw = "id-123"
    private val creature = CreatureId("angel")
    private val cost = Resources.of(ResourceType.GOLD to 1)

    private fun eventTags(payload: Any): Set<Tag> =
        AnnotationBasedTagResolver().resolve(GenericEventMessage(MessageType("probe"), payload))

    private fun loadTag(key: String, command: Any, idProperty: String): Tag {
        val id: Any = PropertyAccessStrategy.getProperty(command.javaClass, idProperty)!!.getValue<Any>(command)!!
        println("PROBE ${command.javaClass.simpleName}.$idProperty -> ${id.javaClass.simpleName} '$id'")
        return Tag.of(key, id.toString())
    }

    private fun check(key: String, event: Any, command: Any, idProperty: String) {
        val stored = eventTags(event)
        println("PROBE ${event.javaClass.simpleName} stored tags $stored")
        assertThat(stored).contains(Tag.of(key, raw))
        assertThat(loadTag(key, command, idProperty)).isEqualTo(Tag.of(key, raw))
    }

    @Test
    fun dwelling() = check(
        EventTags.DWELLING_ID,
        DwellingBuilt(DwellingId(raw), creature, cost),
        BuildDwelling(DwellingId(raw), creature, cost),
        EventTags.DWELLING_ID
    )

    @Test
    fun army() = check(
        EventTags.ARMY_ID,
        CreatureAddedToArmy(ArmyId(raw), creature, Quantity(1)),
        AddCreatureToArmy(ArmyId(raw), creature, Quantity(1)),
        EventTags.ARMY_ID
    )

    @Test
    fun calendar() = check(
        EventTags.CALENDAR_ID,
        DayStarted(CalendarId(raw), Month(1), Week(1), Day(1)),
        StartDay(CalendarId(raw), Month(1), Week(1), Day(1)),
        EventTags.CALENDAR_ID
    )

    @Test
    fun astrologers() = check(
        EventTags.ASTROLOGERS_ID,
        WeekSymbolProclaimed(AstrologersId(raw), 1, 1, creature, 1),
        ProclaimWeekSymbol(AstrologersId(raw), MonthWeek(1, 1), WeekSymbol(creature, 1)),
        EventTags.ASTROLOGERS_ID
    )

    @Test
    fun resourcesPool() = check(
        EventTags.RESOURCES_POOL_ID,
        ResourcesDeposited(ResourcesPoolId(raw), cost),
        WithdrawResources(ResourcesPoolId(raw), cost),
        EventTags.RESOURCES_POOL_ID
    )
}
