package com.rebootedgangaji.en

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import rikka.shizuku.Shizuku
import java.io.DataOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

private const val BASE_PREFS_NAME = "rebooted_gangaji_prefs"
private const val KEY_SETUP_DONE = "setup_done"
private const val KEY_ACTIVATION_MODE = "activation_mode"
private const val KEY_RESOLVED_SU_PATH = "resolved_su_path"
private const val SHIZUKU_PERMISSION_REQUEST_CODE = 1001
private const val GITHUB_RELEASES_API = "https://api.github.com/repos/floquinho0077/rebootedgangaji/releases/latest"
private const val GITHUB_RELEASES_PAGE = "https://github.com/floquinho0077/rebootedgangaji/releases"
private const val KERNELSU_RELEASES_URL = "https://github.com/tiann/KernelSU/releases/"
private const val SHIZUKU_INSTALL_URL = "https://share.google/gkX4WHsVjHGhTfOw8"

enum class ActivationMode(
    val label: String,
    val summary: String,
    val icon: ImageVector
) {
    SHIZUKU(
        label = "Shizuku",
        summary = "Uses Shizuku binder / ADB shell privilege without root",
        icon = Icons.Rounded.Settings
    ),
    ROOT(
        label = "Root",
        summary = "Uses superuser (su) / KernelSU shell access for system power actions",
        icon = Icons.Rounded.Lock
    )
}

enum class PowerActionType(
    val title: String,
    val subtitle: String,
    val confirmMessage: String,
    val shellCommand: String,
    val icon: ImageVector,
    val requiresConfirmation: Boolean = true
) {
    REBOOT(
        title = "Reboot Device",
        subtitle = "Restart the system cleanly after confirmation",
        confirmMessage = "Are you sure you want to reboot the device now? Unsaved data may be lost.",
        shellCommand = "(cmd power reboot || svc power reboot || setprop sys.powerctl reboot || reboot) 2>&1",
        icon = Icons.Rounded.Refresh,
        requiresConfirmation = true
    ),
    RECOVERY_MODE(
        title = "Recovery Mode",
        subtitle = "Reboot into recovery after confirmation",
        confirmMessage = "Are you sure you want to reboot into Recovery Mode now? Unsaved data may be lost.",
        shellCommand = "(setprop sys.powerctl reboot,recovery || cmd power reboot recovery || svc power reboot recovery || reboot recovery) 2>&1",
        icon = Icons.Rounded.Refresh,
        requiresConfirmation = true
    ),
    POWER_OFF(
        title = "Power Off Device",
        subtitle = "Shut down the device completely after confirmation",
        confirmMessage = "Are you sure you want to power off the device now? Unsaved data may be lost.",
        shellCommand = "svc power shutdown || reboot -p",
        icon = Icons.Rounded.Warning,
        requiresConfirmation = true
    ),
    POWER_MENU(
        title = "Power Menu",
        subtitle = "Open the system power dialog immediately",
        confirmMessage = "Open the Android system Power Menu dialog now?",
        shellCommand = "input keyevent --longpress 26 || cmd statusbar expand-settings",
        icon = Icons.Rounded.Menu,
        requiresConfirmation = false
    )
}

data class ShizukuConnectionState(
    val isInstalled: Boolean = false,
    val isBinderAlive: Boolean = false,
    val isPermissionGranted: Boolean = false,
    val uid: Int? = null,
    val detail: String = "Checking Shizuku status..."
)

data class RootAccessState(
    val isGranted: Boolean = false,
    val isInstalled: Boolean = false,
    val hasError: Boolean = false,
    val managerLabel: String = "KernelSU",
    val suPath: String? = null,
    val uid: Int? = null,
    val detail: String = "Checking KernelSU status..."
)

