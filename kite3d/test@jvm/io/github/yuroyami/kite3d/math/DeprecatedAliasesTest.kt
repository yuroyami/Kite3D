/*
 * Copyright (c) 2026 yuroyami - MIT.
 * JVM only, because common code cannot read what a function prints.
 */
package io.github.yuroyami.kite3d.math

import java.io.ByteArrayOutputStream
import java.io.PrintStream
import kotlin.test.Test
import kotlin.test.assertEquals

class DeprecatedAliasesTest {

    @Test
    @Suppress("DEPRECATION")
    fun theAliasesPrintNothing() {
        val printed = ByteArrayOutputStream()
        val before = System.out
        System.setOut(PrintStream(printed, true))
        try {
            ColorManagement.fromWorkingColorSpace(Color(0.5, 0.25, 0.125), ColorSpace.SRGB)
            ColorManagement.toWorkingColorSpace(Color(0.5, 0.25, 0.125), ColorSpace.SRGB)
        } finally {
            System.setOut(before)
        }
        assertEquals("", printed.toString())
    }
}
