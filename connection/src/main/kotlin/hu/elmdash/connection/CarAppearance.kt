package hu.elmdash.connection

/** Purely cosmetic settings. RGB is always opaque, independent of the app theme. */
data class CarAppearance(val plate: String = "", val rgb: Int = RED, val name: String = "", val tintedRearWindows: Boolean = true) {
    companion object {
        const val DEFAULT_NAME = "Chevrolet Kalos"
        const val MAX_NAME_LENGTH = 32
        const val RED = 0xFF0810
        const val MAX_PLATE_LENGTH = 12

        fun normalizedPlate(input: String): String = input.trim().uppercase()
            .replace('–', '-').replace('—', '-').replace('‑', '-')
            .replace(Regex(" +"), " ")

        fun validPlate(text: String): Boolean = text.isEmpty() ||
            (text.length <= MAX_PLATE_LENGTH && text.any { it.isLetterOrDigit() } &&
                text.all { it.isLetterOrDigit() || it == ' ' || it == '-' })
    }

    val displayName: String get() = name.trim().ifEmpty { DEFAULT_NAME }

    init {
        require(rgb in 0..0xFFFFFF && validPlate(plate))
    }
}
