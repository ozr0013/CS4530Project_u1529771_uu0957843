package com.cs4530.drawingapp.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "drawings")
data class DrawingEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val imageFileName: String,
    val strokesJson: String,
    /** The `user_drawings` document this drawing was last backed up to, if any. */
    val cloudDocId: String? = null,
    /** The uid that owns [cloudDocId], so another account on this device makes its own backup. */
    val cloudOwnerId: String? = null,
    /** The Firebase uid of the account that made this drawing on this device; null = no account. */
    val ownerUid: String? = null
)
