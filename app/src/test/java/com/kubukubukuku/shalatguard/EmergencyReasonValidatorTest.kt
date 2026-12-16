package com.kubukubukuku.shalatguard

import com.kubukubukuku.shalatguard.domain.EmergencyReasonValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EmergencyReasonValidatorTest {

    @Test
    fun rejectsEmptyAndWhitespaceOnly() {
        val emptyResult = EmergencyReasonValidator.validate("")
        assertFalse(emptyResult.isValid)
        assertEquals("", emptyResult.normalizedReason)
        assertEquals("Tulis alasan minimal 10 karakter (saat ini 0/10).", emptyResult.errorMessage)

        val whitespaceResult = EmergencyReasonValidator.validate("   \n\t  ")
        assertFalse(whitespaceResult.isValid)
        assertEquals("", whitespaceResult.normalizedReason)
        assertEquals("Tulis alasan minimal 10 karakter (saat ini 0/10).", whitespaceResult.errorMessage)
    }

    @Test
    fun rejectsReasonsShorterThanMinimumLength() {
        val result = EmergencyReasonValidator.validate("  darurat  ")
        assertFalse(result.isValid)
        assertEquals("darurat", result.normalizedReason)
        assertEquals("Tulis alasan minimal 10 karakter (saat ini 7/10).", result.errorMessage)
    }

    @Test
    fun rejectsNumericOnlyInput() {
        val result = EmergencyReasonValidator.validate("1234567890")
        assertFalse(result.isValid)
        assertEquals("1234567890", result.normalizedReason)
        assertEquals(
            "Tulis alasan yang jelas menggunakan kata-kata (bukan angka atau huruf berulang).",
            result.errorMessage
        )
    }

    @Test
    fun rejectsRepeatedLetters() {
        val result = EmergencyReasonValidator.validate("aaaaaaaaaa")
        assertFalse(result.isValid)
        assertEquals("aaaaaaaaaa", result.normalizedReason)
        assertEquals(
            "Tulis alasan yang jelas menggunakan kata-kata (bukan angka atau huruf berulang).",
            result.errorMessage
        )
    }

    @Test
    fun acceptsValidReasonWithCollapsedWhitespace() {
        val result = EmergencyReasonValidator.validate("   Ada   telepon\n\tdarurat   keluarga  ")
        assertTrue(result.isValid)
        assertEquals("Ada telepon darurat keluarga", result.normalizedReason)
        assertNull(result.errorMessage)
    }

    @Test
    fun acceptsNormalIndonesianReason() {
        val result = EmergencyReasonValidator.validate("Ada telepon darurat keluarga")
        assertTrue(result.isValid)
        assertEquals("Ada telepon darurat keluarga", result.normalizedReason)
        assertNull(result.errorMessage)
    }
}
