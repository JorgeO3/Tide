package com.example.tide.util

import com.example.tide.settings.CategoryColorToken
import io.kotest.matchers.shouldBe
import org.junit.Test

class CategoryColorCodecTest {

    @Test
    fun `decode and encode roundtrip`() {
        val raw = "work=PRIMARY;health=TERTIARY"
        val decoded = CategoryColorCodec.decode(raw)
        decoded["work"] shouldBe CategoryColorToken.PRIMARY
        decoded["health"] shouldBe CategoryColorToken.TERTIARY

        CategoryColorCodec.encode(decoded) shouldBe "health=TERTIARY;work=PRIMARY"
    }

    @Test
    fun `upsert and remove mapping`() {
        val upserted = CategoryColorCodec.upsert("", "Finance", CategoryColorToken.SECONDARY)
        upserted shouldBe "finance=SECONDARY"

        val removed = CategoryColorCodec.remove(upserted, "finance")
        removed shouldBe ""
    }
}
