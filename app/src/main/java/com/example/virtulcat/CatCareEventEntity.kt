package com.example.virtulcat

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "cat_care_events",
    foreignKeys = [
        ForeignKey(
            entity = CatEntity::class,
            parentColumns = ["id"],
            childColumns = ["catId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("catId")
    ]
)
data class CatCareEventEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,

    val catId: Int,

    val action: String,

    val createdAt: Long,

    val hungerAfter: Int,
    val energyAfter: Int,
    val happinessAfter: Int
)