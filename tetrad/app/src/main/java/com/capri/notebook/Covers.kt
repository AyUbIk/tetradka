package com.capri.notebook

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Зелёная общая тетрадь. */
@Composable
fun GreenCover(modifier: Modifier = Modifier) {
    Box(modifier.background(Color(0xFF2F7A45))) {
        Canvas(Modifier.fillMaxSize()) {
            val u = 1.dp.toPx()
            drawRect(Brush.horizontalGradient(listOf(Color(0x33000000), Color.Transparent, Color.Transparent, Color(0x22000000))))
            drawRect(Color(0xFF1F5A31), size = Size(18 * u, size.height))
            drawLine(Color(0x55FFFFFF), Offset(18 * u, 0f), Offset(18 * u, size.height), 1.5f * u)
            for (f in listOf(0.14f, 0.5f, 0.86f)) {
                drawRect(Color(0xFFCFD8DC), Offset(4 * u, size.height * f), Size(10 * u, 4 * u))
            }
        }
        Column(
            Modifier
                .align(Alignment.Center)
                .padding(start = 18.dp)
                .fillMaxWidth(0.68f)
                .background(Color(0xFFF6F3E8))
                .border(2.dp, Color(0xFF1F5A31))
                .padding(vertical = 18.dp, horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("ТЕТРАДЬ", fontFamily = Fonts.hand, fontSize = 34.sp, color = Color(0xFF1F3A2A), fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text("общая", fontFamily = Fonts.hand, fontSize = 20.sp, color = Color(0xFF1F3A2A))
            Spacer(Modifier.height(14.dp))
            Text("ученика ________", fontFamily = Fonts.hand, fontSize = 16.sp, color = Color(0xFF52605A))
        }
    }
}

/** Чёрная тетрадь. Только надпись Goon Note. */
@Composable
fun DeathCover(modifier: Modifier = Modifier) {
    Box(modifier.background(Color(0xFF0A0A0C))) {
        Canvas(Modifier.fillMaxSize()) {
            val u = 1.dp.toPx()
            drawRect(Brush.verticalGradient(listOf(Color(0xFF17171B), Color(0xFF050506))))
            drawRect(Color(0xFF000000), size = Size(18 * u, size.height))
            drawLine(Color(0x22FFFFFF), Offset(18 * u, 0f), Offset(18 * u, size.height), 1.5f * u)
        }
        Text(
            "Goon Note",
            Modifier.align(Alignment.Center).padding(start = 18.dp),
            color = Color(0xFFF2F2F2),
            fontFamily = Fonts.title,
            fontSize = 54.sp,
            letterSpacing = 2.sp
        )
    }
}
