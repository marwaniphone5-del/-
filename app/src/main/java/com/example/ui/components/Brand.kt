package com.example.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.*

fun categoryArt(name: String): Pair<Int, Color> = when {
    "شامبو" in name -> R.drawable.ic_ts_shampoo to EmeraldSurface
    "عطر" in name || "عطور" in name -> R.drawable.ic_ts_perfume to Color(0xFFFFF0DE)
    "كريم" in name -> R.drawable.ic_ts_cream to Color(0xFFFFE9F0)
    "عناية" in name -> R.drawable.ic_ts_care to NavyContainer
    else -> R.drawable.ic_ts_tags to SurfaceVariantLight
}

@Composable
fun MerchantBadge(name: String, index: Int = 0) {
    val bg = when (index % 3) {
        1 -> NavyContainer
        2 -> Color(0xFFFFF0DE)
        else -> EmeraldSurface
    }
    Surface(Modifier.size(44.dp), shape = RoundedCornerShape(14.dp), color = bg) {
        Box(contentAlignment = Alignment.Center) {
            Text(name.trim().removePrefix("شركة ").removePrefix("مؤسسة ").removePrefix("ال").take(1),
                style = MaterialTheme.typography.titleLarge, color = NavyPrimary, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun AmountCard(label: String, amount: String, supporting: String) {
    Surface(Modifier.fillMaxWidth(), color = NavyPrimary, shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, color = Color.White)
            Text(amount, color = Color(0xFF46E4BA), style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold)
            Text(supporting, color = NavyContainer, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun PriceChange(up: Boolean, text: String) {
    val tint = if (up) DangerRed else EmeraldPriceDark
    Surface(shape = RoundedCornerShape(14.dp), color = if (up) DangerSurface else EmeraldSurface) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(painterResource(if (up) R.drawable.ic_ts_arrow_up else R.drawable.ic_ts_arrow_down),
                null, Modifier.size(18.dp), tint = tint)
            Text(text, color = tint, fontWeight = FontWeight.Bold)
        }
    }
}
