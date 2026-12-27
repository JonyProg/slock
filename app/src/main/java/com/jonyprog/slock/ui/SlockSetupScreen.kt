package com.jonyprog.slock.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.jonyprog.slock.R
import com.jonyprog.slock.domain.LockTriggerMode
import com.jonyprog.slock.domain.OverlayServiceState
import com.jonyprog.slock.domain.SlockConfig
import com.jonyprog.slock.domain.UnlockMode
import com.jonyprog.slock.overlay.BlackLockOverlayView

@Composable
fun SlockSetupScreen(
    config: SlockConfig,
    hasOverlayPermission: Boolean,
    hasNotificationListenerAccess: Boolean,
    hasYouTubeSkipAccess: Boolean,
    overlayState: OverlayServiceState,
    showPracticeModal: Boolean,
    onRequestOverlayPermission: () -> Unit,
    onRequestNotificationListenerAccess: () -> Unit,
    onRequestYouTubeSkipAccess: () -> Unit,
    onStartBubble: () -> Unit,
    onStopOverlay: () -> Unit,
    onSelectLockTriggerMode: (LockTriggerMode) -> Unit,
    onSelectUnlockMode: (UnlockMode) -> Unit,
    onToggleDimOled: (Boolean) -> Unit,
    onToggleShowClock: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onToggleElRhinoTimer: (Boolean) -> Unit,
    onToggleYouTubeAdSkip: (Boolean) -> Unit,
    onOpenPractice: () -> Unit,
    onClosePractice: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SlockColors.ObsidianBg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            HeaderSection(overlayState = overlayState)

            PermissionAndLaunchCard(
                hasOverlayPermission = hasOverlayPermission,
                overlayState = overlayState,
                onRequestOverlayPermission = onRequestOverlayPermission,
                onStartBubble = onStartBubble,
                onStopOverlay = onStopOverlay
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel("SPERRMETHODE")
                LockTriggerMode.entries.forEach { mode ->
                    ChoiceCard(
                        title = mode.title,
                        badge = mode.badge,
                        description = mode.shortDescription,
                        selected = config.lockTriggerMode == mode,
                        tag = "lock_trigger_${mode.name.lowercase()}",
                        onSelect = { onSelectLockTriggerMode(mode) }
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel("ENTSPERRMETHODE")
                UnlockMode.entries.forEach { mode ->
                    ChoiceCard(
                        title = mode.title,
                        badge = mode.badge,
                        description = mode.shortDescription,
                        selected = config.unlockMode == mode,
                        tag = "unlock_mode_${mode.name.lowercase()}",
                        onSelect = { onSelectUnlockMode(mode) }
                    )
                }
            }

            OutlinedButton(
                onClick = onOpenPractice,
                border = BorderStroke(1.dp, SlockColors.HairlineBorder),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = SlockColors.SurfaceCard,
                    contentColor = SlockColors.TextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("practice_unlock_button")
                    .semantics { contentDescription = "Entsperren üben" }
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_eclipse_keyhole),
                    contentDescription = null,
                    tint = Color.Unspecified,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Entsperren üben",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel("ANZEIGE & SENSORIK")
                SettingsGroupCard(
                    config = config,
                    onToggleDimOled = onToggleDimOled,
                    onToggleShowClock = onToggleShowClock,
                    onToggleHaptics = onToggleHaptics
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel("LIVE-MODULE IM SPERRMODUS")
                LiveModulesCard(
                    enableElRhinoTimer = config.enableElRhinoTimer,
                    enableYouTubeAdSkip = config.enableYouTubeAdSkip,
                    hasNotificationListenerAccess = hasNotificationListenerAccess,
                    hasYouTubeSkipAccess = hasYouTubeSkipAccess,
                    onToggleElRhinoTimer = onToggleElRhinoTimer,
                    onToggleYouTubeAdSkip = onToggleYouTubeAdSkip,
                    onRequestNotificationListenerAccess = onRequestNotificationListenerAccess,
                    onRequestYouTubeSkipAccess = onRequestYouTubeSkipAccess
                )
            }

            EmergencyNoteCard()

            Spacer(modifier = Modifier.height(8.dp))
        }

        AnimatedVisibility(visible = showPracticeModal) {
            PracticeOverlayModal(
                config = config,
                onDismiss = onClosePractice
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        color = SlockColors.TextSecondary,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.8.sp,
        modifier = Modifier.padding(start = 4.dp)
    )
}

@Composable
private fun HeaderSection(overlayState: OverlayServiceState) {
    val statusText = when (overlayState) {
        OverlayServiceState.STOPPED -> "Inaktiv"
        OverlayServiceState.FLOATING_BUBBLE -> "Orb aktiv"
        OverlayServiceState.BLACK_LOCK -> "Gesperrt"
    }
    val statusColor = when (overlayState) {
        OverlayServiceState.STOPPED -> SlockColors.TextSecondary
        OverlayServiceState.FLOATING_BUBBLE -> SlockColors.SuccessMint
        OverlayServiceState.BLACK_LOCK -> SlockColors.AccentCyan
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(SlockColors.OledBlack)
                    .border(
                        width = 1.6.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(SlockColors.AccentCyan, SlockColors.AccentIndigo)
                        ),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_eclipse_keyhole),
                    contentDescription = null,
                    tint = Color.Unspecified,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "sLock",
                    color = SlockColors.TextPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .testTag("app_title")
                        .semantics { contentDescription = "sLock" }
                )
                Text(
                    text = "OLED-Bildschirmsperre",
                    color = SlockColors.TextSecondary,
                    fontSize = 13.sp
                )
            }
        }

        Surface(
            color = SlockColors.SurfaceCard,
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(1.dp, SlockColors.HairlineBorder)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(statusColor)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = statusText,
                    color = SlockColors.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.testTag("service_status_badge")
                )
            }
        }
    }
}

