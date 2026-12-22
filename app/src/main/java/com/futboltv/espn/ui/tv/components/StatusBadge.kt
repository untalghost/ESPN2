package com.futboltv.espn.ui.tv.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.futboltv.espn.data.model.MatchStatus

@Composable
fun MatchStatusBadge(
    status: MatchStatus,
    modifier: Modifier = Modifier
) {
    val (bgColor, textColor, label, showDot) = when (status) {
        MatchStatus.LIVE -> Quadruple(Color(0xFFE50914), Color.White, "EN VIVO", true)
        MatchStatus.UPCOMING -> Quadruple(Color(0xFF0088FF), Color.White, "PRÓXIMO", false)
        MatchStatus.FINISHED -> Quadruple(Color(0xFF4A5568), Color(0xFFE2E8F0), "FINALIZADO", false)
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (showDot) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = label,
                color = textColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun ServerStatusBadge(
    isRunning: Boolean,
    modifier: Modifier = Modifier
) {
    val bgColor = if (isRunning) Color(0xFF00C853) else Color(0xFFD50000)
    val text = if (isRunning) "SERVIDOR ACTIVO" else "SERVIDOR DETENIDO"

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor.copy(alpha = 0.2f))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(bgColor)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = text,
                color = bgColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)
