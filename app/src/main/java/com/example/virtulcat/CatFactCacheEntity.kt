package com.example.virtulcat

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cat_facts")
data class CatFactCacheEntity(
    @PrimaryKey
    val id: Int = 1,

    val fact: String,

    val updatedAt: Long
)