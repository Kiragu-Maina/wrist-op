package com.kiragu.wristop.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Watch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kiragu.wristop.model.AlertTier
import com.kiragu.wristop.model.AuditEntry
import com.kiragu.wristop.model.GroupFilterRule
import com.kiragu.wristop.model.GroupPlatform
import com.kiragu.wristop.model.RoutineNudge
import com.kiragu.wristop.model.UiSnapshot
import com.kiragu.wristop.model.VipRule
import com.kiragu.wristop.model.WristMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class NavTab(val label: String, val icon: ImageVector) {
    TODAY("Today", Icons.Outlined.Watch),
    RULES("Rules", Icons.Outlined.Tune),
    ACTIVITY("Activity", Icons.Outlined.History)
}

private enum class ActivityFilter(val label: String) {
    ALL("All"),
    SENT("Sent"),
    BLOCKED("Blocked")
}

@Composable
fun CommandCenterScreen(
    snapshot: UiSnapshot,
    hasListenerAccess: Boolean,
    hasPostPermission: Boolean,
    isNtfyInstalled: Boolean,
    isMiFitnessInstalled: Boolean,
    onOpenListenerSettings: () -> Unit,
    onRequestPostPermission: () -> Unit,
    onPickContact: () -> Unit,
    onOpenNtfy: () -> Unit,
    onOpenMiFitness: () -> Unit,
    onModeChange: (WristMode) -> Unit,
    onTestBuzz: () -> Unit,
    onAddVip: (String) -> Unit,
    onToggleVip: (String) -> Unit,
    onRemoveVip: (String) -> Unit,
    onSaveGroupFilter: (String?, GroupPlatform, String, String, String, AlertTier) -> Unit,
    onToggleGroupFilter: (String) -> Unit,
    onRemoveGroupFilter: (String) -> Unit,
    onAddNudge: (Int, Int, String, String) -> Unit,
    onToggleNudge: (String) -> Unit,
    onRemoveNudge: (String) -> Unit,
    onBudgetChange: (Int) -> Unit,
    onDedupeChange: (Int) -> Unit,
    onAutoDismissNtfyChange: (Boolean) -> Unit,
    onClearAudit: () -> Unit
) {
    var activeTab by remember { mutableStateOf(NavTab.TODAY) }

    Scaffold(
        containerColor = WristColors.Canvas,
        topBar = {
            TopHeaderBar(
                title = when (activeTab) {
                    NavTab.TODAY -> "WristOp"
                    NavTab.RULES -> "Rules"
                    NavTab.ACTIVITY -> "Activity"
                },
                mode = snapshot.config.mode,
                showTestBuzz = activeTab == NavTab.TODAY,
                onTestBuzz = onTestBuzz
            )
        },
        bottomBar = {
            QuietBottomNav(
                activeTab = activeTab,
                onSelect = { activeTab = it }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (activeTab) {
                NavTab.TODAY -> TodayTab(
                    snapshot = snapshot,
                    hasListenerAccess = hasListenerAccess,
                    hasPostPermission = hasPostPermission,
                    onOpenListenerSettings = onOpenListenerSettings,
                    onRequestPostPermission = onRequestPostPermission,
                    onModeChange = onModeChange,
                    onViewAllActivity = { activeTab = NavTab.ACTIVITY },
                    onOpenRules = { activeTab = NavTab.RULES }
                )

                NavTab.RULES -> RulesTab(
                    snapshot = snapshot,
                    isNtfyInstalled = isNtfyInstalled,
                    isMiFitnessInstalled = isMiFitnessInstalled,
                    onPickContact = onPickContact,
                    onOpenNtfy = onOpenNtfy,
                    onOpenMiFitness = onOpenMiFitness,
                    onAddVip = onAddVip,
                    onToggleVip = onToggleVip,
                    onRemoveVip = onRemoveVip,
                    onSaveGroupFilter = onSaveGroupFilter,
                    onToggleGroupFilter = onToggleGroupFilter,
                    onRemoveGroupFilter = onRemoveGroupFilter,
                    onAddNudge = onAddNudge,
                    onToggleNudge = onToggleNudge,
                    onRemoveNudge = onRemoveNudge,
                    onBudgetChange = onBudgetChange,
                    onDedupeChange = onDedupeChange,
                    onAutoDismissNtfyChange = onAutoDismissNtfyChange
                )

                NavTab.ACTIVITY -> ActivityTab(
                    entries = snapshot.state.auditLog,
                    onClear = onClearAudit
                )
            }
        }
    }
}

@Composable
private fun TopHeaderBar(
    title: String,
    mode: WristMode,
    showTestBuzz: Boolean,
    onTestBuzz: () -> Unit
) {
    val dotColor by animateColorAsState(
        targetValue = modeAccent(mode),
        animationSpec = tween(240),
        label = "modeDot"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 24.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = WristColors.InkPrimary
            )
        }
        if (showTestBuzz) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(WristColors.Surface)
                    .clickable(onClick = onTestBuzz)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.NotificationsActive,
                    contentDescription = "Send test buzz",
                    tint = WristColors.InkPrimary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Test buzz",
                    style = MaterialTheme.typography.labelMedium,
                    color = WristColors.InkPrimary
                )
            }
        }
    }
}

