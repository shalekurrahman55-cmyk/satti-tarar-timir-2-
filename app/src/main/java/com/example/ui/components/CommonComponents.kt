package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.localization.AppLanguage
import com.example.localization.AppStrings
import com.example.model.BuildingFloor
import com.example.model.OccupancyType
import com.example.ui.theme.*
import com.example.util.BangladeshClock
import kotlinx.coroutines.delay

@Composable
fun FloralSkyBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val bgTop = MaterialTheme.colorScheme.background
    val bgBottom = MaterialTheme.colorScheme.surface
    val accentSky = SkyBlueLight.copy(alpha = 0.14f)
    val accentEmerald = EmeraldLight.copy(alpha = 0.10f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(bgTop, bgBottom)))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Subtle botanical floral corner curves
            drawCircle(
                color = accentSky,
                radius = size.width * 0.45f,
                center = Offset(size.width * 0.92f, size.height * 0.08f)
            )
            drawCircle(
                color = accentEmerald,
                radius = size.width * 0.35f,
                center = Offset(size.width * 0.08f, size.height * 0.88f)
            )
            // Delicate petal rings
            for (i in 0..5) {
                val angle = (i * 60.0) * (Math.PI / 180.0)
                val cx = size.width * 0.88f + (kotlin.math.cos(angle) * 28f).toFloat()
                val cy = size.height * 0.10f + (kotlin.math.sin(angle) * 28f).toFloat()
                drawCircle(color = SkyBluePrimary.copy(alpha = 0.05f), radius = 18f, center = Offset(cx, cy))
            }
        }
        content()
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    borderColor: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
    containerColor: Color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
    content: @Composable ColumnScope.() -> Unit
) {
    val baseMod = modifier
        .fillMaxWidth()
        .clip(MaterialTheme.shapes.medium)
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)

    Surface(
        modifier = baseMod,
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        tonalElevation = 2.dp,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(modifier = Modifier.padding(16.dp), content = content)
    }
}

@Composable
fun BangladeshDigitalClockCard(
    strings: AppStrings,
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    var clock by remember { mutableStateOf(BangladeshClock.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            clock = BangladeshClock.now()
            delay(1000L)
        }
    }

    GlassCard(
        modifier = modifier,
        containerColor = DeepTealBrand,
        borderColor = SkyBlueLight.copy(alpha = 0.45f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Schedule,
                        contentDescription = strings.bstClockLabel,
                        tint = SkyBlueLight,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = strings.bstClockLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = SkyBlueSoft
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = if (language == AppLanguage.BN) BangladeshClock.toBanglaDigits(clock.timeText) else clock.timeText,
                        style = MaterialTheme.typography.headlineMedium,
                        color = CrispWhite,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = clock.amPm,
                        style = MaterialTheme.typography.labelLarge,
                        color = EmeraldLight,
                        modifier = Modifier.padding(bottom = 3.dp)
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (language == AppLanguage.BN) clock.dayNameBn else clock.dayNameEn,
                    style = MaterialTheme.typography.titleMedium,
                    color = EmeraldSoft,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (language == AppLanguage.BN) clock.dateTextBn else clock.dateTextEn,
                    style = MaterialTheme.typography.bodyMedium,
                    color = CrispWhite.copy(alpha = 0.9f)
                )
            }
        }
    }
}

