package com.example.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.UserRole
import com.example.ui.theme.*

@Composable
fun TopCurrencyHeader(role: UserRole, onPair: () -> Unit, onRoleToggleClick: () -> Unit) {
    val owner = role == UserRole.OWNER
    Surface(color = NavyPrimary, contentColor = Color.White) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            androidx.compose.foundation.Image(
                androidx.compose.ui.res.painterResource(com.example.R.drawable.ic_ts_logo),
                null, Modifier.size(46.dp)
            )
            Column(Modifier.weight(1f)) {
                Text("تسعيرة", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(if (owner) "المالك  •  التكلفة النهائية" else "البائع  •  أسعار البيع",
                    style = MaterialTheme.typography.labelSmall, color = NavyContainer)
            }
            if (!owner) IconButton(onClick = onPair) { Icon(Icons.Default.Sync, "ربط جهاز البائع") }
            Surface(onClick = onRoleToggleClick, color = NavySecondary, contentColor = Color.White,
                modifier = Modifier.testTag("role_toggle_button"), shape = MaterialTheme.shapes.extraLarge) {
                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(androidx.compose.ui.res.painterResource(if (owner) com.example.R.drawable.ic_ts_lock_keyhole_open
                        else com.example.R.drawable.ic_ts_lock_keyhole), null, Modifier.size(18.dp), tint = Color(0xFF46E4BA))
                    Text(if (owner) "قفل" else "وضع المالك", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
