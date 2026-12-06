package com.itpens.kiossku.di

import com.itpens.kiossku.BuildConfig
import com.itpens.kiossku.data.api.*
import com.itpens.kiossku.data.api.SharedPrefsCookieJar
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.create
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object ApiClientModule {

    private val AUTH_BASE_URL = "${BuildConfig.KIOSSSKU_BASE_URL.trim('/')}/auth/"
    private val PRODUCT_BASE_URL = "${BuildConfig.KIOSSSKU_BASE_URL.trim('/')}/product/"

    @Singleton
    @Provides
    fun provideSharedPrefsCookieJar(
        sharedPrefsCookieJar : SharedPrefsCookieJar
    ) : okhttp3.CookieJar = sharedPrefsCookieJar

    /**
     * Authenticated OkHttpClient: Bearer token interceptor, 401 authenticator,
     * and a shared cookie jar. Used by all Kiossku clients.
     */
    @Singleton
    @Provides
    fun provideAuthenticatedOkHttpClient(
        authHeaderInterceptor : AuthHeaderInterceptor,
        tokenAuthenticator : TokenAuthenticator,
        cookieJar : okhttp3.CookieJar
    ) : OkHttpClient =
        OkHttpClient.Builder()
            .cookieJar(cookieJar)
            .addInterceptor(authHeaderInterceptor)
            .authenticator(tokenAuthenticator)
            .connectTimeout(DEFAULT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(DEFAULT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(DEFAULT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build()

    /**
     * Plain OkHttpClient for auth endpoints that must not go through the
     * interceptor path (refresh token & guest) so they are not recursive.
     */
    @Singleton
    @Provides
    @PlainAuthClient
    fun providePlainAuthOkHttpClient(
        cookieJar : okhttp3.CookieJar
    ) : OkHttpClient =
        OkHttpClient.Builder()
            .cookieJar(cookieJar)
            .connectTimeout(DEFAULT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(DEFAULT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(DEFAULT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build()

    /**
     * Main Retrofit (Kiossku base url) used by all Kiossku APIs
     * except refresh token.
     */
    @Singleton
    @Provides
    fun provideKiosskuRetrofit(
        authenticatedOkHttpClient : OkHttpClient
    ) : Retrofit =
        Retrofit.Builder()
            .baseUrl(BuildConfig.KIOSSSKU_BASE_URL)
            .client(authenticatedOkHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()

    /**
     * Separate Retrofit for plain auth endpoints (refresh token & guest),
     * using a client without the interceptor.
     */
    @Singleton
    @Provides
    @PlainAuthClient
    fun providePlainAuthRetrofit(
        @PlainAuthClient plainAuthOkHttpClient : OkHttpClient
    ) : Retrofit =
        Retrofit.Builder()
            .baseUrl(AUTH_BASE_URL)
            .client(plainAuthOkHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()

    @Singleton
    @Provides
    fun provideAuthApiClient(
        kiosskuRetrofit : Retrofit
    ) : AuthApi =
        kiosskuRetrofit.newBuilder()
            .baseUrl(AUTH_BASE_URL)
            .build()
            .create(AuthApi::class.java)

    /**
     * Plain AuthApi, built from a Retrofit without the interceptor, for
     * the refresh-token & guest endpoints.
     */
    @Singleton
    @Provides
    @PlainAuthClient
    fun providePlainAuthApi(
        @PlainAuthClient plainAuthRetrofit : Retrofit
    ) : AuthApi =
        plainAuthRetrofit.create(AuthApi::class.java)

    @Singleton
    @Provides
    fun provideDaerahApiClient() =
        Retrofit.Builder()
            .addConverterFactory(GsonConverterFactory.create())
            .baseUrl(BuildConfig.INDONESIA_REGION_BASE_URL)
            .build()
            .create<DaerahApi>()

    @Singleton
    @Provides
    fun provideGetProductApiClient(
        kiosskuRetrofit : Retrofit
    ) : GetProductApi =
        kiosskuRetrofit.newBuilder()
            .baseUrl(PRODUCT_BASE_URL)
            .build()
            .create(GetProductApi::class.java)

    @Singleton
    @Provides
    fun providePostProductApiClient(
        kiosskuRetrofit : Retrofit
    ) : PostProductApi =
        kiosskuRetrofit.newBuilder()
            .baseUrl(PRODUCT_BASE_URL)
            .build()
            .create(PostProductApi::class.java)

    @Singleton
    @Provides
    fun provideUserApiClient(
        kiosskuRetrofit : Retrofit
    ) : UserApi =
        kiosskuRetrofit.newBuilder()
            .baseUrl(AUTH_BASE_URL)
            .build()
            .create(UserApi::class.java)

    private const val DEFAULT_TIMEOUT_SECONDS = 30L
}
