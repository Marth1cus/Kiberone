package com.kiberzapis.app.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import com.kiberzapis.app.data.local.KiberzapisDao
import com.kiberzapis.app.data.local.KiberzapisDatabase
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object LocalDataModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): KiberzapisDatabase =
        Room.databaseBuilder(context, KiberzapisDatabase::class.java, "kiberzapis.db")
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    fun provideDao(database: KiberzapisDatabase): KiberzapisDao = database.dao()
}