@Composable
private fun QuietBottomNav(
    activeTab: NavTab,
    onSelect: (NavTab) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(WristColors.Canvas)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(color = WristColors.Hairline, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NavTab.entries.forEach { tab ->
                val selected = tab == activeTab
                val tint = if (selected) WristColors.InkPrimary else WristColors.InkMuted
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelect(tab) }
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = tint,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = tint
                    )
                }
            }
        }
    }
}

/* ----------------------------- TODAY TAB ----------------------------- */

@Composable
private fun TodayTab(
    snapshot: UiSnapshot,
    hasListenerAccess: Boolean,
    hasPostPermission: Boolean,
    onOpenListenerSettings: () -> Unit,
    onRequestPostPermission: () -> Unit,
    onModeChange: (WristMode) -> Unit,
    onViewAllActivity: () -> Unit,
    onOpenRules: () -> Unit
) {
    val config = snapshot.config
    val state = snapshot.state

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(28.dp)
    ) {
        if (!hasListenerAccess || !hasPostPermission) {
            item {
                SetupBanner(
                    hasListenerAccess = hasListenerAccess,
                    hasPostPermission = hasPostPermission,
                    onOpenListenerSettings = onOpenListenerSettings,
                    onRequestPostPermission = onRequestPostPermission
                )
            }
        }

        // 1. Primary Control: Mode Segmented Dial
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ModeSegmentedControl(
                    currentMode = config.mode,
                    onModeChange = onModeChange
                )
                Text(
                    text = modeDescription(config.mode),
                    style = MaterialTheme.typography.bodyMedium,
                    color = WristColors.InkSecondary
                )
            }
        }

        // 2. Hero Signal Meter: Discrete Budget Bars + Quiet Counter
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(WristColors.Surface)
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column {
                        Text(
                            text = "${state.intentionalUsedToday} of ${config.dailyBudget}",
                            style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"),
                            color = WristColors.InkPrimary
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Non-critical buzzes used today",
                            style = MaterialTheme.typography.bodyMedium,
                            color = WristColors.InkSecondary
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "${state.blockedToday}",
                            style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                            color = WristColors.Sage
                        )
                        Text(
                            text = "Blocked",
                            style = MaterialTheme.typography.labelMedium,
                            color = WristColors.InkSecondary
                        )
                    }
                }

                DiscreteBudgetBars(
                    used = state.intentionalUsedToday,
                    total = config.dailyBudget
                )
            }
        }

        // 3. Active Curation Summary
        item {
            val activeVips = config.vips.count { it.enabled }
            val activeGroups = config.groupFilters.count { it.enabled }
            val activeNudges = config.nudges.count { it.enabled }
            val summaryText = buildString {
                append("$activeVips VIPs")
                if (activeGroups > 0) {
                    append(" · $activeGroups ")
                    append(if (activeGroups == 1) "group" else "groups")
                }
                append(" · $activeNudges nudges")
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(WristColors.Surface)
                    .clickable(onClick = onOpenRules)
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = summaryText,
                        style = MaterialTheme.typography.titleMedium,
                        color = WristColors.InkPrimary
                    )
                    Text(
                        text = "${config.dedupeWindowMinutes}-minute cooldown per source",
                        style = MaterialTheme.typography.bodyMedium,
                        color = WristColors.InkSecondary
                    )
                }
                Text(
                    text = "Edit",
                    style = MaterialTheme.typography.labelMedium,
                    color = WristColors.Terracotta
                )
            }
        }

        // 4. Recent Activity Evidence (top 4)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recent",
                        style = MaterialTheme.typography.titleMedium,
                        color = WristColors.InkPrimary
                    )
                    if (state.auditLog.isNotEmpty()) {
                        Text(
                            text = "See all",
                            style = MaterialTheme.typography.labelMedium,
                            color = WristColors.InkSecondary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onViewAllActivity)
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                }

                if (state.auditLog.isEmpty()) {
                    Text(
                        text = "Nothing evaluated yet. Tap Test buzz above or send a wrist-ping from your Mac.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = WristColors.InkMuted
                    )
                } else {
                    Column {
                        state.auditLog.take(4).forEachIndexed { index, entry ->
                            ActivityTimelineRow(entry)
                            if (index < minOf(state.auditLog.size, 4) - 1) {
                                HorizontalDivider(color = WristColors.Hairline, thickness = 1.dp)
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun SetupBanner(
    hasListenerAccess: Boolean,
    hasPostPermission: Boolean,
    onOpenListenerSettings: () -> Unit,
    onRequestPostPermission: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF261816))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Finish setup to guard your wrist",
            style = MaterialTheme.typography.titleMedium,
            color = WristColors.InkPrimary
        )
        Text(
            text = "WristOp needs notification access to filter VIPs and ntfy alerts, plus permission to post curated alerts to Mi Fitness.",
            style = MaterialTheme.typography.bodyMedium,
            color = WristColors.InkSecondary
        )
        if (!hasListenerAccess) {
            Button(
                onClick = onOpenListenerSettings,
                colors = ButtonDefaults.buttonColors(
                    containerColor = WristColors.Vermilion,
                    contentColor = WristColors.InkPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Grant Notification Access")
            }
        }
        if (!hasPostPermission) {
            Button(
                onClick = onRequestPostPermission,
                colors = ButtonDefaults.buttonColors(
                    containerColor = WristColors.Terracotta,
                    contentColor = WristColors.Canvas
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Allow WristOp Notifications")
            }
        }
    }
}

@Composable
private fun ModeSegmentedControl(
    currentMode: WristMode,
    onModeChange: (WristMode) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(WristColors.Surface)
            .padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        WristMode.entries.forEach { mode ->
            val selected = mode == currentMode
            val bgColor by animateColorAsState(
                targetValue = if (selected) modeAccent(mode) else Color.Transparent,
                animationSpec = tween(220),
                label = "segBg"
            )
            val textColor by animateColorAsState(
                targetValue = if (selected) WristColors.Canvas else WristColors.InkSecondary,
                animationSpec = tween(220),
                label = "segText"
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(bgColor)
                    .clickable { onModeChange(mode) }
                    .padding(vertical = 13.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = modeDisplayName(mode),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = textColor
                )
            }
        }
    }
}

@Composable
private fun DiscreteBudgetBars(used: Int, total: Int) {
    val barCount = total.coerceIn(1, 12)
    val filledColor = if (used >= total) WristColors.Vermilion else WristColors.Terracotta

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        for (i in 0 until barCount) {
            val isFilled = i < used
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (isFilled) filledColor else WristColors.SurfaceElevated)
            )
        }
    }
}

/* ----------------------------- RULES TAB ----------------------------- */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RulesTab(
    snapshot: UiSnapshot,
    isNtfyInstalled: Boolean,
    isMiFitnessInstalled: Boolean,
    onPickContact: () -> Unit,
    onOpenNtfy: () -> Unit,
    onOpenMiFitness: () -> Unit,
    onAddVip: (String) -> Unit,
    onToggleVip: (String) -> Unit,
    onRemoveVip: (String) -> Unit,
    onSaveGroupFilter: (String?, GroupPlatform, String, String, String, AlertTier) -> Unit,
    onToggleGroupFilter: (String) -> Unit,
    onRemoveGroupFilter: (String) -> Unit,
    onAddNudge: (Int, Int, String, String) -> Unit,
    onToggleNudge: (String) -> Unit,
    onRemoveNudge: (String) -> Unit,
    onBudgetChange: (Int) -> Unit,
    onDedupeChange: (Int) -> Unit,
    onAutoDismissNtfyChange: (Boolean) -> Unit
) {
    val config = snapshot.config
    var showManualVip by remember { mutableStateOf(false) }
    var vipInput by remember { mutableStateOf("") }

    var showAddGroup by remember { mutableStateOf(false) }
    var editingGroupId by remember { mutableStateOf<String?>(null) }
    var groupPlatform by remember { mutableStateOf(GroupPlatform.WHATSAPP) }
    var groupNameInput by remember { mutableStateOf("") }
    var groupKeywordsInput by remember { mutableStateOf("") }
    var groupExcludesInput by remember { mutableStateOf("") }
    var groupCritical by remember { mutableStateOf(false) }

    var showAddNudge by remember { mutableStateOf(false) }
    var showTimeDialog by remember { mutableStateOf(false) }
    var pickedHour by remember { mutableIntStateOf(8) }
    var pickedMinute by remember { mutableIntStateOf(0) }
    var nudgeTitle by remember { mutableStateOf("") }
    var nudgeAction by remember { mutableStateOf("") }

    if (showTimeDialog) {
        val timeState = rememberTimePickerState(
            initialHour = pickedHour,
            initialMinute = pickedMinute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimeDialog = false },
            containerColor = WristColors.Surface,
            title = { Text("Pick time", color = WristColors.InkPrimary) },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(onClick = {
                    pickedHour = timeState.hour
                    pickedMinute = timeState.minute
                    showTimeDialog = false
                }) {
                    Text("Set", color = WristColors.Terracotta)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimeDialog = false }) {
                    Text("Cancel", color = WristColors.InkSecondary)
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(28.dp)
    ) {
        // People (VIPs) with Native Android Contacts Picker
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "VIP people",
                        style = MaterialTheme.typography.titleMedium,
                        color = WristColors.InkPrimary
                    )
                    Text(
                        text = if (showManualVip) "Hide manual" else "Type manually",
                        style = MaterialTheme.typography.labelMedium,
                        color = WristColors.InkSecondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showManualVip = !showManualVip }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = "Only 1-on-1 WhatsApp and SMS messages from these people can buzz your wrist. Group chats stay blocked unless added below.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = WristColors.InkSecondary
                )

                if (config.vips.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(WristColors.Surface)
                    ) {
                        config.vips.forEachIndexed { idx, vip ->
                            VipItemRow(
                                vip = vip,
                                onToggle = { onToggleVip(vip.id) },
                                onRemove = { onRemoveVip(vip.id) }
                            )
                            if (idx < config.vips.lastIndex) {
                                HorizontalDivider(
                                    color = WristColors.Hairline,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }
                    }
                }

                // Native Contacts Picker CTA (zero READ_CONTACTS permission)
                Button(
                    onClick = onPickContact,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WristColors.InkPrimary,
                        contentColor = WristColors.Canvas
                    ),
                    contentPadding = PaddingValues(vertical = 14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PersonAdd,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Pick from Contacts")
                }

                if (showManualVip) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = vipInput,
                            onValueChange = { vipInput = it },
                            placeholder = { Text("Nickname (min 3 letters)", color = WristColors.InkMuted) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = quietTextFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                if (vipInput.trim().length >= 3) {
                                    onAddVip(vipInput.trim())
                                    vipInput = ""
                                    showManualVip = false
                                }
                            },
                            enabled = vipInput.trim().length >= 3,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = WristColors.SurfaceElevated,
                                contentColor = WristColors.InkPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp)
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = "Add VIP", modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }

        // Group Filters (WhatsApp + Telegram) with Optional Keyword Filter
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Group filters",
                        style = MaterialTheme.typography.titleMedium,
                        color = WristColors.InkPrimary
                    )
                    Text(
                        text = if (showAddGroup) "Close" else "Add",
                        style = MaterialTheme.typography.labelMedium,
                        color = WristColors.Terracotta,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                if (showAddGroup) {
                                    showAddGroup = false
                                    editingGroupId = null
                                } else {
                                    editingGroupId = null
                                    groupPlatform = GroupPlatform.WHATSAPP
                                    groupNameInput = ""
                                    groupKeywordsInput = ""
                                    groupExcludesInput = ""
                                    groupCritical = false
                                    showAddGroup = true
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = "Allow specific WhatsApp or Telegram groups, with optional include keywords and excluded people or words. Tap a rule to edit.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = WristColors.InkSecondary
                )

                if (config.groupFilters.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(WristColors.Surface)
                    ) {
                        config.groupFilters.forEachIndexed { idx, rule ->
                            GroupFilterItemRow(
                                rule = rule,
                                onEdit = {
                                    editingGroupId = rule.id
                                    groupPlatform = rule.platform
                                    groupNameInput = rule.groupName
                                    groupKeywordsInput = rule.keywords.joinToString(", ")
                                    groupExcludesInput = rule.excludeTerms.joinToString(", ")
                                    groupCritical = rule.tier == AlertTier.CRITICAL
                                    showAddGroup = true
                                },
                                onToggle = { onToggleGroupFilter(rule.id) },
                                onRemove = { onRemoveGroupFilter(rule.id) }
                            )
                            if (idx < config.groupFilters.lastIndex) {
                                HorizontalDivider(
                                    color = WristColors.Hairline,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }
                    }
                }

                if (showAddGroup) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(WristColors.Surface)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(WristColors.SurfaceElevated)
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            GroupPlatform.entries.forEach { p ->
                                val selected = p == groupPlatform
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(if (selected) WristColors.InkPrimary else Color.Transparent)
                                        .clickable { groupPlatform = p }
                                        .padding(vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = p.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) WristColors.Canvas else WristColors.InkSecondary
                                    )
                                }
                            }
                        }
                        OutlinedTextField(
                            value = groupNameInput,
                            onValueChange = { groupNameInput = it },
                            label = { Text("Group or channel name (min 3 letters)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = quietTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = groupKeywordsInput,
                            onValueChange = { groupKeywordsInput = it },
                            label = { Text("Include keywords (optional, comma-separated)") },
                            placeholder = { Text("e.g. New Sale, down, payment", color = WristColors.InkMuted) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = quietTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = groupExcludesInput,
                            onValueChange = { groupExcludesInput = it },
                            label = { Text("Exclude people / words (optional, comma-separated)") },
                            placeholder = { Text("e.g. Alex, Bot, test", color = WristColors.InkMuted) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = quietTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Critical priority", style = MaterialTheme.typography.bodyLarge, color = WristColors.InkPrimary)
                                Text(
                                    "Buzzes even in Focus mode and bypasses daily cap",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = WristColors.InkSecondary
                                )
                            }
                            Switch(
                                checked = groupCritical,
                                onCheckedChange = { groupCritical = it },
                                colors = quietSwitchColors()
                            )
                        }
                        Button(
                            onClick = {
                                if (groupNameInput.trim().length >= 3) {
                                    onSaveGroupFilter(
                                        editingGroupId,
                                        groupPlatform,
                                        groupNameInput.trim(),
                                        groupKeywordsInput,
                                        groupExcludesInput,
                                        if (groupCritical) AlertTier.CRITICAL else AlertTier.INTENTIONAL
                                    )
                                    editingGroupId = null
                                    groupNameInput = ""
                                    groupKeywordsInput = ""
                                    groupExcludesInput = ""
                                    groupCritical = false
                                    showAddGroup = false
                                }
                            },
                            enabled = groupNameInput.trim().length >= 3,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = WristColors.InkPrimary,
                                contentColor = WristColors.Canvas
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (editingGroupId != null) "Update group filter" else "Save group filter")
                        }
                    }
                }
            }
        }

        // Daily Schedule with Native Material3 TimePicker
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Daily schedule",
                        style = MaterialTheme.typography.titleMedium,
                        color = WristColors.InkPrimary
                    )
                    Text(
                        text = if (showAddNudge) "Close" else "Add",
                        style = MaterialTheme.typography.labelMedium,
                        color = WristColors.Terracotta,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showAddNudge = !showAddNudge }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = "Runs directly on your Pixel, even when your Mac is asleep.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = WristColors.InkSecondary
                )

                if (config.nudges.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(WristColors.Surface)
                    ) {
                        config.nudges.forEachIndexed { idx, nudge ->
                            NudgeItemRow(
                                nudge = nudge,
                                onToggle = { onToggleNudge(nudge.id) },
                                onRemove = { onRemoveNudge(nudge.id) }
                            )
                            if (idx < config.nudges.lastIndex) {
                                HorizontalDivider(
                                    color = WristColors.Hairline,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }
                    }
                }

                if (showAddNudge) {
                    val formattedTime = String.format(Locale.US, "%02d:%02d", pickedHour, pickedMinute)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(WristColors.Surface)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(WristColors.SurfaceElevated)
                                    .clickable { showTimeDialog = true }
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Schedule,
                                    contentDescription = "Pick time",
                                    tint = WristColors.Terracotta,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = formattedTime,
                                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                    color = WristColors.InkPrimary
                                )
                            }
                            OutlinedTextField(
                                value = nudgeTitle,
                                onValueChange = { nudgeTitle = it },
                                label = { Text("Title") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = quietTextFieldColors(),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = nudgeAction,
                            onValueChange = { nudgeAction = it },
                            label = { Text("One-line action") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = quietTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                if (nudgeTitle.isNotBlank()) {
                                    onAddNudge(pickedHour, pickedMinute, nudgeTitle, nudgeAction)
                                    nudgeTitle = ""
                                    nudgeAction = ""
                                    showAddNudge = false
                                }
                            },
                            enabled = nudgeTitle.isNotBlank(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = WristColors.InkPrimary,
                                contentColor = WristColors.Canvas
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Save nudge")
                        }
                    }
                }
            }
        }

        // Connected Companion Apps (1-tap launch or Play Store)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Connected apps",
                    style = MaterialTheme.typography.titleMedium,
                    color = WristColors.InkPrimary
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(WristColors.Surface)
                ) {
                    CompanionAppRow(
                        name = "ntfy",
                        subtitle = "Receives Mac & server prod alerts",
                        installed = isNtfyInstalled,
                        onClick = onOpenNtfy
                    )
                    HorizontalDivider(color = WristColors.Hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    CompanionAppRow(
                        name = "Mi Fitness",
                        subtitle = "Whitelist only WristOp + Incoming Calls",
                        installed = isMiFitnessInstalled,
                        onClick = onOpenMiFitness
                    )
                }
            }
        }

        // Guardrails
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Guardrails",
                    style = MaterialTheme.typography.titleMedium,
                    color = WristColors.InkPrimary
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(WristColors.Surface)
                ) {
                    GuardrailStepperRow(
                        title = "Daily non-critical cap",
                        subtitle = "Critical VIP and prod alerts bypass this",
                        valueLabel = "${config.dailyBudget}",
                        onDecrease = { onBudgetChange(config.dailyBudget - 1) },
                        onIncrease = { onBudgetChange(config.dailyBudget + 1) }
                    )
                    HorizontalDivider(color = WristColors.Hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    GuardrailStepperRow(
                        title = "Source cooldown",
                        subtitle = "Suppresses rapid repeat pings",
                        valueLabel = "${config.dedupeWindowMinutes}m",
                        onDecrease = { onDedupeChange(config.dedupeWindowMinutes - 1) },
                        onIncrease = { onDedupeChange(config.dedupeWindowMinutes + 1) }
                    )
                    HorizontalDivider(color = WristColors.Hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Clear raw ntfy card", style = MaterialTheme.typography.bodyLarge, color = WristColors.InkPrimary)
                            Text(
                                "Dismisses the duplicate ntfy shade notification",
                                style = MaterialTheme.typography.bodyMedium,
                                color = WristColors.InkSecondary
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(
                            checked = config.autoDismissNtfy,
                            onCheckedChange = onAutoDismissNtfyChange,
                            colors = quietSwitchColors()
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun CompanionAppRow(
    name: String,
    subtitle: String,
    installed: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(name, style = MaterialTheme.typography.bodyLarge, color = WristColors.InkPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = WristColors.InkSecondary)
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = if (installed) "Open" else "Install",
            style = MaterialTheme.typography.labelMedium,
            color = if (installed) WristColors.Sage else WristColors.Terracotta
        )
    }
}

@Composable
private fun GroupFilterItemRow(
    rule: GroupFilterRule,
    onEdit: () -> Unit,
    onToggle: () -> Unit,
    onRemove: () -> Unit
) {
    val detail = buildString {
        append(rule.platform.label)
        append(" · ")
        if (rule.keywords.isEmpty()) {
            append("All posts")
        } else {
            append(rule.keywords.joinToString(", "))
        }
        if (rule.excludeTerms.isNotEmpty()) {
            append(" · Excl: ${rule.excludeTerms.joinToString(", ")}")
        }
        append(" · ")
        append(if (rule.tier == AlertTier.CRITICAL) "Critical" else "Budgeted")
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(
                    if (!rule.enabled) WristColors.InkMuted
                    else if (rule.tier == AlertTier.CRITICAL) WristColors.Terracotta
                    else WristColors.Sage
                )
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = rule.groupName,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = if (rule.enabled) WristColors.InkPrimary else WristColors.InkMuted
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodyMedium,
                color = WristColors.InkSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Switch(
            checked = rule.enabled,
            onCheckedChange = { onToggle() },
            colors = quietSwitchColors()
        )
        IconButton(onClick = onRemove) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "Remove group filter",
                tint = WristColors.InkMuted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun VipItemRow(vip: VipRule, onToggle: () -> Unit, onRemove: () -> Unit) {
    val initial = vip.name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(WristColors.SurfaceElevated),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initial,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (vip.enabled) WristColors.InkPrimary else WristColors.InkMuted
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = vip.name,
            style = MaterialTheme.typography.bodyLarge,
            color = if (vip.enabled) WristColors.InkPrimary else WristColors.InkMuted,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = vip.enabled,
            onCheckedChange = { onToggle() },
            colors = quietSwitchColors()
        )
        IconButton(onClick = onRemove) {
            Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = "Remove VIP",
                tint = WristColors.InkMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun NudgeItemRow(nudge: RoutineNudge, onToggle: () -> Unit, onRemove: () -> Unit) {
    val timeLabel = String.format(Locale.US, "%02d:%02d", nudge.hour, nudge.minute)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = timeLabel,
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            color = if (nudge.enabled) WristColors.Terracotta else WristColors.InkMuted,
            modifier = Modifier.width(56.dp)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = nudge.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = if (nudge.enabled) WristColors.InkPrimary else WristColors.InkMuted
            )
            Text(
                text = nudge.action,
                style = MaterialTheme.typography.bodyMedium,
                color = WristColors.InkSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Switch(
            checked = nudge.enabled,
            onCheckedChange = { onToggle() },
            colors = quietSwitchColors()
        )
        IconButton(onClick = onRemove) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "Remove nudge",
                tint = WristColors.InkMuted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun GuardrailStepperRow(
    title: String,
    subtitle: String,
    valueLabel: String,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = WristColors.InkPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = WristColors.InkSecondary)
        }
        Spacer(Modifier.width(12.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CircleStepButton(icon = Icons.Outlined.Remove, contentDesc = "Decrease", onClick = onDecrease)
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                color = WristColors.InkPrimary
            )
            CircleStepButton(icon = Icons.Outlined.Add, contentDesc = "Increase", onClick = onIncrease)
        }
    }
}

@Composable
private fun CircleStepButton(icon: ImageVector, contentDesc: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(WristColors.SurfaceElevated)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDesc, tint = WristColors.InkPrimary, modifier = Modifier.size(16.dp))
    }
}

/* ----------------------------- ACTIVITY TAB ----------------------------- */

@Composable
private fun ActivityTab(
    entries: List<AuditEntry>,
    onClear: () -> Unit
) {
    var filter by remember { mutableStateOf(ActivityFilter.ALL) }
    val filtered = remember(entries, filter) {
        when (filter) {
            ActivityFilter.ALL -> entries
            ActivityFilter.SENT -> entries.filter { it.allowed }
            ActivityFilter.BLOCKED -> entries.filterNot { it.allowed }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActivityFilter.entries.forEach { f ->
                    val selected = f == filter
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (selected) WristColors.InkPrimary else WristColors.Surface)
                            .clickable { filter = f }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = f.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) WristColors.Canvas else WristColors.InkSecondary
                        )
                    }
                }
            }
            if (entries.isNotEmpty()) {
                TextButton(onClick = onClear) {
                    Text("Clear", color = WristColors.InkSecondary)
                }
            }
        }

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 48.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No matching events",
                    style = MaterialTheme.typography.bodyMedium,
                    color = WristColors.InkMuted
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                items(filtered) { entry ->
                    ActivityTimelineRow(entry)
                    HorizontalDivider(color = WristColors.Hairline, thickness = 1.dp)
                }
            }
        }
    }
}

