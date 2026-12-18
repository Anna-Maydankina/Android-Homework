package com.example.virtulcat

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context
    ): VirtualCatDatabase {
        return Room.databaseBuilder(
            context,
            VirtualCatDatabase::class.java,
            "virtulcat_database"
        )
            .addMigrations(
                VirtualCatDatabase.MIGRATION_1_2,
                VirtualCatDatabase.MIGRATION_2_3,
                VirtualCatDatabase.MIGRATION_3_4
            )
            .build()
    }

    @Provides
    fun provideCatDao(database: VirtualCatDatabase): CatDao {
        return database.catDao()
    }

    @Provides
    fun provideCatFactDao(database: VirtualCatDatabase): CatFactDao {
        return database.catFactDao()
    }

    @Provides
    fun provideCatCareEventDao(database: VirtualCatDatabase): CatCareEventDao {
        return database.catCareEventDao()
    }
}
