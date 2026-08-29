package com.h34then.auracracker.ring.protocol

object RingProtocolTags {
    const val GET_FIRMWARE: Int = 0x08
    const val FIRMWARE_RESPONSE: Int = 0x09
    const val GET_BATTERY: Int = 0x0C
    const val BATTERY_RESPONSE: Int = 0x0D
    const val EXTENDED: Int = 0x2F

    const val EXT_GET_AUTH_NONCE: Int = 0x2B
    const val EXT_AUTH_NONCE_RESPONSE: Int = 0x2C
    const val EXT_AUTHENTICATE: Int = 0x2D
    const val EXT_AUTHENTICATE_RESPONSE: Int = 0x2E
    const val EXT_AUTH_STATUS_RESPONSE: Int = 0x2F
}

object RingAuthResults {
    const val SUCCESS: Int = 0x00
    const val AUTHENTICATION_ERROR: Int = 0x01
    const val IN_FACTORY_RESET: Int = 0x02
    const val NOT_ORIGINAL_ONBOARDED_DEVICE: Int = 0x03

    fun label(code: Int): String = when (code) {
        SUCCESS -> "success"
        AUTHENTICATION_ERROR -> "authentication_error"
        IN_FACTORY_RESET -> "in_factory_reset"
        NOT_ORIGINAL_ONBOARDED_DEVICE -> "not_original_onboarded_device"
        else -> "unknown"
    }
}
