package dev.pbaetz.hotspotautomation.di

import javax.inject.Qualifier

/** A coroutine scope that lives as long as the app process. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope
