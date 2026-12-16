package com.kubukubukuku.shalatguard.domain

data class ReasonValidationResult(
    val isValid: Boolean,
    val normalizedReason: String,
    val errorMessage: String? = null
)

object EmergencyReasonValidator {
    const val MIN_LENGTH = 10
    const val MIN_LETTERS = 6
    const val MIN_DISTINCT_LETTERS = 4

    private val WHITESPACE_REGEX = Regex("\\s+")

    fun validate(rawInput: String): ReasonValidationResult {
        val normalized = rawInput.trim().replace(WHITESPACE_REGEX, " ")
        if (normalized.length < MIN_LENGTH) {
            return ReasonValidationResult(
                isValid = false,
                normalizedReason = normalized,
                errorMessage = "Tulis alasan minimal 10 karakter (saat ini ${normalized.length}/10)."
            )
        }

        val letterCount = normalized.count { it.isLetter() }
        val distinctLetters = normalized
            .filter { it.isLetter() }
            .map { it.lowercaseChar() }
            .toSet()
            .size

        if (letterCount < MIN_LETTERS || distinctLetters < MIN_DISTINCT_LETTERS) {
            return ReasonValidationResult(
                isValid = false,
                normalizedReason = normalized,
                errorMessage = "Tulis alasan yang jelas menggunakan kata-kata (bukan angka atau huruf berulang)."
            )
        }

        return ReasonValidationResult(
            isValid = true,
            normalizedReason = normalized,
            errorMessage = null
        )
    }
}
