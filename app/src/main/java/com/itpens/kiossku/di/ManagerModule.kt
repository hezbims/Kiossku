package com.itpens.kiossku.di

import com.itpens.kiossku.data.api.SharedPrefsCookieJar
import com.itpens.kiossku.data.local.SharedPrefsSessionStore
import com.itpens.kiossku.domain.ISessionCookieStore
import com.itpens.kiossku.domain.ISessionStore
import com.itpens.kiossku.ui.utils.IToastDisplayer
import com.itpens.kiossku.ui.utils.ToastDisplayer
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@InstallIn(SingletonComponent::class)
@Module
abstract class ManagerModule {

    @Singleton
    @Binds
    abstract fun provideSessionStore(
        sessionStore : SharedPrefsSessionStore
    ) : ISessionStore

    @Singleton
    @Binds
    abstract fun provideSessionCookieStore(
        cookieStore : SharedPrefsCookieJar
    ) : ISessionCookieStore

    @Singleton
    @Binds
    abstract fun provideToastDisplayer(
        toastDisplayer : ToastDisplayer
    ) : IToastDisplayer
}
