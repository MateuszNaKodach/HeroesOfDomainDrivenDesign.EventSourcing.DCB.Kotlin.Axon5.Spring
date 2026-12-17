package com.dddheroes.heroesofddd.shared.domain.identifiers

import java.util.*

@JvmInline
value class ArmyId(val raw: String) {

    init {
        require(raw.isNotBlank()) { "Army ID cannot be empty" }
    }

    // entity load criteria use id.toString() as the tag value; keep it equal to the stored tag (raw)
    override fun toString(): String = raw

    companion object {
        fun random() = ArmyId(UUID.randomUUID().toString())
    }

}