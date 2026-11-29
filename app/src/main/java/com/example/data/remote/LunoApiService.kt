package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Query

@JsonClass(generateAdapter = true)
data class LunoTickersResponse(
    val tickers: List<LunoTickerDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class LunoTickerDto(
    val pair: String = "",
    val timestamp: Long = 0L,
    val bid: String? = null,
    val ask: String? = null,
    @Json(name = "last_trade") val lastTrade: String? = null,
    @Json(name = "rolling_24_hour_volume") val rolling24HourVolume: String? = null,
    val status: String? = null
)

@JsonClass(generateAdapter = true)
data class LunoOrderBookResponse(
    val timestamp: Long = 0L,
    val bids: List<LunoOrderDto> = emptyList(),
    val asks: List<LunoOrderDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class LunoOrderDto(
    val price: String = "0",
    val volume: String = "0"
)

@JsonClass(generateAdapter = true)
data class LunoTradesResponse(
    val trades: List<LunoTradeDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class LunoTradeDto(
    val sequence: Long = 0L,
    val timestamp: Long = 0L,
    val price: String = "0",
    val volume: String = "0",
    @Json(name = "is_buy") val isBuy: Boolean = false
)

@JsonClass(generateAdapter = true)
data class LunoCandlesResponse(
    val pair: String = "",
    val duration: Int = 0,
    val candles: List<LunoCandleDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class LunoCandleDto(
    val timestamp: Long = 0L,
    val open: String = "0",
    val close: String = "0",
    val high: String = "0",
    val low: String = "0",
    val volume: String = "0"
)

interface LunoApiService {
    @GET("api/1/tickers")
    suspend fun getTickers(): LunoTickersResponse

    @GET("api/1/ticker")
    suspend fun getTicker(@Query("pair") pair: String): LunoTickerDto

    @GET("api/1/orderbook_top")
    suspend fun getOrderBookTop(@Query("pair") pair: String): LunoOrderBookResponse

    @GET("api/1/trades")
    suspend fun getTrades(@Query("pair") pair: String): LunoTradesResponse

    @GET("api/exchange/1/candles")
    suspend fun getCandles(
        @Header("Authorization") basicAuth: String,
        @Query("pair") pair: String,
        @Query("since") sinceMs: Long,
        @Query("duration") durationSeconds: Int
    ): LunoCandlesResponse
}
