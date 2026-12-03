package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.localization.AppLanguage
import com.example.localization.AppStrings
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.*
import kotlinx.coroutines.delay

@Composable
fun NativeSplashScreen(
    strings: AppStrings,
    onFinished: () -> Unit
) {
    val scale = remember { Animatable(0.82f) }
    val alpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        scale.animateTo(1f, animationSpec = tween(650))
        alpha.animateTo(1f, animationSpec = tween(450))
        delay(800L)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(DeepTealBrand, SkyBluePrimary, EmeraldPrimary)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .padding(32.dp)
                .scale(scale.value)
        ) {
            Surface(
                shape = RoundedCornerShape(32.dp),
                shadowElevation = 12.dp,
                border = BorderStroke(2.dp, CrispWhite.copy(alpha = 0.5f))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_app_logo_raw),
                    contentDescription = strings.appTitle,
                    modifier = Modifier.size(132.dp),
                    contentScale = ContentScale.Crop
                )
            }
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(7) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = null,
                        tint = EmeraldSoft,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = strings.appTitle,
                style = MaterialTheme.typography.displaySmall,
                color = CrispWhite,
                textAlign = TextAlign.Center,
                modifier = Modifier.alpha(alpha.value.coerceAtLeast(0.9f))
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = strings.appSubtitle,
                style = MaterialTheme.typography.bodyLarge,
                color = SkyBlueSoft,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(28.dp))
            LinearProgressIndicator(
                modifier = Modifier
                    .width(160.dp)
                    .clip(CircleShape),
                color = EmeraldSoft,
                trackColor = CrispWhite.copy(alpha = 0.25f)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PublicPortalScreen(
    strings: AppStrings,
    language: AppLanguage,
    settings: BuildingSettings,
    floors: List<BuildingFloor>,
    publicNotices: List<AnnouncementItem>,
    isSignedIn: Boolean,
    isSigningIn: Boolean,
    authError: String?,
    onToggleLanguage: () -> Unit,
    onGoogleSignInClick: () -> Unit,
    onEnterPortalClick: () -> Unit,
    onDismissAuthError: () -> Unit = {},
    enterPortalLabel: String = strings.dashboard
) {
    val context = LocalContext.current
    var selectedPublicFloor by remember { mutableStateOf<BuildingFloor?>(null) }

    if (!authError.isNullOrBlank()) {
        AlertDialog(
            onDismissRequest = onDismissAuthError,
            icon = { Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = RoseDanger) },
            title = {
                Text(
                    text = if (language == AppLanguage.BN) "সাইন-ইন সম্পন্ন হয়নি" else "Sign-In Issue"
                )
            },
            text = {
                Text(text = authError, style = MaterialTheme.typography.bodyMedium)
            },
            confirmButton = {
                Button(onClick = onDismissAuthError) {
                    Text(strings.close)
                }
            }
        )
    }

    FloralSkyBackdrop {
        Scaffold(
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = CrispWhite.copy(alpha = 0.9f)
                    ),
                    title = {
                        Column {
                            Text(
                                text = if (language == AppLanguage.BN) settings.buildingNameBn else settings.buildingNameEn,
                                style = MaterialTheme.typography.titleLarge,
                                color = DeepTealBrand,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${strings.publicPortal} • v${com.example.BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldPrimary
                            )
                        }
                    },
                    actions = {
                        TextButton(
                            onClick = onToggleLanguage,
                            modifier = Modifier.testTag("language_toggle_button")
                        ) {
                            Icon(Icons.Filled.Translate, contentDescription = strings.languageLabel, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (language == AppLanguage.BN) "EN" else "বাংলা")
                        }
                        if (isSignedIn) {
                            FilledTonalButton(
                                onClick = onEnterPortalClick,
                                modifier = Modifier
                                    .padding(end = 8.dp)
                                    .testTag("enter_portal_button")
                            ) {
                                Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(enterPortalLabel)
                            }
                        }
                    }
                )
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(vertical = 14.dp)
            ) {
                // Hero Building Banner
                item {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        elevation = CardDefaults.cardElevation(4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box {
                            Image(
                                painter = painterResource(id = R.drawable.img_building_hero),
                                contentDescription = settings.buildingNameEn,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(210.dp),
                                contentScale = ContentScale.Crop
                            )
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                androidx.compose.ui.graphics.Color.Transparent,
                                                InkBlack.copy(alpha = 0.78f)
                                            )
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(16.dp)
                            ) {
                                Text(
                                    text = if (language == AppLanguage.BN) settings.buildingNameBn else settings.buildingNameEn,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = CrispWhite
                                )
                                Spacer(Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.LocationOn,
                                        contentDescription = null,
                                        tint = SkyBlueSoft,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = settings.address,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = SkyBlueSoft
                                    )
                                }
                            }
                        }
                    }
                }

                // Sign-In Portal Entry Card (Always visible when signed out)
                if (!isSignedIn) {
                    item {
                        GlassCard(
                            containerColor = SkyBlueSoft.copy(alpha = 0.9f),
                            borderColor = SkyBluePrimary.copy(alpha = 0.45f)
                        ) {
                            Text(
                                text = strings.authRequiredNotice,
                                style = MaterialTheme.typography.titleMedium,
                                color = DeepTealBrand
                            )
                            if (!authError.isNullOrBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = authError,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = RoseDanger
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = onGoogleSignInClick,
                                enabled = !isSigningIn,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("google_sign_in_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = DeepTealBrand)
                            ) {
                                if (isSigningIn) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = CrispWhite,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(strings.signInWithGoogle)
                                }
                            }
                        }
                    }
                }

                // Live Bangladesh Standard Time Clock
                item {
                    BangladeshDigitalClockCard(strings = strings, language = language)
                }

                // Interactive 3D Building Visualization (Public safe floor summary)
                item {
                    Interactive3DTowerCard(
                        floors = floors,
                        strings = strings,
                        language = language,
                        selectedFloorId = selectedPublicFloor?.id,
                        onFloorSelected = { selectedPublicFloor = it }
                    )
                }

                selectedPublicFloor?.let { floor ->
                    item {
                        GlassCard(
                            borderColor = EmeraldPrimary.copy(alpha = 0.5f),
                            containerColor = EmeraldMist
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (language == AppLanguage.BN) floor.floorLabelBn else floor.floorLabelEn,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = DeepTealBrand
                                )
                                IconButton(onClick = { selectedPublicFloor = null }) {
                                    Icon(Icons.Filled.Close, contentDescription = strings.close)
                                }
                            }
                            Text(
                                text = floor.apartmentName,
                                style = MaterialTheme.typography.titleMedium,
                                color = EmeraldPrimary
                            )
                            Spacer(Modifier.height(4.dp))
                            val occ = OccupancyType.fromRaw(floor.occupancyType)
                            Text(
                                text = when (occ) {
                                    OccupancyType.RENTAL -> strings.rental
                                    OccupancyType.OWNER_OCCUPIED -> strings.ownerOccupied
                                    OccupancyType.MANAGEMENT -> strings.managementArea
                                },
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = "Privacy Protected: Resident PII & bills require secure sign-in.",
                                style = MaterialTheme.typography.labelMedium,
                                color = MutedText
                            )
                        }
                    }
                }

                // Building Photographs Gallery
                if (settings.showPhotosPublic) {
                    item {
                        GlassCard {
                            Text(
                                text = if (language == AppLanguage.BN) "ভবনের গ্যালারি" else "Building Gallery",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Spacer(Modifier.height(10.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                item {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_building_hero),
                                        contentDescription = "Exterior Facade",
                                        modifier = Modifier
                                            .size(width = 220.dp, height = 140.dp)
                                            .clip(MaterialTheme.shapes.medium),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                                item {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_rooftop_garden),
                                        contentDescription = "Rooftop Botanical Garden",
                                        modifier = Modifier
                                            .size(width = 220.dp, height = 140.dp)
                                            .clip(MaterialTheme.shapes.medium),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                            }
                        }
                    }
                }

                // Building Facilities
                if (settings.showFacilitiesPublic) {
                    item {
                        GlassCard {
                            Text(text = strings.facilitiesTitle, style = MaterialTheme.typography.titleLarge)
                            Spacer(Modifier.height(8.dp))
                            settings.facilities.forEach { facility ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = EmeraldPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(text = facility, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }

                // Google Maps Location + Building QR Code
                if (settings.showMapPublic || settings.showQrPublic) {
                    item {
                        GlassCard {
                            if (settings.showMapPublic) {
                                Text(
                                    text = if (language == AppLanguage.BN) "অবস্থান ও গুগল ম্যাপস" else "Location & Google Maps",
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(text = settings.address, style = MaterialTheme.typography.bodyMedium)
                                Spacer(Modifier.height(10.dp))
                                Button(
                                    onClick = {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(settings.googleMapsUrl))
                                        context.startActivity(intent)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("open_maps_button"),
                                    colors = ButtonDefaults.buttonColors(containerColor = SkyBluePrimary)
                                ) {
                                    Icon(Icons.Filled.LocationOn, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(strings.openGoogleMaps)
                                }
                            }

                            if (settings.showQrPublic) {
                                Spacer(Modifier.height(16.dp))
                                HorizontalDivider()
                                Spacer(Modifier.height(12.dp))
                                Text(text = strings.buildingQrTitle, style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(8.dp))
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_building_qr),
                                        contentDescription = strings.buildingQrTitle,
                                        modifier = Modifier
                                            .size(190.dp)
                                            .clip(MaterialTheme.shapes.medium),
                                        contentScale = ContentScale.Fit
                                    )
                                }
                            }
                        }
                    }
                }

                // Public & Emergency Contact Info
                item {
                    GlassCard {
                        Text(text = strings.publicContact, style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Phone, contentDescription = null, tint = SkyBluePrimary)
                            Spacer(Modifier.width(8.dp))
                            Text(text = "${strings.publicContact}: ${settings.publicPhone}", style = MaterialTheme.typography.bodyLarge)
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Emergency, contentDescription = null, tint = RoseDanger)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "${strings.emergencyContact}: ${settings.emergencyPhone}",
                                style = MaterialTheme.typography.bodyLarge,
                                color = RoseDanger,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // Public Announcements
                if (settings.showNoticesPublic) {
                    item {
                        Text(
                            text = strings.publicAnnouncements,
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    items(publicNotices, key = { it.id }) { notice ->
                        GlassCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (language == AppLanguage.BN) notice.titleBn else notice.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = DeepTealBrand,
                                    modifier = Modifier.weight(1f)
                                )
                                AssistChip(
                                    onClick = {},
                                    label = { Text(notice.eventDate.ifBlank { notice.category }) }
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (language == AppLanguage.BN) notice.bodyBn else notice.body,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }
    }
}
