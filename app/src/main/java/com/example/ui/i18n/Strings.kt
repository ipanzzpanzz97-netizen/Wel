package com.example.ui.i18n

import com.example.data.model.AppLanguage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object LunoStrings {
    fun navDashboard(lang: AppLanguage) = if (lang == AppLanguage.BM) "Utama" else "Dashboard"
    fun navMarkets(lang: AppLanguage) = if (lang == AppLanguage.BM) "Pasaran" else "Markets"
    fun navChart(lang: AppLanguage) = if (lang == AppLanguage.BM) "Carta" else "Chart"
    fun navResearch(lang: AppLanguage) = if (lang == AppLanguage.BM) "AI Riset" else "AI Research"
    fun navHub(lang: AppLanguage) = if (lang == AppLanguage.BM) "Hub & Lab" else "Hub & Lab"

    fun researchOnlyBanner(lang: AppLanguage) = if (lang == AppLanguage.BM) {
        "PENYELIDIKAN & SIMULASI KERTAS SAHAJA • Tiada pelaksanaan wang sebenar"
    } else {
        "RESEARCH & PAPER SIMULATION ONLY • No real-money execution"
    }

    fun refresh(lang: AppLanguage) = if (lang == AppLanguage.BM) "Muat Semula" else "Refresh"
    fun lastPrice(lang: AppLanguage) = if (lang == AppLanguage.BM) "Harga Terakhir" else "Last Price"
    fun bidAskSpread(lang: AppLanguage) = if (lang == AppLanguage.BM) "Bid / Ask & Spread" else "Bid / Ask & Spread"
    fun setupScoreLabel(lang: AppLanguage) = if (lang == AppLanguage.BM) "Skor Keutamaan Setup (Bukan Kebarangkalian)" else "Setup Priority Score (Not Probability)"
    fun runDeepAnalysis(lang: AppLanguage) = if (lang == AppLanguage.BM) "Analisis Mendalam (Gemini + DeepSeek)" else "Deep Analysis (Gemini + DeepSeek)"
    fun runRoutineScan(lang: AppLanguage) = if (lang == AppLanguage.BM) "Imbasan Rutin (Pantas)" else "Routine Scan (Fast)"
    fun uploadChartImage(lang: AppLanguage) = if (lang == AppLanguage.BM) "Muat Naik Tangkapan Skrin Carta" else "Upload Chart Screenshot"
    fun registerForecast(lang: AppLanguage) = if (lang == AppLanguage.BM) "Daftar Ramalan Kekal" else "Register Immutable Forecast"

    fun formatUtcOrLocal(utcMs: Long, timezoneId: String): String {
        if (utcMs <= 0L) return "N/A"
        val sdf = SimpleDateFormat("dd MMM HH:mm:ss", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone(timezoneId)
        val tzShort = if (timezoneId == "Asia/Kuala_Lumpur") "MYT" else timezoneId
        return "${sdf.format(Date(utcMs))} $tzShort"
    }
}
