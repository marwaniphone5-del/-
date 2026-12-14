package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.local.SeedData
import com.example.ui.theme.SurfaceVariantLight
import com.example.ui.theme.TextMuted

@Composable
fun ProductThumbnail(
    imageUri: String,
    productName: String,
    modifier: Modifier = Modifier
) {
    val imageModel: Any? = when (imageUri.trim()) {
        SeedData.IMG_SHAMPOO -> R.drawable.img_cat_shampoo_1796871613308
        SeedData.IMG_PERFUME -> R.drawable.img_cat_perfume_1796871614074
        SeedData.IMG_CREAM -> R.drawable.img_cat_cream_1796871617142
        SeedData.IMG_CARE -> R.drawable.img_cat_care_1796871617078
        "" -> null
        else -> imageUri
    }

    Box(
        modifier = modifier.background(SurfaceVariantLight),
        contentAlignment = Alignment.Center
    ) {
        if (imageModel != null) {
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(imageModel)
                    .size(256)
                    .crossfade(true)
                    .build(),
                contentDescription = productName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                error = {
                    Icon(
                        imageVector = Icons.Outlined.Inventory2,
                        contentDescription = productName,
                        tint = TextMuted,
                        modifier = Modifier.size(28.dp)
                    )
                }
            )
        } else {
            Icon(
                imageVector = Icons.Outlined.Inventory2,
                contentDescription = productName,
                tint = TextMuted,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}
