package com.alaka_ala.flora.ui.tv.screens.details.image

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import com.alaka_ala.flora.R
import com.alaka_ala.flora.data.network.kinopoisk.models.ImageItems
import com.alaka_ala.flora.ui.viewmodel.details.SectionState
import com.alaka_ala.flora.ui.viewmodel.images.ImagesViewModel

@Composable
fun TvImagesScreen(
    viewModel: ImagesViewModel,
    navController: NavHostController
) {
    val images by viewModel.images.collectAsState()
    val selectedType by viewModel.selectedType.collectAsState()

    BackHandler {
        navController.popBackStack()
    }

    val types = listOf(
        "STILL" to stringResource(R.string.images_stills),
        "POSTER" to stringResource(R.string.images_posters),
        "WALLPAPER" to stringResource(R.string.images_wallpapers)
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 48.dp, vertical = 32.dp)
    ) {
        // ===== TABS =====
        TvImageTabs(
            types = types,
            selectedType = selectedType,
            onSelect = { viewModel.selectType(it) }
        )

        // ===== GRID =====
        when (val s = images) {
            SectionState.Loading -> {
                Box(Modifier.fillMaxSize(), Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
            SectionState.Empty -> {
                Box(Modifier.fillMaxSize(), Alignment.Center) {
                    Text(
                        stringResource(R.string.images_empty),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            is SectionState.Content -> {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 24.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(s.items) { img ->
                        TvImageCard(img)
                    }
                }
            }
        }
    }
}

@Composable
private fun TvImageTabs(
    types: List<Pair<String, String>>,
    selectedType: String,
    onSelect: (String) -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        types.forEach { (key, label) ->
            var isFocused by remember { mutableStateOf(false) }
            val selected = selectedType == key

            Box(
                modifier = Modifier
                    .onFocusChanged { isFocused = it.isFocused }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onSelect(key) }
                    )
                    .background(
                        color = when {
                            selected -> MaterialTheme.colorScheme.primary
                            isFocused -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)
                            else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
                        },
                        shape = RoundedCornerShape(24.dp)
                    )
                    .border(
                        width = if (isFocused) 2.dp else 0.dp,
                        color = if (isFocused) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            Color.Transparent
                        },
                        shape = RoundedCornerShape(24.dp)
                    )
                    .padding(horizontal = 24.dp, vertical = 12.dp)
            ) {
                Text(
                    text = label,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onBackground
                    }
                )
            }
        }
    }
}

@Composable
private fun TvImageCard(img: ImageItems) {
    var isFocused by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .shadow(if (isFocused) 14.dp else 4.dp, RoundedCornerShape(10.dp), clip = false)
            .clip(RoundedCornerShape(10.dp))
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { /* TODO: открыть полноэкран */ }
            )
    ) {
        AsyncImage(
            model = img.previewUrl ?: img.imageUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        if (isFocused) {
            Box(
                Modifier
                    .fillMaxSize()
                    .border(
                        3.dp,
                        MaterialTheme.colorScheme.primary,
                        RoundedCornerShape(10.dp)
                    )
            )
        }
    }
}
