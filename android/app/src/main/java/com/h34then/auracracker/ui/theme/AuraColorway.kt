package com.h34then.auracracker.ui.theme

enum class AuraColorway(val displayName: String) {
    CIRCE("Circe"),
    GHOST("Ghost"),
    TERMINAL_KITTIE("Terminal Kittie"),
    NIGHT_CITY("Night City"),
    EVA_COMMAND("EVA Command"),
    ;

    companion object {
        fun fromStored(value: String?): AuraColorway =
            entries.firstOrNull { it.name == value } ?: CIRCE
    }
}
