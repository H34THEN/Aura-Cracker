package com.h34then.auracracker.ring.protocol

import java.util.UUID

object OuraBleUuids {
    val SERVICE: UUID = UUID.fromString("98ed0001-a541-11e4-b6a0-0002a5d5c51b")
    val WRITE: UUID = UUID.fromString("98ed0002-a541-11e4-b6a0-0002a5d5c51b")
    val NOTIFY: UUID = UUID.fromString("98ed0003-a541-11e4-b6a0-0002a5d5c51b")

    const val COMPANY_ID: Int = 0x02B2
}
