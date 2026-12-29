package com.dddheroes.heroesofddd.probe

import com.dddheroes.heroesofddd.HeroesAxonSpringBootTest
import com.dddheroes.heroesofddd.armies.events.CreatureAddedToArmy
import com.dddheroes.heroesofddd.astrologers.events.WeekSymbolProclaimed
import com.dddheroes.heroesofddd.astrologers.write.AstrologersId
import com.dddheroes.heroesofddd.calendar.events.DayStarted
import com.dddheroes.heroesofddd.calendar.write.CalendarId
import com.dddheroes.heroesofddd.calendar.write.Day
import com.dddheroes.heroesofddd.calendar.write.Month
import com.dddheroes.heroesofddd.calendar.write.Week
import com.dddheroes.heroesofddd.creaturerecruitment.events.AvailableCreaturesChanged
import com.dddheroes.heroesofddd.creaturerecruitment.events.CreatureRecruited
import com.dddheroes.heroesofddd.creaturerecruitment.events.DwellingBuilt
import com.dddheroes.heroesofddd.resourcespool.events.ResourcesDeposited
import com.dddheroes.heroesofddd.shared.domain.identifiers.ArmyId
import com.dddheroes.heroesofddd.shared.domain.identifiers.CreatureId
import com.dddheroes.heroesofddd.shared.domain.identifiers.DwellingId
import com.dddheroes.heroesofddd.shared.domain.identifiers.ResourcesPoolId
import com.dddheroes.heroesofddd.shared.domain.valueobjects.Quantity
import com.dddheroes.heroesofddd.shared.domain.valueobjects.ResourceType
import com.dddheroes.heroesofddd.shared.domain.valueobjects.Resources
import net.bytebuddy.agent.ByteBuddyAgent
import net.bytebuddy.agent.builder.AgentBuilder
import net.bytebuddy.asm.Advice
import net.bytebuddy.description.method.MethodDescription
import net.bytebuddy.description.type.TypeDescription
import net.bytebuddy.matcher.ElementMatchers.isAbstract
import net.bytebuddy.matcher.ElementMatchers.nameStartsWith
import net.bytebuddy.matcher.ElementMatchers.not
import org.axonframework.common.configuration.Configuration
import org.axonframework.eventsourcing.eventstore.AnnotationBasedTagResolver
import org.axonframework.eventsourcing.eventstore.TagResolver
import org.axonframework.messaging.core.MessageType
import org.axonframework.messaging.eventhandling.GenericEventMessage
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/** Probe for AF PR 5387 (not for main): value-class events of Heroes, one per sealed event interface. */
internal fun heroesEvents(): List<Any> {
    val creature = CreatureId("angel")
    val cost = Resources.of(ResourceType.GOLD to 1)
    return listOf(
        DwellingBuilt(DwellingId("dw-1"), creature, cost),
        AvailableCreaturesChanged(DwellingId("dw-1"), creature, 1, Quantity(1)),
        CreatureRecruited(DwellingId("dw-1"), creature, ArmyId("army-1"), Quantity(1), cost),
        CreatureAddedToArmy(ArmyId("army-1"), creature, Quantity(1)),
        DayStarted(CalendarId("cal-1"), Month(1), Week(1), Day(1)),
        WeekSymbolProclaimed(AstrologersId("astro-1"), 1, 1, creature, 1),
        ResourcesDeposited(ResourcesPoolId("pool-1"), cost),
    )
}

object GetterCalls {
    @JvmField
    val calls = ConcurrentHashMap<String, AtomicInteger>()

    @JvmStatic
    fun hit(member: String) {
        calls.computeIfAbsent(member) { AtomicInteger() }.incrementAndGet()
    }
}

object GetterAdvice {
    @JvmStatic
    @Advice.OnMethodEnter
    fun enter(@Advice.Origin("#t.#m") member: String) = GetterCalls.hit(member)
}

/** Counts how often each resolver calls the getters of Heroes events (ByteBuddy advice on `get*` methods). */
class TagResolverPr5387ProbeTest {

    @Test
    fun `getter calls and tags per resolver`() {
        AgentBuilder.Default()
            .disableClassFormatChanges()
            .with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
            .type(nameStartsWith<TypeDescription>("com.dddheroes.heroesofddd").and(nameStartsWith<TypeDescription>("com.dddheroes.heroesofddd.probe").not()))
            .transform { builder, _, _, _, _ ->
                builder.visit(Advice.to(GetterAdvice::class.java).on(nameStartsWith<MethodDescription>("get").and(not(isAbstract()))))
            }
            .installOn(ByteBuddyAgent.install())
        val resolvers = mutableListOf<TagResolver>(AnnotationBasedTagResolver())
        runCatching { Class.forName("org.axonframework.extension.kotlin.eventsourcing.AnnotationBasedKotlinTagResolver") }
            .onSuccess { resolvers += it.getDeclaredConstructor().newInstance() as TagResolver }
        println("PROBE-JAR " + TagResolver::class.java.protectionDomain.codeSource.location)
        for (resolver in resolvers) {
            for (event in heroesEvents()) {
                val message = GenericEventMessage(MessageType("probe"), event)
                resolver.resolve(message) // first call builds the per-type cache; count the second
                GetterCalls.calls.clear()
                val tags = resolver.resolve(message).map { "${it.key()}=${it.value()}" }.sorted()
                val calls = GetterCalls.calls.entries.sortedBy { it.key }
                    .joinToString { "${it.key.substringAfterLast('.')}()x${it.value}" }
                println("PROBE-UNIT|${resolver.javaClass.simpleName}|${event.javaClass.simpleName}|tags=$tags|getterCalls=[$calls]")
            }
        }
    }
}

/** Tags as the configured event store resolves them at append time (the decorated TagResolver component). */
@HeroesAxonSpringBootTest
class StoredTagsPr5387ProbeTest @Autowired constructor(private val configuration: Configuration) {

    @Test
    fun `stored tags of value-class events`() {
        val resolver = configuration.getComponent(TagResolver::class.java)
        for (event in heroesEvents()) {
            val message = GenericEventMessage(MessageType("probe"), event, mapOf("gameId" to "g-1", "playerId" to "p-1"))
            val tags = resolver.resolve(message).map { "${it.key()}=${it.value()}" }.sorted()
            println("PROBE-STORED|${event.javaClass.simpleName}|tags=$tags")
        }
    }
}
