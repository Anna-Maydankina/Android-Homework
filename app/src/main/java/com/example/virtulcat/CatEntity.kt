package com.example.virtulcat

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cats")
data class CatEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,

    val name: String,

    val hunger: Int,
    val energy: Int,
    val happiness: Int,

    val note: String = ""
)