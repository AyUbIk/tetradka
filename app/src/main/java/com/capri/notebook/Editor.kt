package com.capri.notebook

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class Tool { TEXT, PEN, ERASER }

class PaperTheme(
    val paper: Color,
    val rule: Color,
    val margin: Color,
    val ink: Color,
    val inks: List<Color>,
    val font: FontFamily,
    val fontSize: TextUnit,
    val bar: Color,
    val barText: Color,
    val accent: Color,
    val onAccent: Color
)

fun greenTheme() = PaperTheme(
    paper = Color(0xFFFBFAF2), rule = Color(0xFF9DB9DF), margin = Color(0xFFD9534F),
    ink = Color(0xFF1A3A9C),
    inks = listOf(Color(0xFF1A3A9C), Color(0xFF222222), Color(0xFFC62828), Color(0xFF2E7D32)),
    font = Fonts.hand, fontSize = 24.sp,
    bar = Color(0xFFE7E4D6), barText = Color(0xFF263238),
    accent = Color(0xFF2F7A45), onAccent = Color.White
)

fun goonTheme() = PaperTheme(
    paper = Color(0xFF0D0D10), rule = Color(0xFF2A2A31), margin = Color(0xFF7A1212),
    ink = Color(0xFFEDEDED),
    inks = listOf(Color(0xFFEDEDED), Color(0xFFE53935), Color(0xFF9AA0A6), Color(0xFFD7C9A7)),
    font = Fonts.gothic, fontSize = 22.sp,
    bar = Color(0xFF17171B), barText = Color(0xFFD0D0D6),
    accent = Color(0xFFB71C1C), onAccent = Color.White
)

@Composable
fun NotebookScreen(
    book: Book,
    th: PaperTheme,
    interactive: Boolean,
    onEdited: (Page, String) -> Unit,
    extra: @Composable RowScope.() -> Unit
) {
    var tool by remember { mutableStateOf(Tool.TEXT) }
    var color by remember { mutableStateOf(th.inks.first()) }
    var confirm by remember { mutableStateOf(false) }
    val kb = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current
    val page = book.pages[book.index.coerceIn(0, book.pages.lastIndex)]

    Column(Modifier.fillMaxSize().background(th.paper).systemBarsPadding().imePadding()) {
        key(page) {
            PageEditor(
                page = page, th = th, tool = tool, penColor = color, enabled = interactive,
                onEdited = { onEdited(page, it) },
                onInk = { book.touch() },
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
        }
        Bar(
            th = th, tool = tool,
            onTool = { t ->
                tool = t
                if (t != Tool.TEXT) { focus.clearFocus(); kb?.hide() }
            },
            color = color, onColor = { color = it },
            book = book,
            onUndo = { if (page.strokes.removeLastOrNull() != null) { page.bump(); book.touch() } },
            onAdd = { book.pages.add(Page()); book.index = book.pages.lastIndex; book.touch() },
            onDelete = { confirm = true },
            extra = extra
        )
    }

    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Вырвать страницу?") },
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    if (book.pages.size > 1) {
                        val i = book.index
                        book.pages.removeAt(i)
                        book.index = (i - 1).coerceAtLeast(0).coerceAtMost(book.pages.lastIndex)
                    } else {
                        page.text = ""; page.strokes.clear(); page.bump()
                    }
                    book.touch()
                }) { Text("Вырвать") }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Отмена") } }
        )
    }
}

@Composable
fun PageEditor(
    page: Page, th: PaperTheme, tool: Tool, penColor: Color, enabled: Boolean,
    onEdited: (String) -> Unit, onInk: () -> Unit, modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val lhSp = 34.sp
    val lhPx = with(density) { lhSp.toPx() }
    val ruleOff = with(density) { 5.sp.toPx() }   // подгонка линейки под строку текста
    val marginX = with(density) { 44.dp.toPx() }
    val scroll = rememberScrollState()

    BoxWithConstraints(modifier.background(th.paper)) {
        val minH = maxHeight
        Column(Modifier.fillMaxSize().verticalScroll(scroll, enabled = tool == Tool.TEXT)) {
            Box(
                Modifier.fillMaxWidth().heightIn(min = minH).drawBehind {
                    var y = lhPx - ruleOff
                    while (y < size.height) {
                        drawLine(th.rule, Offset(0f, y), Offset(size.width, y), 1.5f)
                        y += lhPx
                    }
                    drawLine(th.margin, Offset(marginX, 0f), Offset(marginX, size.height), 2f)
                }
            ) {
                BasicTextField(
                    value = page.text,
                    onValueChange = { page.text = it; onEdited(it) },
                    enabled = enabled && tool == Tool.TEXT,
                    textStyle = TextStyle(
                        color = th.ink, fontFamily = th.font, fontSize = th.fontSize, lineHeight = lhSp,
                        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Bottom, LineHeightStyle.Trim.None)
                    ),
                    cursorBrush = SolidColor(th.ink),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth().padding(start = 52.dp, end = 12.dp).heightIn(min = minH)
                )
                Canvas(
                    Modifier.matchParentSize().then(
                        if (enabled && tool != Tool.TEXT) Modifier.pointerInput(tool, penColor, page) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                if (tool == Tool.PEN) {
                                    val st = Ink(penColor.toArgb(), 0.0055f)
                                    st.pts.add(down.position.x / w); st.pts.add(down.position.y / w)
                                    page.strokes.add(st); page.bump()
                                    down.consume()
                                    while (true) {
                                        val ev = awaitPointerEvent()
                                        val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!c.pressed) { c.consume(); break }
                                        st.pts.add(c.position.x / w); st.pts.add(c.position.y / w)
                                        c.consume(); page.bump()
                                    }
                                    onInk()
                                } else {
                                    var changed = eraseAt(page, down.position.x / w, down.position.y / w)
                                    down.consume()
                                    while (true) {
                                        val ev = awaitPointerEvent()
                                        val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!c.pressed) { c.consume(); break }
                                        if (eraseAt(page, c.position.x / w, c.position.y / w)) changed = true
                                        c.consume()
                                    }
                                    if (changed) { page.bump(); onInk() }
                                }
                            }
                        } else Modifier
                    )
                ) {
                    @Suppress("UNUSED_VARIABLE") val tk = page.tick
                    val w = size.width
                    for (s in page.strokes) drawInk(s, w)
                }
            }
        }
    }
}

