package com.capri.notebook

import android.app.Activity
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private lateinit var store: Store

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Fonts.init(this)
        store = Store(applicationContext)
        setContent { MainScreen(store) }
    }

    override fun onStop() {
        super.onStop()
        store.onStopped() // свернули/закрыли -> Goon Note прячется, записи остаются зашифрованными
    }
}

@Composable
private fun Autosave(book: Book, save: () -> Unit) {
    val d = book.dirty
    LaunchedEffect(d) {
        if (d > 0) { delay(800); save() }
    }
}

@Composable
fun MainScreen(store: Store) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val kb = LocalSoftwareKeyboardController.current
    val green = remember { greenTheme() }
    val dark = remember { goonTheme() }
    val mode = store.mode

    // пока открыт Goon Note — никаких скриншотов и превью в «недавних»
    LaunchedEffect(mode) {
        val w = (ctx as? Activity)?.window ?: return@LaunchedEffect
        val secure = mode == Mode.DEATH_COVER || mode == Mode.GOON_OPENING || mode == Mode.GOON
        if (secure) w.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else w.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    Autosave(store.book) { store.saveNormal() }
    store.goon?.let { g -> Autosave(g) { store.saveGoon() } }

    fun onNormalEdit(page: Page, text: String) {
        if (store.mode != Mode.NOTEBOOK || store.busy) return
        val line = text.split('\n').firstOrNull { Vault.looksLikePhrase(it) } ?: return
        val norm = Vault.normalize(line)
        if (norm in store.rejected) return
        store.busy = true
        scope.launch {
            val ok = withContext(Dispatchers.Default) { Vault.verify(line) }
            if (!ok) {
                if (store.rejected.size > 50) store.rejected.clear()
                store.rejected.add(norm)
                store.busy = false
                return@launch
            }
            val prepared = withContext(Dispatchers.Default) { store.prepare(line) }
            if (!store.attach(prepared)) return@launch
            // стираем строку-пароль из обычной тетради — следов нет
            page.text = page.text.split('\n').filter { Vault.normalize(it) != norm }.joinToString("\n")
            store.book.touch()
            store.saveNormal()
            kb?.hide()
            store.mode = Mode.BURN
        }
    }

    @Composable
    fun StaticGreen() = NotebookScreen(store.book, green, false, { _, _ -> }, {})

    MaterialTheme {
        Box(Modifier.fillMaxSize().background(Desk)) {
            Crossfade(targetState = mode, animationSpec = tween(250), label = "mode") { m ->
                when (m) {
                    Mode.OPENING -> OpeningScreen(
                        cover = { GreenCover(it) },
                        page = { StaticGreen() },
                        onDone = { store.mode = Mode.NOTEBOOK }
                    )

                    Mode.NOTEBOOK -> NotebookScreen(
                        store.book, green, true,
                        onEdited = { p, t -> store.book.touch(); onNormalEdit(p, t) },
                        extra = {}
                    )

                    Mode.BURN -> BurnScreen(
                        page = { StaticGreen() },
                        onDone = { store.mode = Mode.DEATH_COVER }
                    )

                    Mode.DEATH_COVER -> Box(Modifier.fillMaxSize()) {
                        DeathCover(Modifier.fillMaxSize().clickable { store.mode = Mode.GOON_OPENING })
                        Text(
                            "коснись, чтобы открыть",
                            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 96.dp),
                            color = Color(0x66FFFFFF), fontSize = 14.sp
                        )
                        Text(
                            "⏻ Выйти из Goon Note",
                            Modifier
                                .align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 32.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { store.lock() }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            color = Color(0xFFB0B0B8), fontSize = 16.sp
                        )
                    }

                    Mode.GOON_OPENING -> OpeningScreen(
                        cover = { DeathCover(it) },
                        page = { store.goon?.let { NotebookScreen(it, dark, false, { _, _ -> }, {}) } },
                        onDone = { store.mode = Mode.GOON }
                    )

                    Mode.GOON -> store.goon?.let { g ->
                        NotebookScreen(
                            g, dark, true,
                            onEdited = { _, _ -> g.touch() },
                            extra = { Chip("⏻ Выйти", false, dark) { store.lock() } }
                        )
                    }
                }
            }
        }
    }
}
