package com.umang.chatapp.di

import javax.inject.Qualifier

/** A process-lifetime scope for work that must outlive any screen: the socket, the outbox, calls. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope
