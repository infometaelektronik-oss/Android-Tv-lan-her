package com.example.data

import com.example.R
import com.example.model.SeriesChannelItem

object SeriesChannelsCatalog {

    val channels: List<SeriesChannelItem> = listOf(
        SeriesChannelItem(
            id = "kanald",
            name = "Kanal D",
            subtitle = "kanald.com.tr/diziler",
            url = "https://www.kanald.com.tr/diziler",
            logoRes = R.drawable.logo_ch_kanald
        ),
        SeriesChannelItem(
            id = "startv",
            name = "Star TV",
            subtitle = "startv.com.tr/dizi",
            url = "https://www.startv.com.tr/dizi",
            logoRes = R.drawable.logo_ch_startv
        ),
        SeriesChannelItem(
            id = "showtv",
            name = "Show TV",
            subtitle = "showtv.com.tr/dizi",
            url = "https://www.showtv.com.tr/dizi",
            logoRes = R.drawable.logo_ch_showtv
        ),
        SeriesChannelItem(
            id = "atv",
            name = "ATV",
            subtitle = "atv.com.tr/diziler",
            url = "https://www.atv.com.tr/diziler",
            logoRes = R.drawable.logo_ch_atv
        ),
        SeriesChannelItem(
            id = "trt1",
            name = "TRT 1",
            subtitle = "trt1.com.tr/diziler",
            url = "https://www.trt1.com.tr/diziler",
            logoRes = R.drawable.logo_ch_trt1
        ),
        SeriesChannelItem(
            id = "nowtv",
            name = "NOW (Fox TV)",
            subtitle = "nowtv.com.tr/dizi",
            url = "https://www.nowtv.com.tr/dizi",
            logoRes = R.drawable.logo_ch_nowtv
        )
    )

    fun findLogoForUrl(url: String): Int {
        val lower = url.lowercase()
        return channels.firstOrNull { ch ->
            val domain = ch.subtitle.substringBefore("/")
            lower.contains(domain)
        }?.logoRes ?: 0
    }
}
