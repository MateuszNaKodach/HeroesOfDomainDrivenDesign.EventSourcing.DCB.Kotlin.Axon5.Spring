package com.dddheroes.heroesofddd.shared.domain.identifiers

import java.util.*

@JvmInline
value class ResourcesPoolId(val raw: String) {

    init {
        require(raw.isNotBlank()) { "Resources Pool ID cannot be empty" }
    }

    // entity load criteria use id.toString() as the tag value; keep it equal to the stored tag (raw)
    override fun toString(): String = raw

    companion object {
        fun random() = ResourcesPoolId(UUID.randomUUID().toString())
    }

}