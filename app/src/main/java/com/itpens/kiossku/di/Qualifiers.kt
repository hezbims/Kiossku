package com.itpens.kiossku.di

import javax.inject.Qualifier

/**
 * Marks an [com.itpens.kiossku.data.api.AuthApi] built without
 * AuthHeaderInterceptor / TokenAuthenticator, for auth endpoints that
 * must not go through the interceptor path: refresh token & guest.
 *
 * Prevents infinite loops and circular dependencies.
 */
@Qualifier
@Retention(AnnotationRetention.RUNTIME)
annotation class PlainAuthClient
