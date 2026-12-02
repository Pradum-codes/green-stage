package com.greenstage.data.model

data class Registration(
    val eventId: String,
    val registeredAt: Long,
    val checkedIn: Boolean = false,
    val checkedInAt: Long? = null
)