private fun DrawScope.drawInk(s: Ink, w: Float) {
    val n = s.pts.size / 2
    if (n == 0) return
    val col = Color(s.color)
    if (n == 1) {
        drawCircle(col, s.w * w / 2f, Offset(s.pts[0] * w, s.pts[1] * w))
        return
    }
    val p = Path()
    var px = s.pts[0] * w
    var py = s.pts[1] * w
    p.moveTo(px, py)
    for (i in 1 until n) {
        val x = s.pts[2 * i] * w
        val y = s.pts[2 * i + 1] * w
        p.quadraticBezierTo(px, py, (px + x) / 2f, (py + y) / 2f)
        px = x; py = y
    }
    p.lineTo(px, py)
    drawPath(p, col, style = Stroke(width = s.w * w, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun eraseAt(page: Page, nx: Float, ny: Float): Boolean {
    val r2 = 0.03f * 0.03f
    var changed = false
    val iter = page.strokes.iterator()
    while (iter.hasNext()) {
        val s = iter.next()
        var hit = false
        var i = 0
        while (i + 1 < s.pts.size) {
            val dx = s.pts[i] - nx
            val dy = s.pts[i + 1] - ny
            if (dx * dx + dy * dy < r2) { hit = true; break }
            i += 2
        }
        if (hit) { iter.remove(); changed = true }
    }
    return changed
}

@Composable
internal fun Chip(label: String, selected: Boolean, th: PaperTheme, onClick: () -> Unit) {
    Box(
        Modifier
            .height(40.dp).widthIn(min = 42.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) th.accent else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (selected) th.onAccent else th.barText, fontSize = 19.sp)
    }
}

@Composable
private fun Dot(c: Color, selected: Boolean, th: PaperTheme, onClick: () -> Unit) {
    Box(Modifier.padding(horizontal = 4.dp)) {
        Box(
            Modifier.size(28.dp).clip(CircleShape).background(c)
                .border(if (selected) 3.dp else 1.dp, if (selected) th.barText else Color(0x55808080), CircleShape)
                .clickable(onClick = onClick)
        )
    }
}

@Composable
private fun Bar(
    th: PaperTheme, tool: Tool, onTool: (Tool) -> Unit,
    color: Color, onColor: (Color) -> Unit, book: Book,
    onUndo: () -> Unit, onAdd: () -> Unit, onDelete: () -> Unit,
    extra: @Composable RowScope.() -> Unit
) {
    Column(Modifier.fillMaxWidth().background(th.bar).padding(horizontal = 8.dp, vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Chip("Aa", tool == Tool.TEXT, th) { onTool(Tool.TEXT) }
            Chip("✎", tool == Tool.PEN, th) { onTool(Tool.PEN) }
            Chip("⌫", tool == Tool.ERASER, th) { onTool(Tool.ERASER) }
            Spacer(Modifier.width(8.dp))
            th.inks.forEach { c -> Dot(c, c == color, th) { onColor(c); onTool(Tool.PEN) } }
            Spacer(Modifier.weight(1f))
            Chip("↶", false, th, onUndo)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Chip("‹", false, th) { if (book.index > 0) book.index-- }
            Text("${book.index + 1} / ${book.pages.size}", color = th.barText, fontSize = 16.sp)
            Chip("›", false, th) { if (book.index < book.pages.lastIndex) book.index++ }
            Chip("＋", false, th, onAdd)
            Chip("🗑", false, th, onDelete)
            Spacer(Modifier.weight(1f))
            extra()
        }
    }
}