data class AppUpdateInfo(
    val currentVersion: String,
    val latestVersion: String,
    val releaseTitle: String,
    val changelog: String,
    val releaseUrl: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val prefs = getSharedPreferences(BASE_PREFS_NAME, Context.MODE_PRIVATE)
        val initialSetupDone = prefs.getBoolean(KEY_SETUP_DONE, false)
        val initialModeName = prefs.getString(KEY_ACTIVATION_MODE, ActivationMode.SHIZUKU.name)
        val initialMode = runCatching {
            ActivationMode.valueOf(initialModeName ?: ActivationMode.SHIZUKU.name)
        }.getOrDefault(ActivationMode.SHIZUKU)
        val initialSuPath = prefs.getString(KEY_RESOLVED_SU_PATH, null)

        setContent {
            var setupDone by remember { mutableStateOf(initialSetupDone) }
            var activationMode by remember { mutableStateOf(initialMode) }
            var resolvedSuPath by remember { mutableStateOf(initialSuPath) }

            val darkTheme = isSystemInDarkTheme()
            val colorScheme = when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && darkTheme ->
                    dynamicDarkColorScheme(LocalContext.current)
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !darkTheme ->
                    dynamicLightColorScheme(LocalContext.current)
                darkTheme -> darkColorScheme()
                else -> lightColorScheme()
            }

            MaterialTheme(colorScheme = colorScheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AnimatedContent(
                        targetState = setupDone,
                        transitionSpec = {
                            if (targetState) {
                                (slideInHorizontally(animationSpec = tween(300)) { fullWidth -> fullWidth } + fadeIn(tween(220)))
                                    .togetherWith(
                                        slideOutHorizontally(animationSpec = tween(300)) { fullWidth -> -fullWidth } + fadeOut(tween(180))
                                    )
                            } else {
                                (slideInHorizontally(animationSpec = tween(300)) { fullWidth -> -fullWidth } + fadeIn(tween(220)))
                                    .togetherWith(
                                        slideOutHorizontally(animationSpec = tween(300)) { fullWidth -> fullWidth } + fadeOut(tween(180))
                                    )
                            }
                        },
                        label = "setup_to_main_transition"
                    ) { isCompleted ->
                        if (!isCompleted) {
                            SetupScreen(
                                onContinue = {
                                    prefs.edit().putBoolean(KEY_SETUP_DONE, true).apply()
                                    setupDone = true
                                }
                            )
                        } else {
                            MainKitScreen(
                                activationMode = activationMode,
                                resolvedSuPath = resolvedSuPath,
                                onSaveSuPath = { path ->
                                    resolvedSuPath = path
                                    prefs.edit().putString(KEY_RESOLVED_SU_PATH, path).apply()
                                },
                                onSelectActivationMode = { mode ->
                                    activationMode = mode
                                    prefs.edit().putString(KEY_ACTIVATION_MODE, mode.name).apply()
                                },
                                onResetSetup = {
                                    prefs.edit().putBoolean(KEY_SETUP_DONE, false).apply()
                                    setupDone = false
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SetupScreen(
    onContinue: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .padding(24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 84.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "Setup",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Base initialization screen for com.rebootedgangaji.en before entering the main power kit.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(24.dp))

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Ready to continue",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Tap the arrow button to open the main screen.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = onContinue,
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(60.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = "Continue",
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

@Composable
fun MainKitScreen(
    activationMode: ActivationMode,
    resolvedSuPath: String?,
    onSaveSuPath: (String?) -> Unit,
    onSelectActivationMode: (ActivationMode) -> Unit,
    onResetSetup: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentAppVersion = remember { getInstalledVersionName(context) }

    var shizukuState by remember { mutableStateOf(probeShizukuState(context)) }
    var rootState by remember {
        mutableStateOf(
            RootAccessState(
                isGranted = false,
                isInstalled = false,
                hasError = false,
                managerLabel = "KernelSU",
                suPath = resolvedSuPath,
                detail = if (activationMode == ActivationMode.ROOT) {
                    "Checking KernelSU superuser access..."
                } else {
                    "Shizuku mode active. Switch to Root to verify KernelSU superuser."
                }
            )
        )
    }
    var pendingPowerAction by remember { mutableStateOf<PowerActionType?>(null) }
    var lastFailedPowerAction by remember { mutableStateOf<PowerActionType?>(null) }
    var lastStatusMessage by remember { mutableStateOf("Ready") }
    var showSuMissingFixLink by remember { mutableStateOf(false) }
    var showKernelSuInstallDialog by remember { mutableStateOf(false) }
    var showShizukuInstallDialog by remember { mutableStateOf(false) }
    var isAccordionExpanded by remember { mutableStateOf(false) }
    var availableUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var showUpdateBottomSheet by remember { mutableStateOf(false) }

    fun refreshShizuku(): ShizukuConnectionState {
        val current = probeShizukuState(context)
        shizukuState = current
        return current
    }

    suspend fun refreshRootAccess(preferredSuPath: String? = resolvedSuPath): RootAccessState {
        val checked = probeRootAndKernelSuState(context, preferredSuPath)
        rootState = checked
        if (checked.suPath != null && checked.suPath != resolvedSuPath) {
            onSaveSuPath(checked.suPath)
        }
        return checked
    }

    fun dispatchPowerAction(action: PowerActionType) {
        if (activationMode == ActivationMode.SHIZUKU) {
            val latestShizuku = refreshShizuku()
            if (!latestShizuku.isBinderAlive || !latestShizuku.isPermissionGranted) {
                showSuMissingFixLink = false
                lastStatusMessage = "Blocked: Shizuku is not connected or authorized."
                return
            }
        }

        showSuMissingFixLink = false
        lastStatusMessage = "Executing ${action.title} via ${activationMode.label}..."
        scope.launch {
            val result = executePowerCommand(
                context = context,
                mode = activationMode,
                command = action.shellCommand,
                customSuPath = resolvedSuPath
            )
            lastStatusMessage = result
            if (activationMode == ActivationMode.ROOT) {
                refreshRootAccess(resolvedSuPath)
            }
            if (result.contains("Cannot run program \"su\": error=2, No such file or directory") ||
                result.contains("No such file or directory")
            ) {
                lastFailedPowerAction = action
                showSuMissingFixLink = true
            } else {
                showSuMissingFixLink = false
            }
        }
    }

    LaunchedEffect(currentAppVersion) {
        val update = checkGitHubUpdateIfNewer(currentAppVersion)
        if (update != null) {
            availableUpdate = update
        }
    }

    LaunchedEffect(activationMode, resolvedSuPath) {
        if (activationMode == ActivationMode.ROOT) {
            val checked = refreshRootAccess(resolvedSuPath)
            lastStatusMessage = if (checked.isGranted) {
                "${checked.managerLabel} superuser granted (UID ${checked.uid ?: 0})."
            } else {
                checked.detail
            }
        } else {
            refreshShizuku()
        }
    }

    DisposableEffect(Unit) {
        val binderReceivedListener = Shizuku.OnBinderReceivedListener {
            shizukuState = probeShizukuState(context)
        }
        val binderDeadListener = Shizuku.OnBinderDeadListener {
            shizukuState = probeShizukuState(context).copy(
                isBinderAlive = false,
                isPermissionGranted = false,
                uid = null,
                detail = if (isShizukuInstalled(context)) {
                    "Shizuku service binder disconnected."
                } else {
                    "Shizuku is not installed. Tap this card to install."
                }
            )
        }
        val permissionResultListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == SHIZUKU_PERMISSION_REQUEST_CODE) {
                val updated = probeShizukuState(context)
                shizukuState = updated
                lastStatusMessage = if (grantResult == PackageManager.PERMISSION_GRANTED) {
                    "Shizuku permission granted."
                } else {
                    "Shizuku permission denied."
                }
            }
        }

        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
        Shizuku.addRequestPermissionResultListener(permissionResultListener)

        onDispose {
            Shizuku.removeBinderReceivedListener(binderReceivedListener)
            Shizuku.removeBinderDeadListener(binderDeadListener)
            Shizuku.removeRequestPermissionResultListener(permissionResultListener)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 20.dp,
            bottom = 32.dp
        ),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Text(
                text = "Main Activity Kit",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ProviderStatusCard(
                    activationMode = activationMode,
                    shizukuState = shizukuState,
                    rootState = rootState,
                    currentAppVersion = currentAppVersion,
                onCardClick = {
                    if (activationMode == ActivationMode.ROOT) {
                        if (!rootState.isGranted) {
                            if (!rootState.isInstalled) {
                                showKernelSuInstallDialog = true
                            } else {
                                scope.launch {
                                    lastStatusMessage = "Restarting ${rootState.managerLabel} status check..."
                                    val restarted = refreshRootAccess(resolvedSuPath)
                                    lastStatusMessage = restarted.detail
                                }
                            }
                        }
                    } else {
                        val latest = refreshShizuku()
                        if (!latest.isInstalled) {
                            showShizukuInstallDialog = true
                        }
                    }
                },
                onRestartKernelSuStatus = {
                    scope.launch {
                        lastStatusMessage = "Restarting ${rootState.managerLabel} status check..."
                        val restarted = refreshRootAccess(resolvedSuPath)
                        lastStatusMessage = restarted.detail
                    }
                },
                onRefresh = {
                    if (activationMode == ActivationMode.ROOT) {
                        scope.launch {
                            val checked = refreshRootAccess(resolvedSuPath)
                            lastStatusMessage = checked.detail
                        }
                    } else {
                        val refreshed = refreshShizuku()
                        lastStatusMessage = refreshed.detail
                    }
                    scope.launch {
                        val update = checkGitHubUpdateIfNewer(currentAppVersion)
                        if (update != null) {
                            availableUpdate = update
                        }
                    }
                },
                onRequestPermission = {
                    if (activationMode == ActivationMode.ROOT) {
                        if (!rootState.isInstalled) {
                            showKernelSuInstallDialog = true
                        } else {
                            scope.launch {
                                lastStatusMessage = "Checking ${rootState.managerLabel} superuser access..."
                                val checked = refreshRootAccess(resolvedSuPath)
                                lastStatusMessage = checked.detail
                                if (!checked.isGranted && checked.suPath == null) {
                                    showSuMissingFixLink = true
                                }
                            }
                        }
                    } else {
                        val refreshed = refreshShizuku()
                        if (!refreshed.isInstalled) {
                            showShizukuInstallDialog = true
                        } else if (!refreshed.isBinderAlive) {
                            lastStatusMessage = "Shizuku service binder is not running."
                        } else if (!refreshed.isPermissionGranted) {
                            runCatching {
                                Shizuku.requestPermission(SHIZUKU_PERMISSION_REQUEST_CODE)
                            }.onFailure {
                                lastStatusMessage = "Failed to request Shizuku permission: ${it.message}"
                            }
                        } else {
                            lastStatusMessage = "Shizuku permission is already granted."
                        }
                    }
                }
            )

                availableUpdate?.let { update ->
                    UpdateSummaryCard(
                        updateInfo = update,
                        onClick = { showUpdateBottomSheet = true }
                    )
                }
            }
        }

        item {
            SectionHeader(title = "Power")
            Spacer(modifier = Modifier.height(8.dp))
            val visiblePowerActions = remember(activationMode) {
                PowerActionType.entries.filter { action ->
                    !(activationMode == ActivationMode.SHIZUKU && action == PowerActionType.RECOVERY_MODE)
                }
            }

            PowerActionsCard(
                actions = visiblePowerActions,
                lastStatusMessage = lastStatusMessage,
                showSuFixLink = showSuMissingFixLink,
                onClickSuFix = {
                    scope.launch {
                        val fixOutcome = repairRootOrSwitchToShizuku(
                            context = context,
                            currentSuPath = resolvedSuPath,
                            shizukuState = refreshShizuku(),
                            onSaveSuPath = onSaveSuPath,
                            onSelectActivationMode = onSelectActivationMode,
                            onRootChecked = { rootState = it }
                        )
                        showSuMissingFixLink = false
                        lastStatusMessage = fixOutcome.message
                        if (fixOutcome.fixed) {
                            lastFailedPowerAction?.let { retryAction ->
                                if (retryAction.requiresConfirmation) {
                                    pendingPowerAction = retryAction
                                } else {
                                    dispatchPowerAction(retryAction)
                                }
                            }
                        }
                    }
                },
                onRequestAction = { action ->
                    if (activationMode == ActivationMode.SHIZUKU) {
                        val refreshed = refreshShizuku()
                        if (!refreshed.isBinderAlive) {
                            showSuMissingFixLink = false
                            lastStatusMessage = "Shizuku is not connected. Connect Shizuku or switch mode in Settings."
                            return@PowerActionsCard
                        }
                        if (!refreshed.isPermissionGranted) {
                            showSuMissingFixLink = false
                            lastStatusMessage = "Shizuku binder is active, but permission is not granted."
                            return@PowerActionsCard
                        }
                    }
                    if (action.requiresConfirmation) {
                        pendingPowerAction = action
                    } else {
                        dispatchPowerAction(action)
                    }
                }
            )
        }

        item {
            SectionHeader(title = "Settings")
            Spacer(modifier = Modifier.height(8.dp))
            ActivationModeAccordionCard(
                selectedMode = activationMode,
                expanded = isAccordionExpanded,
                onToggleExpanded = { isAccordionExpanded = !isAccordionExpanded },
                onSelectMode = { mode ->
                    onSelectActivationMode(mode)
                    showSuMissingFixLink = false
                    if (mode == ActivationMode.ROOT) {
                        lastStatusMessage = "Checking KernelSU superuser access..."
                        scope.launch {
                            val checked = refreshRootAccess(resolvedSuPath)
                            lastStatusMessage = "Activation mode set to ${mode.label} (${checked.detail})"
                            if (!checked.isGranted && checked.suPath == null) {
                                showSuMissingFixLink = true
                            }
                        }
                    } else {
                        val refreshed = refreshShizuku()
                        lastStatusMessage = "Activation mode set to ${mode.label} (${refreshed.detail})"
                    }
                },
                onReopenSetup = onResetSetup
            )
        }
    }

    if (showKernelSuInstallDialog) {
        InstallKernelSuDialog(
            onDismiss = { showKernelSuInstallDialog = false },
            onInstall = {
                showKernelSuInstallDialog = false
                openExternalUrl(context, KERNELSU_RELEASES_URL)
            }
        )
    }

    if (showShizukuInstallDialog) {
        InstallShizukuDialog(
            onDismiss = { showShizukuInstallDialog = false },
            onInstall = {
                showShizukuInstallDialog = false
                openExternalUrl(context, SHIZUKU_INSTALL_URL)
            }
        )
    }

    pendingPowerAction?.let { action ->
        ConfirmPowerActionDialog(
            action = action,
            activationMode = activationMode,
            shizukuState = shizukuState,
            rootState = rootState,
            onDismiss = { pendingPowerAction = null },
            onConfirm = {
                pendingPowerAction = null
                dispatchPowerAction(action)
            }
        )
    }

    val currentUpdate = availableUpdate
    AnimatedVisibility(
        visible = showUpdateBottomSheet && currentUpdate != null,
        enter = fadeIn(tween(200)),
        exit = fadeOut(tween(180))
    ) {
        currentUpdate?.let { info ->
            UpdateLowerHalfSheet(
                updateInfo = info,
                onDismissOutside = { showUpdateBottomSheet = false },
                onUpdateClick = {
                    showUpdateBottomSheet = false
                    openExternalUrl(context, info.releaseUrl)
                },
                onCloseClick = {
                    showUpdateBottomSheet = false
                }
            )
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 6.dp)
    )
}

@Composable
fun ProviderStatusCard(
    activationMode: ActivationMode,
    shizukuState: ShizukuConnectionState,
    rootState: RootAccessState,
    currentAppVersion: String,
    onCardClick: () -> Unit,
    onRestartKernelSuStatus: () -> Unit,
    onRefresh: () -> Unit,
    onRequestPermission: () -> Unit
) {
    val isRootMode = activationMode == ActivationMode.ROOT
    val isConnected = if (isRootMode) {
        rootState.isGranted
    } else {
        shizukuState.isBinderAlive && shizukuState.isPermissionGranted
    }

    // When superuser is already granted in Root mode, the card has no click action at all.
    // In Shizuku mode, card is clickable when Shizuku is not installed (or not connected).
    val isCardClickable = if (isRootMode) {
        !rootState.isGranted
    } else {
        !shizukuState.isInstalled
    }

    val cardTitle = if (isRootMode) {
        "${rootState.managerLabel} Status"
    } else {
        "Shizuku Status"
    }

    val statusText = if (isRootMode) {
        when {
            rootState.isGranted -> "Superuser Granted (${rootState.managerLabel})"
            !rootState.isInstalled -> "KernelSU Not Installed (Tap to Install)"
            rootState.hasError -> "KernelSU Error (Tap to Restart)"
            else -> "Superuser Not Granted (${rootState.managerLabel})"
        }
    } else {
        when {
            isConnected -> "Connected & Ready"
            !shizukuState.isInstalled -> "Shizuku Not Installed (Tap to Install)"
            else -> "Not Connected"
        }
    }

    val detailText = if (isRootMode) {
        rootState.detail
    } else {
        shizukuState.detail
    }

    val showGrantButton = if (isRootMode) {
        !rootState.isGranted
    } else {
        shizukuState.isBinderAlive && !shizukuState.isPermissionGranted
    }

    val grantButtonLabel = if (isRootMode) {
        if (!rootState.isInstalled) "Install KernelSU" else "Check ${rootState.managerLabel} Superuser"
    } else {
        "Grant Shizuku Permission"
    }

    val accentBg by animateColorAsState(
        targetValue = if (isConnected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.errorContainer
        },
        animationSpec = tween(220),
        label = "provider_badge_bg"
    )
    val accentFg by animateColorAsState(
        targetValue = if (isConnected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onErrorContainer
        },
        animationSpec = tween(220),
        label = "provider_badge_fg"
    )

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isCardClickable) {
                    Modifier.clickable(onClick = onCardClick)
                } else {
                    Modifier
                }
            )
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(accentBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isConnected) Icons.Rounded.Check else Icons.Rounded.Warning,
                        contentDescription = null,
                        tint = accentFg,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = cardTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = if (isConnected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        }
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = "v$currentAppVersion",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                FilledTonalIconButton(onClick = onRefresh) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh status"
                    )
                }
            }

            Text(
                text = detailText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (isRootMode && rootState.hasError) {
                FilledTonalButton(
                    onClick = onRestartKernelSuStatus,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Restart ${rootState.managerLabel} Status")
                }
            }

            if (showGrantButton) {
                Button(
                    onClick = onRequestPermission,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(grantButtonLabel)
                }
            }


        }
    }
}