@Composable
fun SampleDataWarningBanner(
    text: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = AmberSoft,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.Info,
                contentDescription = null,
                tint = AmberWarning,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = InkBlack,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun Interactive3DTowerCard(
    floors: List<BuildingFloor>,
    strings: AppStrings,
    language: AppLanguage,
    selectedFloorId: String?,
    onFloorSelected: (BuildingFloor) -> Unit,
    modifier: Modifier = Modifier
) {
    val orderedFloors = remember(floors) {
        floors.sortedByDescending { it.floorNumber }
    }

    GlassCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings.building3dTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = strings.building3dHint,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            // Seven Stars Crown Badge
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(7) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = null,
                        tint = EmeraldPrimary,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Legend chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LegendPill(color = SkyBluePrimary, label = strings.rental)
            LegendPill(color = EmeraldPrimary, label = strings.ownerOccupied)
            LegendPill(color = DeepTealBrand, label = strings.managementArea)
        }

        Spacer(Modifier.height(14.dp))

        // 3D Isometric Architectural Stack (Rooftop -> 7th -> 1st -> Ground)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            SkyBlueSoft.copy(alpha = 0.7f),
                            EmeraldMist.copy(alpha = 0.6f)
                        )
                    )
                )
                .padding(horizontal = 12.dp, vertical = 14.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                orderedFloors.forEach { floor ->
                    val isSelected = floor.id == selectedFloorId
                    val occ = OccupancyType.fromRaw(floor.occupancyType)
                    val accentColor = when (occ) {
                        OccupancyType.RENTAL -> SkyBluePrimary
                        OccupancyType.OWNER_OCCUPIED -> EmeraldPrimary
                        OccupancyType.MANAGEMENT -> DeepTealBrand
                    }
                    val cardBg by animateColorAsState(
                        targetValue = if (isSelected) accentColor else CrispWhite.copy(alpha = 0.94f),
                        label = "floorBg"
                    )
                    val sideDepth by animateDpAsState(
                        targetValue = if (isSelected) 8.dp else 4.dp,
                        label = "floorDepth"
                    )
                    val textColor = if (isSelected) CrispWhite else InkBlack
                    val subColor = if (isSelected) CrispWhite.copy(alpha = 0.9f) else SlateText

                    // 3D Isometric slice with front + angled right wing
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("tower_floor_${floor.id}")
                            .clip(RoundedCornerShape(10.dp))
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = accentColor.copy(alpha = if (isSelected) 1f else 0.45f),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .background(cardBg)
                            .clickable { onFloorSelected(floor) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Mini 3D facade block drawn with Canvas
                        Canvas(
                            modifier = Modifier
                                .size(width = 36.dp, height = 32.dp)
                        ) {
                            val w = size.width
                            val h = size.height
                            // Front face
                            drawRect(
                                color = accentColor,
                                topLeft = Offset(0f, 4f),
                                size = Size(w * 0.72f, h - 4f)
                            )
                            // 3D Right Isometric Wing
                            val wingPath = Path().apply {
                                moveTo(w * 0.72f, 4f)
                                lineTo(w, 0f)
                                lineTo(w, h - 4f)
                                lineTo(w * 0.72f, h)
                                close()
                            }
                            drawPath(wingPath, color = accentColor.copy(alpha = 0.65f))
                            // Windows on front
                            val winColor = if (isSelected) CrispWhite else SkyBlueSoft
                            drawRect(winColor, Offset(5f, 9f), Size(6f, 7f))
                            drawRect(winColor, Offset(15f, 9f), Size(6f, 7f))
                        }

                        Spacer(Modifier.width(sideDepth + 6.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (language == AppLanguage.BN) floor.floorLabelBn else floor.floorLabelEn,
                                style = MaterialTheme.typography.titleMedium,
                                color = textColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = floor.apartmentName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = subColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = if (isSelected) CrispWhite.copy(alpha = 0.22f) else accentColor.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = when (occ) {
                                    OccupancyType.RENTAL -> strings.rental
                                    OccupancyType.OWNER_OCCUPIED -> strings.ownerOccupied
                                    OccupancyType.MANAGEMENT -> strings.managementArea
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) CrispWhite else accentColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendPill(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(4.dp))
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun FinancialBarChartCard(
    title: String,
    items: List<Pair<String, Double>>,
    barColor: Color,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier) {
        Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        if (items.isEmpty() || items.all { it.second <= 0.0 }) {
            Text(
                text = "৳0",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            val maxVal = items.maxOf { it.second }.coerceAtLeast(1.0)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Bottom
            ) {
                items.forEach { (label, value) ->
                    val fraction = (value / maxVal).toFloat().coerceIn(0.06f, 1f)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        Text(
                            text = BangladeshClock.formatCurrency(value),
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                            maxLines = 1,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .width(22.dp)
                                .fillMaxHeight(fraction * 0.72f)
                                .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                                .background(
                                    Brush.verticalGradient(
                                        listOf(barColor, barColor.copy(alpha = 0.6f))
                                    )
                                )
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ConfirmDeleteDialog(
    title: String,
    message: String,
    confirmText: String,
    cancelText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Warning, contentDescription = null, tint = RoseDanger) },
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = RoseDanger)
            ) { Text(confirmText) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(cancelText) }
        }
    )
}