@Composable
private fun ActivityTimelineRow(entry: AuditEntry) {
    val timeStr = remember(entry.timestampMs) {
        SimpleDateFormat("HH:mm", Locale.US).format(Date(entry.timestampMs))
    }
    val dotColor = if (entry.allowed) WristColors.Sage else WristColors.InkMuted

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = entry.title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (entry.allowed) WristColors.InkPrimary else WristColors.InkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = entry.reason,
                style = MaterialTheme.typography.bodyMedium,
                color = WristColors.InkMuted
            )
        }
        Text(
            text = timeStr,
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = WristColors.InkMuted
        )
    }
}

/* ----------------------------- HELPERS ----------------------------- */

private fun modeAccent(mode: WristMode): Color = when (mode) {
    WristMode.NORMAL -> WristColors.Sage
    WristMode.FOCUS -> WristColors.Terracotta
    WristMode.SLEEP -> WristColors.Slate
}

private fun modeDisplayName(mode: WristMode): String = when (mode) {
    WristMode.FOCUS -> "Focus"
    WristMode.NORMAL -> "Normal"
    WristMode.SLEEP -> "Sleep"
}

private fun modeDescription(mode: WristMode): String = when (mode) {
    WristMode.FOCUS -> "Only VIP people and critical server alerts can reach your wrist."
    WristMode.NORMAL -> "Critical alerts plus your budgeted nudges and dev callbacks."
    WristMode.SLEEP -> "Everything is silenced until you switch back."
}

@Composable
private fun quietSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = WristColors.Canvas,
    checkedTrackColor = WristColors.Sage,
    uncheckedThumbColor = WristColors.InkSecondary,
    uncheckedTrackColor = WristColors.SurfaceElevated,
    uncheckedBorderColor = WristColors.Hairline
)

@Composable
private fun quietTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = WristColors.InkSecondary,
    unfocusedBorderColor = WristColors.Hairline,
    focusedTextColor = WristColors.InkPrimary,
    unfocusedTextColor = WristColors.InkPrimary,
    cursorColor = WristColors.Terracotta
)