@Composable
fun InstallKernelSuDialog(
    onDismiss: () -> Unit,
    onInstall: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Install KernelSU",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = "KernelSU was not detected on this device. Install it from the official GitHub releases page?",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            Button(
                onClick = onInstall,
                shape = RoundedCornerShape(100.dp)
            ) {
                Text("Install", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun InstallShizukuDialog(
    onDismiss: () -> Unit,
    onInstall: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Install Shizuku",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = "Shizuku is not installed on this device. Would you like to open the install page now?",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            Button(
                onClick = onInstall,
                shape = RoundedCornerShape(100.dp)
            ) {
                Text("Install", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun PowerActionsCard(
    actions: List<PowerActionType> = PowerActionType.entries,
    lastStatusMessage: String,
    showSuFixLink: Boolean,
    onClickSuFix: () -> Unit,
    onRequestAction: (PowerActionType) -> Unit
) {
    val dividerColor = MaterialTheme.colorScheme.background

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            actions.forEachIndexed { index, action ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onRequestAction(action) }
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = action.icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = action.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = action.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (index < actions.lastIndex) {
                    HorizontalDivider(
                        thickness = 2.dp,
                        color = dividerColor
                    )
                }
            }

            HorizontalDivider(thickness = 2.dp, color = dividerColor)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = lastStatusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (showSuFixLink) {
                    Text(
                        text = "Click here to fix!",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        textDecoration = TextDecoration.Underline,
                        modifier = Modifier
                            .padding(start = 28.dp)
                            .clickable(onClick = onClickSuFix)
                    )
                }
            }
        }
    }
}

