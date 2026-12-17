package com.dddheroes.heroesofddd.astrologers.write

import java.util.*

@JvmInline
value class AstrologersId(val raw: String) {

    init {
        require(raw.isNotBlank()) { "Astrologers ID cannot be empty" }
    }

    // entity load criteria use id.toString() as the tag value; keep it equal to the stored tag (raw)
    override fun toString(): String = raw

    companion object {
        fun random() = AstrologersId(UUID.randomUUID().toString())
    }

}
