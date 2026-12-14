package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.local.SeedData

@Composable
fun ProductThumbnail(
    imageUri: String,
    productName: String,
    modifier: Modifier = Modifier,
    category: String = ""
) {
    val (art, bg) = categoryArt(category)
    val custom = imageUri.trim().takeUnless {
        it.isBlank() || it in setOf(SeedData.IMG_SHAMPOO, SeedData.IMG_PERFUME, SeedData.IMG_CREAM, SeedData.IMG_CARE)
    }
    val fallback: @Composable () -> Unit = {
        androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(art), productName,
            Modifier.fillMaxSize().padding(7.dp))
    }
    Box(
        modifier = modifier.background(bg, androidx.compose.foundation.shape.RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (custom != null) {
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(custom)
                    .size(256)
                    .crossfade(true)
                    .build(),
                contentDescription = productName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                error = { fallback() }
            )
        } else fallback()
    }
}
