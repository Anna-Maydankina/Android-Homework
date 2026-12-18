package com.example.virtulcat

interface CatApiSource {

    suspend fun getRandomCat(): CatFactDto
}