package com.dddheroes.heroesofddd.probe

import org.axonframework.common.configuration.Configuration
import org.axonframework.eventsourcing.eventstore.TagResolver
import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.ApplicationListener
import org.springframework.context.annotation.Bean
import org.springframework.context.event.ContextRefreshedEvent

/**
 * Probe for AF PR 5387: registers AnnotationBasedKotlinTagResolver as a TagResolver bean, the Spring Boot way its docs
 * give, when -Dprobe.kotlinTagResolver=true. Reflection keeps it compiling against AF versions without the class.
 * Always logs the TagResolver the Axon configuration uses.
 */
@AutoConfiguration
class KotlinTagResolverProbeAutoConfiguration {

    @Bean
    @ConditionalOnProperty(name = ["probe.kotlinTagResolver"], havingValue = "true")
    fun kotlinTagResolver(): TagResolver =
        Class.forName("org.axonframework.extension.kotlin.eventsourcing.AnnotationBasedKotlinTagResolver")
            .getDeclaredConstructor().newInstance() as TagResolver

    @Bean
    fun tagResolverReporter() = ApplicationListener<ContextRefreshedEvent> { e ->
        e.applicationContext.getBeanProvider(Configuration::class.java).ifAvailable { c ->
            println("PROBE-RESOLVER " + describe(c.getComponent(TagResolver::class.java), 0))
        }
    }

    private fun describe(o: Any?, depth: Int): String {
        if (o == null || depth > 3) return o.toString()
        val name = o.javaClass.simpleName
        if (!o.javaClass.name.startsWith("org.axonframework")) return name
        val inner = generateSequence(o.javaClass as Class<*>) { it.superclass }.takeWhile { it != Any::class.java }
            .flatMap { it.declaredFields.asSequence() }
            .filterNot { java.lang.reflect.Modifier.isStatic(it.modifiers) }
            .flatMap { f ->
                val v = runCatching { f.isAccessible = true; f.get(o) }.getOrNull()
                when (v) {
                    is TagResolver -> sequenceOf(v)
                    is Collection<*> -> v.asSequence().filterIsInstance<TagResolver>()
                    else -> emptySequence()
                }
            }.map { describe(it, depth + 1) }.toList()
        return if (inner.isEmpty()) name else "$name[${inner.joinToString()}]"
    }
}
