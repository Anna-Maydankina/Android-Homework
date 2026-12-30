package com.example.virtulcat

import kotlinx.coroutines.delay
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.HttpException
import retrofit2.Response
import java.net.UnknownHostException

class FakeCatApiSource(
    private val mode: String
) : CatApiSource {

    override suspend fun getRandomCat(): CatFactDto {

        return when (mode) {

            "slow" -> {
                delay(8000)

                CatFactDto(
                    fact = "Котики могут спать большую часть суток.",
                    length = 48
                )
            }

            "serverError" -> {
                throw HttpException(
                    Response.error<CatFactDto>(
                        500,
                        "Тестовая ошибка сервера"
                            .toResponseBody(
                                "text/plain".toMediaType()
                            )
                    )
                )
            }

            "offline" -> {
                throw UnknownHostException(
                    "Тестовый режим: сеть недоступна"
                )
            }

            else -> {
                CatFactDto(
                    fact = "Это тестовый факт о котиках.",
                    length = 31
                )
            }
        }
    }
}