@Composable
private fun PermissionAndLaunchCard(
    hasOverlayPermission: Boolean,
    overlayState: OverlayServiceState,
    onRequestOverlayPermission: () -> Unit,
    onStartBubble: () -> Unit,
    onStopOverlay: () -> Unit
) {
    Surface(
        color = SlockColors.SurfaceCard,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (hasOverlayPermission) SlockColors.HairlineBorder else SlockColors.AccentCyan.copy(alpha = 0.5f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier.background(
                Brush.verticalGradient(
                    colors = listOf(SlockColors.AccentCyan.copy(alpha = 0.08f), Color.Transparent)
                )
            )
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!hasOverlayPermission) {
                    Text(
                        text = "Berechtigung erforderlich",
                        color = SlockColors.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Erlaube „Über anderen Apps einblenden“, damit der schwebende Eclipse Orb über YouTube und anderen Apps erscheint.",
                        color = SlockColors.TextSecondary,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                    Button(
                        onClick = onRequestOverlayPermission,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SlockColors.AccentCyan,
                            contentColor = SlockColors.ObsidianBg
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("grant_overlay_permission_button")
                            .semantics { contentDescription = "Overlay-Berechtigung erteilen" }
                    ) {
                        Text(
                            text = "Berechtigung öffnen",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                } else {
                    Text(
                        text = "Eclipse Orb",
                        color = SlockColors.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Beim nächsten Start über das App-Icon erscheint sofort der frei verschiebbare Eclipse Orb.",
                        color = SlockColors.TextSecondary,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onStartBubble,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SlockColors.AccentCyan,
                                contentColor = SlockColors.ObsidianBg
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("start_bubble_button")
                                .semantics { contentDescription = "Schwebendes Icon starten" }
                        ) {
                            Text(
                                text = if (overlayState == OverlayServiceState.STOPPED) "Orb starten" else "Orb zeigen",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (overlayState != OverlayServiceState.STOPPED) {
                            OutlinedButton(
                                onClick = onStopOverlay,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, SlockColors.DangerRed.copy(alpha = 0.45f)),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = SlockColors.DangerSurface,
                                    contentColor = SlockColors.DangerRed
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("stop_overlay_button")
                                    .semantics { contentDescription = "Overlay beenden" }
                            ) {
                                Text(
                                    text = "Beenden",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChoiceCard(
    title: String,
    badge: String,
    description: String,
    selected: Boolean,
    tag: String,
    onSelect: () -> Unit
) {
    Surface(
        color = if (selected) SlockColors.SurfaceElevated else SlockColors.SurfaceCard,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) SlockColors.ActiveBorder else SlockColors.HairlineBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .testTag(tag)
            .semantics(mergeDescendants = true) {
                contentDescription = "$title${if (selected) " ausgewählt" else ""}"
                role = Role.RadioButton
            }
            .clickable(onClick = onSelect)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    color = SlockColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Surface(
                    color = if (selected) SlockColors.AccentCyan.copy(alpha = 0.16f) else SlockColors.ObsidianBg,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = if (selected) "Aktiv" else badge,
                        color = if (selected) SlockColors.AccentCyan else SlockColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
            }
            Text(
                text = description,
                color = SlockColors.TextSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )
        }
    }
}

@Composable
private fun SettingsGroupCard(
    config: SlockConfig,
    onToggleDimOled: (Boolean) -> Unit,
    onToggleShowClock: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit
) {
    Surface(
        color = SlockColors.SurfaceCard,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, SlockColors.HairlineBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)) {
            SettingToggleRow(
                title = "Adaptive Helligkeit",
                subtitle = "Steuert Uhr & Display über den Lichtsensor (OLED-schonend)",
                checked = config.dimOledScreen,
                tag = "toggle_dim_oled",
                onCheckedChange = onToggleDimOled
            )
            HorizontalDivider(thickness = 0.5.dp, color = SlockColors.HairlineBorder)
            SettingToggleRow(
                title = "Pixel-Uhr anzeigen",
                subtitle = "Zweizeilige Uhr mit Burn-In-Schutz auf Schwarz",
                checked = config.showClock,
                tag = "toggle_show_clock",
                onCheckedChange = onToggleShowClock
            )
            HorizontalDivider(thickness = 0.5.dp, color = SlockColors.HairlineBorder)
            SettingToggleRow(
                title = "Haptisches Feedback",
                subtitle = "Dezente Impulse beim Entsperren",
                checked = config.hapticFeedback,
                tag = "toggle_haptics",
                onCheckedChange = onToggleHaptics
            )
        }
    }
}

@Composable
private fun LiveModulesCard(
    enableElRhinoTimer: Boolean,
    enableYouTubeAdSkip: Boolean,
    hasNotificationListenerAccess: Boolean,
    hasYouTubeSkipAccess: Boolean,
    onToggleElRhinoTimer: (Boolean) -> Unit,
    onToggleYouTubeAdSkip: (Boolean) -> Unit,
    onRequestNotificationListenerAccess: () -> Unit,
    onRequestYouTubeSkipAccess: () -> Unit
) {
    Surface(
        color = SlockColors.SurfaceCard,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, SlockColors.HairlineBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)) {
            LiveModuleRow(
                title = "El Rhino Satzpause",
                subtitle = "Zeigt den Live-Countdown oben auf dem Sperrbildschirm",
                checked = enableElRhinoTimer,
                permissionGranted = hasNotificationListenerAccess,
                tag = "live_module_el_rhino",
                onCheckedChange = onToggleElRhinoTimer,
                onGrantClick = onRequestNotificationListenerAccess
            )
            HorizontalDivider(thickness = 0.5.dp, color = SlockColors.HairlineBorder)
            LiveModuleRow(
                title = "YouTube-Werbung überspringen",
                subtitle = "Zeigt unten eine Pill, nur solange Werbung überspringbar ist",
                checked = enableYouTubeAdSkip,
                permissionGranted = hasYouTubeSkipAccess,
                tag = "live_module_youtube_skip",
                onCheckedChange = onToggleYouTubeAdSkip,
                onGrantClick = onRequestYouTubeSkipAccess
            )
        }
    }
}

@Composable
private fun LiveModuleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    permissionGranted: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit,
    onGrantClick: () -> Unit
) {
    Column(modifier = Modifier.padding(vertical = 10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = title,
                    color = SlockColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = subtitle,
                    color = SlockColors.TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = SlockColors.ObsidianBg,
                    checkedTrackColor = SlockColors.AccentCyan,
                    uncheckedThumbColor = SlockColors.TextSecondary,
                    uncheckedTrackColor = SlockColors.SurfaceElevated,
                    uncheckedBorderColor = SlockColors.HairlineBorder
                ),
                modifier = Modifier
                    .testTag("${tag}_toggle")
                    .semantics { contentDescription = title }
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = if (permissionGranted) {
                    SlockColors.SuccessMint.copy(alpha = 0.14f)
                } else {
                    SlockColors.AccentCyan.copy(alpha = 0.14f)
                },
                shape = RoundedCornerShape(999.dp)
            ) {
                Text(
                    text = if (permissionGranted) "Bereit" else "Freigabe nötig",
                    color = if (permissionGranted) SlockColors.SuccessMint else SlockColors.AccentCyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
            if (!permissionGranted) {
                TextButton(
                    onClick = onGrantClick,
                    modifier = Modifier
                        .testTag("${tag}_grant_button")
                        .semantics { contentDescription = "$title freigeben" }
                ) {
                    Text(
                        text = "Freigeben",
                        color = SlockColors.AccentCyan,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                color = SlockColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                color = SlockColors.TextSecondary,
                fontSize = 12.sp
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = SlockColors.ObsidianBg,
                checkedTrackColor = SlockColors.AccentCyan,
                uncheckedThumbColor = SlockColors.TextSecondary,
                uncheckedTrackColor = SlockColors.SurfaceElevated,
                uncheckedBorderColor = SlockColors.HairlineBorder
            ),
            modifier = Modifier
                .testTag(tag)
                .semantics { contentDescription = title }
        )
    }
}

@Composable
private fun EmergencyNoteCard() {
    Surface(
        color = SlockColors.SurfaceCard,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, SlockColors.HairlineBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Notfall-Entsperrung: 5× kurz die Leiser-Taste drücken entsperrt den Bildschirm jederzeit sofort.",
                color = SlockColors.TextSecondary,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                modifier = Modifier.testTag("emergency_hint_text")
            )
        }
    }
}

@Composable
private fun PracticeOverlayModal(
    config: SlockConfig,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SlockColors.OledBlack)
            .testTag("practice_overlay_modal")
    ) {
        AndroidView(
            factory = { ctx ->
                BlackLockOverlayView(
                    context = ctx,
                    config = config,
                    practiceMode = true,
                    onUnlocked = onDismiss
                )
            },
            update = { view ->
                view.updateConfig(config)
            },
            modifier = Modifier.fillMaxSize()
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Übungsmodus · ${config.unlockMode.title}",
                color = SlockColors.TextSecondary,
                fontSize = 13.sp,
                modifier = Modifier.testTag("practice_mode_label")
            )
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .testTag("close_practice_button")
                    .semantics { contentDescription = "Übungsmodus schließen" }
            ) {
                Text(
                    text = "Zurück",
                    color = SlockColors.AccentCyan,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}
