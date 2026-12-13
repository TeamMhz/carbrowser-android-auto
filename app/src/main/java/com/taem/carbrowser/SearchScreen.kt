package com.taem.carbrowser

import android.net.Uri
import android.util.Patterns
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ItemList
import androidx.car.app.model.Row
import androidx.car.app.model.SearchTemplate
import androidx.car.app.model.Template

/** Uses the head unit's own keyboard to type a URL or a search query. */
class SearchScreen(
    carContext: CarContext,
    private val onOpen: (String) -> Unit,
) : Screen(carContext) {

    private var text = ""

    private fun open(url: String) {
        screenManager.pop()
        onOpen(url)
    }

    override fun onGetTemplate(): Template {
        val items = ItemList.Builder()
        val q = text.trim()
        if (q.isEmpty()) {
            items.addItem(row("YouTube", "m.youtube.com") { open("https://m.youtube.com/") })
            items.addItem(row("Google", "www.google.com") { open("https://www.google.com/") })
            items.addItem(row("หน้าแรก", "เมนูหลักของแอป") { open(SurfaceRenderer.HOME_URL) })
        } else {
            if (looksLikeUrl(q)) {
                items.addItem(row("เปิดเว็บ", toUrl(q)) { open(toUrl(q)) })
            }
            items.addItem(row("ค้นหาใน YouTube", q) { open(youtubeSearch(q)) })
            items.addItem(row("ค้นหาใน Google", q) { open(googleSearch(q)) })
        }

        return SearchTemplate.Builder(object : SearchTemplate.SearchCallback {
            override fun onSearchTextChanged(searchText: String) {
                text = searchText
                invalidate()
            }

            override fun onSearchSubmitted(searchText: String) {
                val s = searchText.trim()
                if (s.isEmpty()) return
                open(if (looksLikeUrl(s)) toUrl(s) else googleSearch(s))
            }
        })
            .setHeaderAction(Action.BACK)
            .setShowKeyboardByDefault(true)
            .setSearchHint("พิมพ์ URL หรือคำค้นหา")
            .setInitialSearchText(text)
            .setItemList(items.build())
            .build()
    }

    private fun row(title: String, sub: String, onClick: () -> Unit) =
        Row.Builder().setTitle(title).addText(sub).setOnClickListener { onClick() }.build()

    companion object {
        fun looksLikeUrl(s: String): Boolean =
            !s.contains(' ') && (s.startsWith("http://") || s.startsWith("https://") ||
                Patterns.WEB_URL.matcher(s).matches())

        fun toUrl(s: String): String =
            if (s.startsWith("http://") || s.startsWith("https://")) s else "https://$s"

        fun googleSearch(q: String) = "https://www.google.com/search?q=" + Uri.encode(q)
        fun youtubeSearch(q: String) = "https://m.youtube.com/results?search_query=" + Uri.encode(q)
    }
}
