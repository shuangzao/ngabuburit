package com.nezha.ngabuburit.di
import com.nezha.ngabuburit.BuildConfig
import com.nezha.ngabuburit.data.SessionStore
import com.nezha.ngabuburit.data.remote.Api
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton
@Module @InstallIn(SingletonComponent::class)
object NetworkModule {
    @Provides @Singleton fun okHttp(session: SessionStore): OkHttpClient =
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).writeTimeout(60, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val builder = chain.request().newBuilder()
                session.cachedToken?.let { builder.header("Authorization", "Bearer $it") }
                chain.proceed(builder.build())
            }.build()
    @Provides @Singleton fun api(client: OkHttpClient): Api =
        Retrofit.Builder().baseUrl(BuildConfig.API_BASE).client(client)
            .addConverterFactory(GsonConverterFactory.create()).build().create(Api::class.java)
}
