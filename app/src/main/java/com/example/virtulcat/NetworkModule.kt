
package com.example.virtulcat

import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideJson(): Json {
        return Json {
            ignoreUnknownKeys = true
        }
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        val loggingInterceptor = Interceptor { chain ->
            val request = chain.request()

            Log.i(
                "CatApi",
                "Запрос: ${request.method} ${request.url}"
            )

            try {
                val response = chain.proceed(request)

                Log.i(
                    "CatApi",
                    "Ответ сервера: ${response.code} ${response.message}"
                )

                response
            } catch (exception: Exception) {
                Log.e(
                    "CatApi",
                    "Ошибка запроса: ${exception.message}",
                    exception
                )
                throw exception
            }
        }

        return OkHttpClient.Builder()
            .addInterceptor(loggingInterceptor)
            .build()
    }

    @Provides
    @Singleton
    fun provideRetrofit(
        json: Json,
        client: OkHttpClient
    ): Retrofit {
        return Retrofit.Builder()
            .baseUrl("https://catfact.ninja/")
            .client(client)
            .addConverterFactory(
                json.asConverterFactory(
                    "application/json".toMediaType()
                )
            )
            .build()
    }

    @Provides
    @Singleton
    fun provideCatApi(retrofit: Retrofit): CatApi {
        return retrofit.create(CatApi::class.java)
    }

    @Provides
    @Singleton
    fun provideCatApiSource(
        api: CatApi,
        @ApplicationContext context: Context
    ): CatApiSource {

        val appInfo = context.packageManager.getApplicationInfo(
            context.packageName,
            PackageManager.GET_META_DATA
        )

        val mode = appInfo.metaData
            ?.getString("com.example.virtulcat.API_MODE")
            ?: "normal"

        return when (mode) {
            "normal" -> object : CatApiSource {
                override suspend fun getRandomCat(): CatFactDto {
                    return api.getRandomCat()
                }
            }

            "slow" -> FakeCatApiSource("slow")

            "serverError" -> FakeCatApiSource("serverError")

            "offline" -> FakeCatApiSource("offline")

            else -> FakeCatApiSource("normal")
        }
    }
}