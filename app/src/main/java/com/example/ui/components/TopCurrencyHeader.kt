package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.AppSettings
import com.example.domain.CurrencyCode
import com.example.domain.PricingEngine
import com.example.domain.UserRole
import com.example.ui.theme.EmeraldPrice
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.NavySecondary

@Composable
fun TopCurrencyHeader(
    settings: AppSettings,
    role: UserRole,
    onSelectCurrency: (CurrencyCode) -> Unit,
    onRoleToggleClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val headerBrush = Brush.verticalGradient(
        colors = listOf(NavyPrimary, NavySecondary)
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(headerBrush)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Top row: Brand title + Role switcher pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(EmeraldPrice),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Storefront,
                        contentDescription = "شعار تسعيرة",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "تسعيرة",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold
                    )
                    val rateSummary = "1 ر.س = ${PricingEngine.formatNumber(settings.sarToYerRate, false)} • 1$ = ${PricingEngine.formatNumber(settings.usdToYerRate, false)}"
                    Text(
                        text = rateSummary,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.75f)
                    )
                }
            }

            // Role Switcher Button (minimum 48dp touch target height via padding)
            val isOwner = role == UserRole.OWNER
            Surface(
                onClick = onRoleToggleClick,
                shape = RoundedCornerShape(50),
                color = if (isOwner) EmeraldPrice else Color.White.copy(alpha = 0.14f),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isOwner) EmeraldPrice else Color.White.copy(alpha = 0.28f)
                ),
                modifier = Modifier
                    .height(40.dp)
                    .testTag("role_toggle_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (isOwner) Icons.Filled.AdminPanelSettings else Icons.Filled.Lock,
                        contentDescription = if (isOwner) "وضع المالك" else "وضع البائع",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isOwner) "وضع المالك" else "وضع البائع",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Instant 1-tap Currency Segmented Switcher (YER | SAR | USD)
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color.White.copy(alpha = 0.10f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                CurrencyCode.entries.forEach { currency ->
                    val selected = settings.activeCurrency == currency
                    val bgColor by animateColorAsState(
                        targetValue = if (selected) Color.White else Color.Transparent,
                        animationSpec = spring(),
                        label = "currency_bg"
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (selected) NavyPrimary else Color.White.copy(alpha = 0.88f),
                        animationSpec = spring(),
                        label = "currency_fg"
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(bgColor)
                            .clickable { onSelectCurrency(currency) }
                            .testTag("currency_tab_${currency.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(EmeraldPrice)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text(
                                text = currency.badgeLabel,
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                color = contentColor,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}
