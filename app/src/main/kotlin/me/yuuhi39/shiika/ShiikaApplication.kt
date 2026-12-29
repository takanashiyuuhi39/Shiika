package me.yuuhi39.shiika

import android.app.Application
import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.HiltAndroidApp
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import me.yuuhi39.shiika.data.AuthProvider
import me.yuuhi39.shiika.data.CacheOnlyProvider
import me.yuuhi39.shiika.data.DatabaseFactory
import me.yuuhi39.shiika.data.EncyclopediaProvider
import me.yuuhi39.shiika.data.EncyclopediaRepository
import me.yuuhi39.shiika.data.GuestAuthProvider
import me.yuuhi39.shiika.data.LocalEncyclopediaRepository
import me.yuuhi39.shiika.data.LocalPoetryRepository
import me.yuuhi39.shiika.data.LocalPrivacyConsentManager
import me.yuuhi39.shiika.data.LocalUserLibraryRepository
import me.yuuhi39.shiika.data.PoetryRepository
import me.yuuhi39.shiika.data.PrivacyConsentManager
import me.yuuhi39.shiika.data.UserLibraryRepository

@HiltAndroidApp
class ShiikaApplication : Application()

@Module
@InstallIn(SingletonComponent::class)
object LocalModule {
    @Provides
    @Singleton
    fun databases(@ApplicationContext context: Context) = DatabaseFactory(context)

    @Provides
    @Singleton
    fun privacy(): PrivacyConsentManager = LocalPrivacyConsentManager()

    @Provides
    fun auth(): AuthProvider = GuestAuthProvider

    @Provides
    fun poetry(db: DatabaseFactory): PoetryRepository = LocalPoetryRepository(db)

    @Provides
    fun library(db: DatabaseFactory, auth: AuthProvider): UserLibraryRepository =
        LocalUserLibraryRepository(db, auth)

    @Provides
    fun provider(db: DatabaseFactory): EncyclopediaProvider = CacheOnlyProvider(db)

    @Provides
    fun encyclopedia(provider: EncyclopediaProvider): EncyclopediaRepository =
        LocalEncyclopediaRepository(provider)
}
