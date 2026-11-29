package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

@JsonClass(generateAdapter = true)
data class CryptoCompareHistoResponse(
    @Json(name = "Response") val response: String = "",
    @Json(name = "Message") val message: String? = null,
    @Json(name = "Data") val data: CryptoCompareHistoWrapper? = null
)

@JsonClass(generateAdapter = true)
data class CryptoCompareHistoWrapper(
    @Json(name = "Data") val candles: List<CryptoCompareCandleDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class CryptoCompareCandleDto(
    val time: Long = 0L,
    val high: Double = 0.0,
    val low: Double = 0.0,
    val open: Double = 0.0,
    val close: Double = 0.0,
    val volumefrom: Double = 0.0,
    val volumeto: Double = 0.0
)

@JsonClass(generateAdapter = true)
data class CryptoCompareNewsResponse(
    @Json(name = "Data") val data: List<CryptoCompareNewsDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class CryptoCompareNewsDto(
    val id: String = "",
    @Json(name = "published_on") val publishedOn: Long = 0L,
    val title: String = "",
    val url: String = "",
    val source: String = "",
    val body: String = "",
    val categories: String = "",
    @Json(name = "source_info") val sourceInfo: CryptoCompareSourceInfo? = null
)

@JsonClass(generateAdapter = true)
data class CryptoCompareSourceInfo(
    val name: String = ""
)

interface PublicMarketDataService {
    @GET("data/v2/{endpoint}")
    suspend fun getCandles(
        @Path("endpoint") endpoint: String,
        @Query("fsym") fsym: String,
        @Query("tsym") tsym: String,
        @Query("limit") limit: Int = 120,
        @Query("aggregate") aggregate: Int = 1
    ): CryptoCompareHistoResponse

    @GET("data/v2/news/")
    suspend fun getLatestNews(
        @Query("lang") lang: String = "EN",
        @Query("categories") categories: String? = null
    ): CryptoCompareNewsResponse
}
