/*
 * Cobalt - A universal capture and personal knowledge archive
 * Copyright (C) 2026 Hanan Bhatti
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.hanan_bhatti.cobalt.data.remote

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface TmdbApiService {
    @GET("search/multi")
    suspend fun searchMulti(
        @Query("query") query: String,
        @Query("api_key") apiKey: String
    ): TmdbMultiSearchResponse

    @GET("movie/{id}")
    suspend fun getMovieDetails(
        @Path("id") id: Int,
        @Query("api_key") apiKey: String,
        @Query("append_to_response") append: String = "videos,watch/providers"
    ): TmdbDetailsResponse

    @GET("tv/{id}")
    suspend fun getTvDetails(
        @Path("id") id: Int,
        @Query("api_key") apiKey: String,
        @Query("append_to_response") append: String = "videos,watch/providers"
    ): TmdbDetailsResponse

    @GET("tv/{id}/season/{season_number}")
    suspend fun getTvSeasonDetails(
        @Path("id") id: Int,
        @Path("season_number") seasonNumber: Int,
        @Query("api_key") apiKey: String
    ): TmdbSeasonDetailsResponse

    @GET("tv/{id}/credits")
    suspend fun getTvCredits(
        @Path("id") id: Int,
        @Query("api_key") apiKey: String
    ): TmdbCreditsResponse

    @GET("movie/{id}/credits")
    suspend fun getMovieCredits(
        @Path("id") id: Int,
        @Query("api_key") apiKey: String
    ): TmdbCreditsResponse
}

interface JikanApiService {
    @GET("anime")
    suspend fun searchAnime(
        @Query("q") query: String,
        @Query("limit") limit: Int = 10
    ): JikanAnimeSearchResponse

    @GET("manga")
    suspend fun searchManga(@Query("q") query: String, @Query("limit") limit: Int = 10): JikanAnimeSearchResponse

    @GET("anime/{id}/streaming")
    suspend fun getAnimeStreaming(
        @Path("id") id: Int
    ): JikanStreamingResponse
}

interface OmdbApiService {
    @GET("/")
    suspend fun getByImdbId(
        @Query("i") imdbId: String,
        @Query("apikey") apiKey: String = "trilogy"
    ): OmdbResponse
}

object MediaApiClient {
    private const val TMDB_BASE_URL = "https://api.themoviedb.org/3/"
    private const val JIKAN_BASE_URL = "https://api.jikan.moe/v4/"
    private const val OMDB_BASE_URL = "https://www.omdbapi.com/"

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient = okhttp3.OkHttpClient.Builder()
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header("User-Agent", "Cobalt-AndroidApp/${com.hanan_bhatti.cobalt.BuildConfig.VERSION_NAME} (https://github.com/hanan-bhatti/cobalt)")
                .header("Accept", "application/json")
                .build()
            chain.proceed(request)
        }
        .connectTimeout(12, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
        .writeTimeout(12, java.util.concurrent.TimeUnit.SECONDS)
        .callTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
        .build()

    val tmdbApiService: TmdbApiService by lazy {
        Retrofit.Builder()
            .baseUrl(TMDB_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(TmdbApiService::class.java)
    }

    @Volatile private var configuredJikan: Pair<String, JikanApiService>? = null
    fun jikanService(baseUrl: String): JikanApiService {
        val validated = com.hanan_bhatti.cobalt.media.MediaProviderSettings.validateJikanUrl(baseUrl)
        configuredJikan?.takeIf { it.first == validated }?.let { return it.second }
        return synchronized(this) {
            configuredJikan?.takeIf { it.first == validated }?.second ?: Retrofit.Builder()
                .baseUrl(validated).client(okHttpClient.newBuilder().followRedirects(false).followSslRedirects(false).build())
                .addConverterFactory(MoshiConverterFactory.create(moshi)).build().create(JikanApiService::class.java)
                .also { configuredJikan = validated to it }
        }
    }

    val jikanApiService: JikanApiService by lazy {
        Retrofit.Builder()
            .baseUrl(JIKAN_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(JikanApiService::class.java)
    }

    val omdbApiService: OmdbApiService by lazy {
        Retrofit.Builder()
            .baseUrl(OMDB_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(OmdbApiService::class.java)
    }
}

val tmdbApiService: TmdbApiService get() = MediaApiClient.tmdbApiService
val jikanApiService: JikanApiService get() = MediaApiClient.jikanApiService
val omdbApiService: OmdbApiService get() = MediaApiClient.omdbApiService
