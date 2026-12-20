package dev.pbaetz.hotspotautomation.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.pbaetz.hotspotautomation.language.AppLanguageSetting
import dev.pbaetz.hotspotautomation.language.LocaleManagerAppLanguageSetting

@Module
@InstallIn(SingletonComponent::class)
interface LanguageModule {
    @Binds
    fun bindAppLanguageSetting(setting: LocaleManagerAppLanguageSetting): AppLanguageSetting
}
