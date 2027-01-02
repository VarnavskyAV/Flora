package com.alaka_ala.flora.ui.phone.screens.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alaka_ala.flora.R

@Composable
fun PrivacyScreen(onBack: () -> Unit) {
    val resources = LocalResources.current
    val colors = MaterialTheme.colorScheme
    val sections = listOf(
        R.string.privacy_profile_title to R.string.privacy_profile_body,
        R.string.privacy_favorites_title to R.string.privacy_favorites_body,
        R.string.privacy_history_title to R.string.privacy_history_body,
        R.string.privacy_sessions_title to R.string.privacy_sessions_body,
        R.string.privacy_events_title to R.string.privacy_events_body,
        R.string.privacy_settings_title to R.string.privacy_settings_body,
        R.string.privacy_search_title to R.string.privacy_search_body,
        R.string.privacy_theme_title to R.string.privacy_theme_body,
        R.string.privacy_export_title to R.string.privacy_export_body,
        R.string.privacy_control_title to R.string.privacy_control_body,
        R.string.privacy_flora_account_title to R.string.privacy_flora_account_body,
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(360.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            colors.primary.copy(alpha = 0.15f),
                            colors.secondary.copy(alpha = 0.05f),
                            Color.Transparent,
                        )
                    )
                ),
        )
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(top = 8.dp, bottom = 40.dp),
        ) {
            item(key = "privacy_top") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val backDescription = stringResource(R.string.profile_back)
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .semantics { contentDescription = backDescription }
                            .clickable(role = Role.Button, onClick = onBack),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = null,
                            tint = colors.onSurface,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.privacy_title),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = colors.onBackground,
                    )
                }
            }

            item(key = "privacy_intro") {
                Text(
                    text = stringResource(R.string.privacy_intro),
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp),
                    style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 24.sp),
                    color = colors.onSurfaceVariant,
                )
            }

            item(key = "privacy_sections") {
                Surface(
                    modifier = Modifier
                        .padding(start = 20.dp, end = 20.dp, top = 22.dp)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(26.dp),
                    color = colors.surface.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.35f)),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        sections.forEach { (titleRes, bodyRes) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 6.dp)
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(colors.primary),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = resources.getString(titleRes),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = colors.onSurface,
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = resources.getString(bodyRes),
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            lineHeight = 21.sp
                                        ),
                                        color = colors.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "privacy_footer") {
                Row(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 22.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Shield,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.privacy_footer),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
