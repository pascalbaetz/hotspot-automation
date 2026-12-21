package dev.pbaetz.hotspotautomation.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.pbaetz.hotspotautomation.domain.Prerequisites
import dev.pbaetz.hotspotautomation.hotspot.AccessibilityHotspotController
import dev.pbaetz.hotspotautomation.hotspot.AndroidPrerequisites
import dev.pbaetz.hotspotautomation.hotspot.QuickSettingsPanel

@Module
@InstallIn(SingletonComponent::class)
interface PlatformModule {
    @Binds
    fun bindPrerequisites(prerequisites: AndroidPrerequisites): Prerequisites

    @Binds
    fun bindQuickSettingsPanel(controller: AccessibilityHotspotController): QuickSettingsPanel
}
