package app.shiika

import android.app.Application
import android.content.Context
import app.shiika.data.DatabaseFactory
import app.shiika.data.PoetryCoreDatabase
import app.shiika.data.UserDataDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.HiltAndroidApp
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@HiltAndroidApp
class ShiikaApplication : Application()

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun poetry(@ApplicationContext context: Context): PoetryCoreDatabase =
        DatabaseFactory.poetry(context)

    @Provides
    @Singleton
    fun user(@ApplicationContext context: Context): UserDataDatabase =
        DatabaseFactory.user(context)
}
