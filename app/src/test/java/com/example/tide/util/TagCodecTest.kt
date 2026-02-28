package com.example.tide.util

import io.kotest.matchers.shouldBe
import org.junit.Test

class TagCodecTest {

    @Test
    fun `serialize and deserialize keeps unique normalized tags`() {
        val encoded = TagCodec.serialize(listOf(" Work ", "#urgent", "work", "Finance"))
        val decoded = TagCodec.deserialize(encoded)

        decoded shouldBe listOf("Work", "urgent", "Finance")
    }

    @Test
    fun `fromInput supports csv and separators`() {
        val parsed = TagCodec.fromInput("home, work; urgent\nerrands")

        parsed shouldBe listOf("home", "work", "urgent", "errands")
    }
}