@Composable
fun ActivationModeAccordionCard(
    selectedMode: ActivationMode,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onSelectMode: (ActivationMode) -> Unit,
    onReopenSetup: () -> Unit
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "accordion_chevron_rotation"
    )

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpanded)
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Activation Mode",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Active: ${selectedMode.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = "Toggle activation modes",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.rotate(chevronRotation)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) + fadeIn(tween(180)),
                exit = shrinkVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) + fadeOut(tween(140))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ActivationMode.entries.forEach { mode ->
                        val isSelected = mode == selectedMode
                        val itemBg by animateColorAsState(
                            targetValue = if (isSelected) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            animationSpec = tween(200),
                            label = "mode_option_bg"
                        )
                        val borderColor by animateColorAsState(
                            targetValue = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                Color.Transparent
                            },
                            animationSpec = tween(200),
                            label = "mode_option_border"
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(itemBg)
                                .border(
                                    width = 1.5.dp,
                                    color = borderColor,
                                    shape = RoundedCornerShape(20.dp)
                                )
                                .clickable { onSelectMode(mode) }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = mode.icon,
                                contentDescription = null,
                                tint = if (isSelected) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                Text(
                                    text = mode.summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }

                            RadioButton(
                                selected = isSelected,
                                onClick = { onSelectMode(mode) }
                            )
                        }
                    }

                    TextButton(
                        onClick = onReopenSetup,
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Show Setup")
                    }
                }
            }
        }
    }
}

