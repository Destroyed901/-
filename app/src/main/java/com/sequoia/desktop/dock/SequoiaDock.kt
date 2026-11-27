package com.sequoia.desktop.dock

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sequoia.desktop.core.model.*
import com.sequoia.desktop.designsystem.LocalSequoiaColors
import com.sequoia.desktop.designsystem.SequoiaGlassPanel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun SequoiaDock(
    settings: SequoiaSettings,
    installedApps: List<InstalledAppInfo>,
    pinnedPackages: List<String>,
    openWindows: List<DesktopWindowState>,
    trashCount: Int,
    onOpenInternalApp: (InternalAppType) -> Unit,
    onToggleLaunchpad: () -> Unit,
    onLaunchAndroidApp: (String, List<String>) -> Unit,
    onUnpinPackage: (String) -> Unit,
    onReorderPinnedPackages: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalSequoiaColors.current
    var isHoveredDock by remember { mutableStateOf(false) }
    val isVertical = settings.dockPosition == DockPosition.LEFT || settings.dockPosition == DockPosition.RIGHT

    val coreItems = remember {
        listOf(
            DockItem("finder", "Finder", DockSlotKind.INTERNAL_APP, internalApp = InternalAppType.FINDER),
            DockItem("launchpad", "Launchpad", DockSlotKind.INTERNAL_APP, internalApp = null),
            DockItem(
                "safari",
                "Safari",
                DockSlotKind.ANDROID_APP,
                targetPackages = listOf("com.android.chrome", "org.mozilla.firefox", "com.brave.browser")
            ),
            DockItem(
                "mail",
                "Mail",
                DockSlotKind.ANDROID_APP,
                targetPackages = listOf("com.google.android.gm", "com.microsoft.office.outlook")
            ),
            DockItem(
                "photos",
                "Photos",
                DockSlotKind.ANDROID_APP,
                targetPackages = listOf("com.google.android.apps.photos", "com.lenovo.gallery")
            ),
            DockItem(
                "calendar",
                "Calendar",
                DockSlotKind.ANDROID_APP,
                targetPackages = listOf("com.google.android.calendar")
            ),
            DockItem("notes", "Notes", DockSlotKind.INTERNAL_APP, internalApp = InternalAppType.NOTES),
            DockItem("reminders", "Reminders", DockSlotKind.INTERNAL_APP, internalApp = InternalAppType.REMINDERS),
            DockItem("settings", "Settings", DockSlotKind.INTERNAL_APP, internalApp = InternalAppType.SETTINGS)
        )
    }

    val defaultAndroidBarItems = remember {
        listOf(
            DockItem("chrome", "Chrome", DockSlotKind.ANDROID_APP, targetPackages = listOf("com.android.chrome"), isPinnedSection = true),
            DockItem("youtube", "YouTube", DockSlotKind.ANDROID_APP, targetPackages = listOf("com.google.android.youtube"), isPinnedSection = true),
            DockItem("telegram", "Telegram", DockSlotKind.ANDROID_APP, targetPackages = listOf("org.telegram.messenger", "org.thunderdog.challegram"), isPinnedSection = true),
            DockItem(
                "files",
                "Files",
                DockSlotKind.ANDROID_APP,
                targetPackages = listOf("com.google.android.apps.nbu.files", "com.android.documentsui"),
                isPinnedSection = true
            )
        )
    }

    val userPinnedItems = remember(pinnedPackages, installedApps) {
        pinnedPackages.mapNotNull { pkg ->
            installedApps.find { it.packageName == pkg }?.let { app ->
                DockItem(
                    id = "pinned_$pkg",
                    label = app.name,
                    kind = DockSlotKind.ANDROID_APP,
                    targetPackages = listOf(pkg),
                    isPinnedSection = true
                )
            }
        }
    }

    val visible = !settings.dockAutoHide || isHoveredDock || openWindows.any { it.isMinimized }

    Box(
        modifier = modifier
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        when (event.type) {
                            PointerEventType.Enter -> isHoveredDock = true
                            PointerEventType.Exit -> isHoveredDock = false
                        }
                    }
                }
            },
        contentAlignment = when (settings.dockPosition) {
            DockPosition.BOTTOM -> Alignment.BottomCenter
            DockPosition.LEFT -> Alignment.CenterStart
            DockPosition.RIGHT -> Alignment.CenterEnd
        }
    ) {
        if (settings.dockAutoHide && !visible) {
            Box(
                modifier = if (isVertical) {
                    Modifier.width(16.dp).height(360.dp)
                } else {
                    Modifier.width(420.dp).height(16.dp)
                }
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = fadeIn() + if (isVertical) slideInHorizontally { if (settings.dockPosition == DockPosition.LEFT) -it / 2 else it / 2 } else slideInVertically { it / 2 },
            exit = fadeOut() + if (isVertical) slideOutHorizontally { if (settings.dockPosition == DockPosition.LEFT) -it / 2 else it / 2 } else slideOutVertically { it / 2 }
        ) {
            SequoiaGlassPanel(
                cornerRadius = 22.dp,
                alphaOverride = settings.dockOpacity,
                shadowElevation = 18.dp
            ) {
                val allAndroidSection = remember(defaultAndroidBarItems, userPinnedItems) {
                    (defaultAndroidBarItems + userPinnedItems)
                        .distinctBy { it.targetPackages.firstOrNull() ?: it.id }
                }

                if (isVertical) {
                    Column(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DockContentSlots(
                            isVertical = true,
                            coreItems = coreItems,
                            androidSectionItems = allAndroidSection,
                            pinnedPackages = pinnedPackages,
                            installedApps = installedApps,
                            openWindows = openWindows,
                            trashCount = trashCount,
                            settings = settings,
                            dividerColor = colors.textSecondary.copy(alpha = 0.45f),
                            onOpenInternalApp = onOpenInternalApp,
                            onToggleLaunchpad = onToggleLaunchpad,
                            onLaunchAndroidApp = onLaunchAndroidApp,
                            onUnpinPackage = onUnpinPackage,
                            onReorderPinnedPackages = onReorderPinnedPackages
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DockContentSlots(
                            isVertical = false,
                            coreItems = coreItems,
                            androidSectionItems = allAndroidSection,
                            pinnedPackages = pinnedPackages,
                            installedApps = installedApps,
                            openWindows = openWindows,
                            trashCount = trashCount,
                            settings = settings,
                            dividerColor = colors.textSecondary.copy(alpha = 0.45f),
                            onOpenInternalApp = onOpenInternalApp,
                            onToggleLaunchpad = onToggleLaunchpad,
                            onLaunchAndroidApp = onLaunchAndroidApp,
                            onUnpinPackage = onUnpinPackage,
                            onReorderPinnedPackages = onReorderPinnedPackages
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DockContentSlots(
    isVertical: Boolean,
    coreItems: List<DockItem>,
    androidSectionItems: List<DockItem>,
    pinnedPackages: List<String>,
    installedApps: List<InstalledAppInfo>,
    openWindows: List<DesktopWindowState>,
    trashCount: Int,
    settings: SequoiaSettings,
    dividerColor: Color,
    onOpenInternalApp: (InternalAppType) -> Unit,
    onToggleLaunchpad: () -> Unit,
    onLaunchAndroidApp: (String, List<String>) -> Unit,
    onUnpinPackage: (String) -> Unit,
    onReorderPinnedPackages: (String, String) -> Unit
) {
    coreItems.forEach { item ->
        val isRunning = item.internalApp != null && openWindows.any { it.appType == item.internalApp }
        val resolvedAndroidApp = item.targetPackages.firstNotNullOfOrNull { pkg ->
            installedApps.find { it.packageName == pkg }
        }

        DockSlotView(
            item = item,
            iconSizeDp = settings.dockIconSizeDp,
            animationsEnabled = settings.animationsEnabled,
            isRunning = isRunning,
            resolvedApp = resolvedAndroidApp,
            trashCount = 0,
            onClick = {
                when {
                    item.id == "launchpad" -> onToggleLaunchpad()
                    item.internalApp != null -> onOpenInternalApp(item.internalApp)
                    else -> onLaunchAndroidApp(item.label, item.targetPackages)
                }
            },
            onUnpin = null,
            onDragSwap = null
        )
    }

    // Divider 1
    Box(
        modifier = if (isVertical) {
            Modifier.height(1.dp).width((settings.dockIconSizeDp * 0.78f).dp).background(dividerColor)
        } else {
            Modifier.width(1.dp).height((settings.dockIconSizeDp * 0.78f).dp).background(dividerColor)
        }
    )

    androidSectionItems.forEachIndexed { index, item ->
        val pkg = item.targetPackages.firstOrNull()
        val resolvedAndroidApp = item.targetPackages.firstNotNullOfOrNull { candidate ->
            installedApps.find { it.packageName == candidate }
        }
        val isUserPinned = pkg != null && pinnedPackages.contains(pkg)

        DockSlotView(
            item = item,
            iconSizeDp = settings.dockIconSizeDp,
            animationsEnabled = settings.animationsEnabled,
            isRunning = false,
            resolvedApp = resolvedAndroidApp,
            trashCount = 0,
            onClick = { onLaunchAndroidApp(item.label, item.targetPackages) },
            onUnpin = if (isUserPinned && pkg != null) {
                { onUnpinPackage(pkg) }
            } else null,
            onDragSwap = if (isUserPinned && pkg != null && pinnedPackages.size > 1) {
                { direction ->
                    val curIdx = pinnedPackages.indexOf(pkg)
                    val targetIdx = (curIdx + direction).coerceIn(0, pinnedPackages.lastIndex)
                    if (curIdx >= 0 && curIdx != targetIdx) {
                        onReorderPinnedPackages(pkg, pinnedPackages[targetIdx])
                    }
                }
            } else null
        )
    }

    // Divider 2 before Trash
    Box(
        modifier = if (isVertical) {
            Modifier.height(1.dp).width((settings.dockIconSizeDp * 0.78f).dp).background(dividerColor)
        } else {
            Modifier.width(1.dp).height((settings.dockIconSizeDp * 0.78f).dp).background(dividerColor)
        }
    )

    DockSlotView(
        item = DockItem("trash", "Trash", DockSlotKind.TRASH, internalApp = InternalAppType.TRASH),
        iconSizeDp = settings.dockIconSizeDp,
        animationsEnabled = settings.animationsEnabled,
        isRunning = openWindows.any { it.appType == InternalAppType.TRASH } || trashCount > 0,
        resolvedApp = null,
        trashCount = trashCount,
        onClick = { onOpenInternalApp(InternalAppType.TRASH) },
        onUnpin = null,
        onDragSwap = null
    )
}

@OptIn(ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class)
@Composable
private fun DockSlotView(
    item: DockItem,
    iconSizeDp: Float,
    animationsEnabled: Boolean,
    isRunning: Boolean,
    resolvedApp: InstalledAppInfo?,
    trashCount: Int,
    onClick: () -> Unit,
    onUnpin: (() -> Unit)?,
    onDragSwap: ((Int) -> Unit)?
) {
    val colors = LocalSequoiaColors.current
    var hovered by remember { mutableStateOf(false) }
    var bouncing by remember { mutableStateOf(false) }
    var showContext by remember { mutableStateOf(false) }
    var dragOffsetPx by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()

    val targetScale = when {
        !animationsEnabled -> 1f
        bouncing -> 1.28f
        hovered -> 1.24f
        else -> 1f
    }

    val scale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "dockMagnify"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .offset { IntOffset(dragOffsetPx.roundToInt(), 0) }
            .pointerInput(item.id) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        when (event.type) {
                            PointerEventType.Enter -> hovered = true
                            PointerEventType.Exit -> hovered = false
                            PointerEventType.Press -> {
                                if (event.buttons.isSecondaryPressed && onUnpin != null) {
                                    showContext = true
                                }
                            }
                        }
                    }
                }
            }
            .then(
                if (onDragSwap != null) {
                    Modifier.pointerInput(item.id) {
                        detectDragGestures(
                            onDragEnd = {
                                if (dragOffsetPx > 32f) onDragSwap(1)
                                else if (dragOffsetPx < -32f) onDragSwap(-1)
                                dragOffsetPx = 0f
                            },
                            onDragCancel = { dragOffsetPx = 0f }
                        ) { change, dragAmount ->
                            change.consume()
                            dragOffsetPx = (dragOffsetPx + dragAmount.x).coerceIn(-64f, 64f)
                        }
                    }
                } else Modifier
            )
    ) {
        if (hovered) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = colors.glassElevated,
                shadowElevation = 4.dp,
                modifier = Modifier.padding(bottom = 4.dp)
            ) {
                Text(
                    text = item.label,
                    color = colors.textPrimary,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .size(iconSizeDp.dp)
                .scale(scale)
                .clip(RoundedCornerShape(14.dp))
                .combinedClickable(
                    onClick = {
                        if (animationsEnabled) {
                            scope.launch {
                                bouncing = true
                                delay(160)
                                bouncing = false
                            }
                        }
                        onClick()
                    },
                    onLongClick = { if (onUnpin != null) showContext = true }
                ),
            contentAlignment = Alignment.Center
        ) {
            if (resolvedApp?.icon != null) {
                Image(
                    bitmap = resolvedApp.icon,
                    contentDescription = item.label,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                val (grad, vec) = dockArtworkFor(item, trashCount)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(grad)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = vec,
                        contentDescription = item.label,
                        tint = Color.White,
                        modifier = Modifier.size((iconSizeDp * 0.56f).dp)
                    )
                }
            }

            if (onUnpin != null) {
                DropdownMenu(expanded = showContext, onDismissRequest = { showContext = false }) {
                    DropdownMenuItem(
                        text = { Text("Убрать из Dock") },
                        onClick = { showContext = false; onUnpin() }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Box(
            modifier = Modifier
                .size(4.5.dp)
                .clip(CircleShape)
                .background(if (isRunning) colors.textPrimary else Color.Transparent)
        )
    }
}

private fun dockArtworkFor(item: DockItem, trashCount: Int): Pair<List<Color>, ImageVector> {
    return when (item.id) {
        "finder" -> listOf(Color(0xFF4BA3FF), Color(0xFF1D6CE0)) to Icons.Rounded.SentimentSatisfiedAlt
        "launchpad" -> listOf(Color(0xFF9C7BFF), Color(0xFF5B9BFF)) to Icons.Rounded.Apps
        "safari" -> listOf(Color(0xFF39B8FF), Color(0xFF1A73E8)) to Icons.Rounded.Explore
        "mail" -> listOf(Color(0xFF47A1FF), Color(0xFF2869D6)) to Icons.Rounded.Mail
        "photos" -> listOf(Color(0xFFFF7A59), Color(0xFFFFBE3D)) to Icons.Rounded.PhotoLibrary
        "calendar" -> listOf(Color(0xFFFF5E57), Color(0xFFD63031)) to Icons.Rounded.CalendarMonth
        "notes" -> listOf(Color(0xFFFFD43B), Color(0xFFF59F00)) to Icons.Rounded.EditNote
        "reminders" -> listOf(Color(0xFF5B9BFF), Color(0xFF364FC7)) to Icons.Rounded.Checklist
        "settings" -> listOf(Color(0xFF64748B), Color(0xFF334155)) to Icons.Rounded.Settings
        "trash" -> listOf(Color(0xFF475569), Color(0xFF1E293B)) to
            if (trashCount > 0) Icons.Rounded.Delete else Icons.Rounded.DeleteOutline
        else -> listOf(Color(0xFF3B82F6), Color(0xFF1D4ED8)) to Icons.Rounded.Android
    }
}
