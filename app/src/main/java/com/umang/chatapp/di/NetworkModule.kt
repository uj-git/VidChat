package com.umang.chatapp.di

import android.util.Log
import com.squareup.moshi.Moshi
import com.umang.chatapp.BuildConfig
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import com.umang.chatapp.data.remote.AuthInterceptor
import com.umang.chatapp.data.remote.BASE_URL
import com.umang.chatapp.data.remote.InstantJsonAdapter
import com.umang.chatapp.data.remote.LocalDateTimeJsonAdapter
import com.umang.chatapp.data.remote.api.AuthApi
import com.umang.chatapp.data.remote.api.CallApi
import com.umang.chatapp.data.remote.api.ChatApi
import com.umang.chatapp.data.remote.api.ContactApi
import com.umang.chatapp.data.remote.api.UserApi
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

private val TOKEN_QUERY = Regex("token=[^&\\s]+")

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideMoshi(): Moshi = Moshi.Builder()
        .add(InstantJsonAdapter())
        .add(LocalDateTimeJsonAdapter())
        .add(KotlinJsonAdapterFactory())
        .build()

    @Provides
    @Singleton
    fun provideOkHttpClient(authInterceptor: AuthInterceptor): OkHttpClient {
        // The WebSocket handshake carries the JWT as `?token=`, so it would otherwise land in logcat.
        val logging = HttpLoggingInterceptor { message ->
            Log.i("OkHttp", message.replace(TOKEN_QUERY, "token=<redacted>"))
        }.apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BODY else HttpLoggingInterceptor.Level.NONE
            redactHeader("Authorization")
        }
        return OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .addInterceptor(logging)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            // WebSocket keepalive: a socket whose network silently died fails within ~2 intervals
            // instead of looking connected until the next write, which is what triggers a reconnect.
            .pingInterval(20, TimeUnit.SECONDS)
            .build()
    }

    @Provides
    @Singleton
    fun provideRetrofit(okHttpClient: OkHttpClient, moshi: Moshi): Retrofit = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()

    @Provides
    @Singleton
    fun provideAuthApi(retrofit: Retrofit): AuthApi = retrofit.create(AuthApi::class.java)

    @Provides
    @Singleton
    fun provideUserApi(retrofit: Retrofit): UserApi = retrofit.create(UserApi::class.java)

    @Provides
    @Singleton
    fun provideContactApi(retrofit: Retrofit): ContactApi = retrofit.create(ContactApi::class.java)

    @Provides
    @Singleton
    fun provideChatApi(retrofit: Retrofit): ChatApi = retrofit.create(ChatApi::class.java)

    @Provides
    @Singleton
    fun provideCallApi(retrofit: Retrofit): CallApi = retrofit.create(CallApi::class.java)
}
