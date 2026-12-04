package io.github.mzq1993.mediapicker.sample

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.decode.VideoFrameDecoder
import coil.request.ImageRequest
import io.github.mzq1993.mediapicker.MediaKind
import io.github.mzq1993.mediapicker.MediaPickerConfig
import io.github.mzq1993.mediapicker.MediaPickerItem
import io.github.mzq1993.mediapicker.rememberMediaPickerLauncher

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SampleApp()
        }
    }
}

@Composable
private fun SampleApp() {
    val colors = lightColorScheme(
        primary = Color(0xFF163A30),
        onPrimary = Color(0xFFF8FAF7),
        background = Color(0xFFF3F0E8),
        onBackground = Color(0xFF25332E),
        surface = Color(0xFFFBFAF6),
        onSurface = Color(0xFF25332E),
    )
    var selection by remember { mutableStateOf<List<MediaPickerItem>>(emptyList()) }
    var lastAccess by remember { mutableStateOf<String?>(null) }
    val picker = rememberMediaPickerLauncher(
        config = MediaPickerConfig(
            maxSelection = 9,
            initialTab = io.github.mzq1993.mediapicker.MediaPickerTab.All,
        ),
        onResult = { result ->
            selection = result.items
            lastAccess = result.accessState.name
        },
    )

    MaterialTheme(colorScheme = colors) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background)
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .padding(horizontal = 22.dp, vertical = 24.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .background(colors.primary, RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Collections,
                            contentDescription = null,
                            tint = colors.onPrimary,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Column(modifier = Modifier.padding(start = 12.dp)) {
                        Text(
                            text = "Compose Media Picker",
                            color = colors.onBackground,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Photos, videos, files and Android 14 access",
                            color = Color(0xFF7A8581),
                            fontSize = 12.sp,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(26.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    color = colors.surface,
                    shadowElevation = 2.dp,
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = "Try the picker",
                            color = colors.onSurface,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "The sample opens the production picker with a limit of nine items. " +
                                "Camera capture, system photo picker and document selection are all enabled.",
                            color = Color(0xFF7A8581),
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        Button(
                            onClick = picker::launch,
                            modifier = Modifier.height(50.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.primary,
                                contentColor = colors.onPrimary,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                modifier = Modifier.size(19.dp),
                            )
                            Spacer(modifier = Modifier.size(7.dp))
                            Text(
                                text = if (selection.isEmpty()) "Open picker" else "Pick again",
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
                if (selection.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(24.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Selected ${selection.size}",
                            color = colors.onBackground,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (lastAccess != null) {
                            Text(
                                text = " · ${lastAccess!!.replace('_', ' ')}",
                                color = Color(0xFF7A8581),
                                fontSize = 11.sp,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(selection, key = { it.id }) { item ->
                            SampleItem(item)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SampleItem(item: MediaPickerItem) {
    val context = LocalContext.current
    val request = remember(item.uri, item.kind) {
        ImageRequest.Builder(context)
            .data(item.uri)
            .apply {
                if (item.kind == MediaKind.Video) {
                    decoderFactory(VideoFrameDecoder.Factory())
                }
            }
            .crossfade(true)
            .build()
    }
    Column(modifier = Modifier.widthIn(max = 118.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFFE4E8E4)),
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = request,
                contentDescription = item.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (item.kind == MediaKind.Video) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(7.dp)
                        .size(24.dp)
                        .background(Color.Black.copy(alpha = 0.65f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(7.dp))
        Text(
            text = item.displayName,
            color = Color(0xFF25332E),
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
