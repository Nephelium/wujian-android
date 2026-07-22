package com.jingjing.xinyu.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource

@Composable
fun ProfileAvatar(
    imagePath: String,
    fallbackText: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    @DrawableRes fallbackDrawable: Int? = null,
) {
    val clipped = modifier.clip(CircleShape)
    when {
        imagePath.isNotBlank() -> LocalFileImage(imagePath, contentDescription, clipped)
        fallbackDrawable != null -> Image(
            painter = painterResource(fallbackDrawable),
            contentDescription = contentDescription,
            modifier = clipped,
            contentScale = ContentScale.Crop,
        )
        else -> Surface(modifier = clipped, shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(fallbackText.take(1).ifBlank { "我" }, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
