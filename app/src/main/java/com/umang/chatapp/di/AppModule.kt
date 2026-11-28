package com.umang.chatapp.di

import com.umang.chatapp.data.repository.AuthRepositoryImpl
import com.umang.chatapp.data.repository.ChatRepositoryImpl
import com.umang.chatapp.data.repository.ContactRepositoryImpl
import com.umang.chatapp.data.repository.ProfileRepositoryImpl
import com.umang.chatapp.domain.repository.AuthRepository
import com.umang.chatapp.domain.repository.ChatRepository
import com.umang.chatapp.domain.repository.ContactRepository
import com.umang.chatapp.domain.repository.ProfileRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AppModule {

    @Singleton
    @Binds
    abstract fun bindAuthRepository(impl: AuthRepositoryImpl): AuthRepository

    @Singleton
    @Binds
    abstract fun bindProfileRepository(impl: ProfileRepositoryImpl): ProfileRepository

    @Singleton
    @Binds
    abstract fun bindContactRepository(impl: ContactRepositoryImpl): ContactRepository

    @Singleton
    @Binds
    abstract fun bindChatRepository(impl: ChatRepositoryImpl): ChatRepository
}