@Composable
fun ConfirmPowerActionDialog(
    action: PowerActionType,
    activationMode: ActivationMode,
    shizukuState: ShizukuConnectionState,
    rootState: RootAccessState,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val providerSummary = if (activationMode == ActivationMode.ROOT) {
        if (rootState.isGranted) "${rootState.managerLabel} Granted" else "${rootState.managerLabel} Not Granted"
    } else {
        if (shizukuState.isBinderAlive && shizukuState.isPermissionGranted) "Connected" else "Not connected"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = {
            Icon(
                imageVector = action.icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = {
            Text(
                text = action.title,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = action.confirmMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Mode: ${activationMode.label} • Status: $providerSummary",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) {
                Text("Confirm", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun UpdateSummaryCard(
    updateInfo: AppUpdateInfo,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = updateInfo.releaseTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
                Text(
                    text = "v${updateInfo.currentVersion} -> v${updateInfo.latestVersion} • Tap to view changelog",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer
            )
        }
    }
}

@Composable
fun UpdateLowerHalfSheet(
    updateInfo: AppUpdateInfo,
    onDismissOutside: () -> Unit,
    onUpdateClick: () -> Unit,
    onCloseClick: () -> Unit
) {
    val changelogScrollState = rememberScrollState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(onClick = onDismissOutside)
    ) {
        Surface(
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxSize(0.55f)
                .clickable(enabled = false, onClick = {})
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(40.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
                )

                Text(
                    text = updateInfo.releaseTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = "Version v${updateInfo.currentVersion} -> v${updateInfo.latestVersion}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                Text(
                    text = "Changelog (drag to scroll)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(changelogScrollState)
                            .padding(14.dp)
                    ) {
                        Text(
                            text = updateInfo.changelog,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = onUpdateClick,
                        shape = RoundedCornerShape(100.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Build,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Update", fontWeight = FontWeight.Bold)
                    }

                    FilledTonalButton(
                        onClick = onCloseClick,
                        shape = RoundedCornerShape(100.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Close", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

private data class RootFixOutcome(
    val fixed: Boolean,
    val message: String
)

private fun isKernelSuEnvironment(suPath: String?): Boolean {
    if (suPath?.contains("ksu", ignoreCase = true) == true) return true
    if (File("/data/adb/ksu").exists() || File("/data/adb/ksud").exists()) return true
    return runCatching {
        val process = ProcessBuilder("sh", "-c", "[ -d /data/adb/ksu ] || [ -f /data/adb/ksud ] || uname -r | grep -qi ksu")
            .redirectErrorStream(true)
            .start()
        process.waitFor(2, TimeUnit.SECONDS) && process.exitValue() == 0
    }.getOrDefault(false)
}

private suspend fun probeRootAndKernelSuState(
    context: Context,
    preferredSuPath: String?
): RootAccessState = withContext(Dispatchers.IO) {
    val candidates = buildList {
        preferredSuPath?.takeIf { it.isNotBlank() }?.let { add(it) }
        add("/data/adb/ksu/bin/su")
        add("/system/xbin/su")
        add("/system/bin/su")
        add("/sbin/su")
        add("/su/bin/su")
        add("/magisk/.core/bin/su")
        add("/data/adb/ap/bin/su")
        System.getenv("PATH")
            ?.split(":")
            ?.filter { it.isNotBlank() }
            ?.forEach { dir -> add("$dir/su") }
    }.distinct()

    val isKsuEnv = isKernelSuEnvironment(preferredSuPath)
    val suManagerInstalled = isPackageInstalled(context, "me.weishu.kernelsu") ||
        isPackageInstalled(context, "com.rifsxd.ksunext")

    val executableSu = candidates.firstOrNull { path ->
        val file = File(path)
        file.exists() && file.canExecute()
    }

    val isInstalled = isKsuEnv || suManagerInstalled || executableSu != null

    if (!isInstalled) {
        return@withContext RootAccessState(
            isGranted = false,
            isInstalled = false,
            hasError = false,
            managerLabel = "KernelSU",
            suPath = null,
            uid = null,
            detail = "KernelSU is not installed. Tap this card to install from GitHub."
        )
    }

    if (executableSu == null) {
        return@withContext RootAccessState(
            isGranted = false,
            isInstalled = true,
            hasError = true,
            managerLabel = "KernelSU",
            suPath = null,
            uid = null,
            detail = "KernelSU detected, but no executable su binary was found."
        )
    }

    return@withContext try {
        val process = ProcessBuilder(executableSu, "-c", "id -u")
            .redirectErrorStream(true)
            .start()
        val output = process.inputStream.bufferedReader().use { it.readText().trim() }
        val finished = process.waitFor(5, TimeUnit.SECONDS)

        if (!finished) {
            process.destroyForcibly()
            return@withContext RootAccessState(
                isGranted = false,
                isInstalled = true,
                hasError = true,
                managerLabel = "KernelSU",
                suPath = executableSu,
                uid = null,
                detail = "Timed out waiting for KernelSU superuser prompt."
            )
        }

        val uid = output.lines().lastOrNull()?.trim()?.toIntOrNull()
        if (process.exitValue() == 0 && uid == 0) {
            RootAccessState(
                isGranted = true,
                isInstalled = true,
                hasError = false,
                managerLabel = "KernelSU",
                suPath = executableSu,
                uid = 0,
                detail = "KernelSU superuser granted (UID 0 via $executableSu)."
            )
        } else {
            val reason = output.takeIf { it.isNotBlank() } ?: "exit code ${process.exitValue()}"
            RootAccessState(
                isGranted = false,
                isInstalled = true,
                hasError = true,
                managerLabel = "KernelSU",
                suPath = executableSu,
                uid = uid,
                detail = "KernelSU superuser error/denied ($reason)."
            )
        }
    } catch (e: Exception) {
        RootAccessState(
            isGranted = false,
            isInstalled = true,
            hasError = true,
            managerLabel = "KernelSU",
            suPath = executableSu,
            uid = null,
            detail = "Failed to verify KernelSU superuser: ${e.message ?: "unknown error"}"
        )
    }
}

private fun isShizukuInstalled(context: Context): Boolean {
    return isPackageInstalled(context, "moe.shizuku.privileged.api")
}

private fun isPackageInstalled(context: Context, packageName: String): Boolean {
    return runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                packageName,
                PackageManager.PackageInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(packageName, 0)
        }
        true
    }.getOrDefault(false)
}

private suspend fun repairRootOrSwitchToShizuku(
    context: Context,
    currentSuPath: String?,
    shizukuState: ShizukuConnectionState,
    onSaveSuPath: (String?) -> Unit,
    onSelectActivationMode: (ActivationMode) -> Unit,
    onRootChecked: (RootAccessState) -> Unit
): RootFixOutcome = withContext(Dispatchers.IO) {
    val rootCheck = probeRootAndKernelSuState(context, currentSuPath)
    withContext(Dispatchers.Main) {
        onRootChecked(rootCheck)
    }

    if (rootCheck.suPath != null) {
        onSaveSuPath(rootCheck.suPath)
        if (rootCheck.isGranted) {
            return@withContext RootFixOutcome(
                fixed = true,
                message = "Fixed: ${rootCheck.managerLabel} superuser verified at ${rootCheck.suPath}. Confirm action to run."
            )
        }
        return@withContext RootFixOutcome(
            fixed = false,
            message = "Located ${rootCheck.suPath}, but ${rootCheck.managerLabel} superuser was not granted."
        )
    }

    if (shizukuState.isBinderAlive && shizukuState.isPermissionGranted) {
        onSaveSuPath(null)
        withContext(Dispatchers.Main) {
            onSelectActivationMode(ActivationMode.SHIZUKU)
        }
        return@withContext RootFixOutcome(
            fixed = true,
            message = "Fixed: device has no su binary, switched activation mode to connected Shizuku."
        )
    }

    RootFixOutcome(
        fixed = false,
        message = "No su binary found on device. Connect Shizuku in the top card or root the device."
    )
}

private fun getInstalledVersionName(context: Context): String {
    return runCatching {
        val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0)
        }
        pkgInfo.versionName?.trim()?.removePrefix("v")?.removePrefix("V") ?: "1.0"
    }.getOrDefault("1.0")
}

private suspend fun checkGitHubUpdateIfNewer(currentVersion: String): AppUpdateInfo? =
    withContext(Dispatchers.IO) {
        runCatching {
            val releasesListUrl = "https://api.github.com/repos/floquinho0077/rebootedgangaji/releases"
            val connection = (URL(releasesListUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 5000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "com.rebootedgangaji.en")
            }

            try {
                if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                    return@runCatching null
                }

                val body = connection.inputStream.bufferedReader().use { it.readText() }
                val array = org.json.JSONArray(body)
                var bestUpdate: AppUpdateInfo? = null

                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    if (item.optBoolean("draft", false)) continue

                    val tagName = item.optString("tag_name", "").trim()
                    val cleanedVersion = tagName.removePrefix("v").removePrefix("V").trim()
                    if (cleanedVersion.isBlank()) continue

                    if (compareSemanticVersions(cleanedVersion, currentVersion) > 0) {
                        val candidateBetter = bestUpdate == null ||
                            compareSemanticVersions(cleanedVersion, bestUpdate!!.latestVersion) > 0
                        if (candidateBetter) {
                            val releaseName = item.optString("name", "").trim()
                                .ifBlank { "Release v$cleanedVersion" }
                            val changelogText = item.optString("body", "").trim()
                                .ifBlank { "No changelog provided for this release." }
                            val htmlUrl = item.optString("html_url", GITHUB_RELEASES_PAGE)
                                .ifBlank { GITHUB_RELEASES_PAGE }

                            bestUpdate = AppUpdateInfo(
                                currentVersion = currentVersion,
                                latestVersion = cleanedVersion,
                                releaseTitle = releaseName,
                                changelog = changelogText,
                                releaseUrl = htmlUrl
                            )
                        }
                    }
                }

                bestUpdate
            } finally {
                connection.disconnect()
            }
        }.getOrNull()
    }

private fun compareSemanticVersions(remote: String, current: String): Int {
    val remoteParts = remote.split(".", "-", "_").mapNotNull { it.toIntOrNull() }
    val currentParts = current.split(".", "-", "_").mapNotNull { it.toIntOrNull() }
    val maxLen = maxOf(remoteParts.size, currentParts.size)
    if (maxLen == 0) return 0

    for (i in 0 until maxLen) {
        val r = remoteParts.getOrElse(i) { 0 }
        val c = currentParts.getOrElse(i) { 0 }
        if (r != c) return r.compareTo(c)
    }
    return 0
}

private fun openExternalUrl(context: Context, url: String) {
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}

private fun probeShizukuState(context: Context): ShizukuConnectionState {
    val installed = isShizukuInstalled(context)
    return try {
        val binderAlive = Shizuku.pingBinder()
        if (!binderAlive) {
            return ShizukuConnectionState(
                isInstalled = installed,
                isBinderAlive = false,
                isPermissionGranted = false,
                uid = null,
                detail = if (installed) {
                    "Shizuku service binder is not running."
                } else {
                    "Shizuku is not installed. Tap this card to install."
                }
            )
        }

        val granted = if (Shizuku.isPreV11()) {
            true
        } else {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }

        val uid = runCatching { Shizuku.getUid() }.getOrNull()
        val privilegeLabel = when (uid) {
            0 -> "root (UID 0)"
            2000 -> "shell/ADB (UID 2000)"
            null -> "unknown UID"
            else -> "UID $uid"
        }

        ShizukuConnectionState(
            isInstalled = true,
            isBinderAlive = true,
            isPermissionGranted = granted,
            uid = uid,
            detail = if (granted) {
                "Connected via $privilegeLabel, permission granted."
            } else {
                "Binder active ($privilegeLabel), permission not granted."
            }
        )
    } catch (e: IllegalStateException) {
        ShizukuConnectionState(
            isInstalled = installed,
            isBinderAlive = false,
            isPermissionGranted = false,
            uid = null,
            detail = if (installed) {
                "Shizuku not initialized yet: ${e.message ?: "binder unavailable"}"
            } else {
                "Shizuku is not installed. Tap this card to install."
            }
        )
    } catch (e: Exception) {
        ShizukuConnectionState(
            isInstalled = installed,
            isBinderAlive = false,
            isPermissionGranted = false,
            uid = null,
            detail = "Shizuku check failed: ${e.message ?: "unknown error"}"
        )
    }
}

private suspend fun executePowerCommand(
    context: Context,
    mode: ActivationMode,
    command: String,
    customSuPath: String? = null
): String = withContext(Dispatchers.IO) {
    when (mode) {
        ActivationMode.ROOT -> {
            runRootShell(command, customSuPath)
        }
        ActivationMode.SHIZUKU -> {
            runShizukuUserServiceCommand(context, command)
        }
    }
}

private suspend fun runShizukuUserServiceCommand(
    context: Context,
    command: String
): String {
    if (!Shizuku.pingBinder()) {
        return "Shizuku service binder is not running."
    }
    if (!Shizuku.isPreV11() && Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
        return "Shizuku permission is not granted."
    }

    val args = Shizuku.UserServiceArgs(
        ComponentName(context.packageName, PowerUserService::class.java.name)
    )
        .daemon(false)
        .processNameSuffix("power_service")
        .debuggable(false)
        .version(1)

    val result = withTimeoutOrNull(8000L) {
        suspendCancellableCoroutine { continuation ->
            var connectionRef: ServiceConnection? = null
            val connection = object : ServiceConnection {
                override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                    val service = IPowerUserService.asInterface(binder)
                    val output = try {
                        service?.runShellCommand(command)
                            ?: "Shizuku UserService returned null binder."
                    } catch (e: Exception) {
                        "Shizuku remote call failed: ${e.message ?: "unknown error"}"
                    } finally {
                        runCatching { service?.destroy() }
                        connectionRef?.let { conn ->
                            runCatching { Shizuku.unbindUserService(args, conn, true) }
                        }
                    }

                    if (continuation.isActive) {
                        continuation.resume(output)
                    }
                }

                override fun onServiceDisconnected(name: ComponentName?) {
                    if (continuation.isActive) {
                        continuation.resume("Shizuku UserService disconnected unexpectedly.")
                    }
                }
            }
            connectionRef = connection

            continuation.invokeOnCancellation {
                runCatching { Shizuku.unbindUserService(args, connection, true) }
            }

            try {
                Shizuku.bindUserService(args, connection)
            } catch (e: Exception) {
                if (continuation.isActive) {
                    continuation.resume("Failed to bind Shizuku UserService: ${e.message ?: "unknown error"}")
                }
            }
        }
    }

    return result ?: "Timed out waiting for Shizuku UserService."
}

private fun runRootShell(command: String, customSuPath: String? = null): String {
    return try {
        val suBinary = customSuPath?.takeIf { File(it).canExecute() } ?: "su"
        val process = Runtime.getRuntime().exec(suBinary)
        DataOutputStream(process.outputStream).use { output ->
            output.writeBytes("$command\n")
            output.writeBytes("exit\n")
            output.flush()
        }
        val exitCode = process.waitFor()
        if (exitCode == 0) {
            "Command dispatched via Root ($suBinary)."
        } else {
            "Root command exited with code $exitCode."
        }
    } catch (e: Exception) {
        "Root execution failed: ${e.message ?: "su binary unavailable"}"
    }
}
