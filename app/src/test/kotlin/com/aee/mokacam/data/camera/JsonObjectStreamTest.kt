package com.aee.mokacam.data.camera

import org.junit.Assert.assertEquals
import org.junit.Test

class JsonObjectStreamTest {
    private val objects = listOf(
        """{"a":1}""",
        """{"b":{"c":"}"},"d":"[{\"x\":1}]"}""",
        """{"e":"\"quoted\"","f":[{}, {"g":2}]}""",
    )

    @Test
    fun extractsObjectsFragmentedAtEveryCharacter() {
        val stream = JsonObjectStream()
        val extracted = mutableListOf<String>()
        objects.joinToString("").forEach { char ->
            extracted += stream.append(char.toString())
        }
        assertEquals(objects, extracted)
    }

    @Test
    fun extractsObjectsFromSingleChunk() {
        val stream = JsonObjectStream()
        assertEquals(objects, stream.append(objects.joinToString("")))
    }

    @Test
    fun ignoresLeadingGarbage() {
        val stream = JsonObjectStream()
        val result = stream.append("noise\n  ") + stream.append(objects[0])
        assertEquals(listOf(objects[0]), result)
    }
}
