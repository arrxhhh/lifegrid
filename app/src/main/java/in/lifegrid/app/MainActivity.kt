package `in`.lifegrid.app

import android.Manifest
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Notify.ensureChannels(this)
        val store = Store(this)
        Notify.rescheduleAll(this)
        setContent { LifeGridApp(store, this) }
    }
}

@Composable
fun LifeGridApp(store: Store, activity: ComponentActivity) {
    val systemDark = isSystemInDarkTheme()
    val version = store.version
    val pal = remember(version, systemDark) { paletteFor(store.data.settings, systemDark) }
    var showSplash by remember { mutableStateOf(true) }
    var unlocked by remember { mutableStateOf(store.data.settings.pinHash.isEmpty()) }
    var tab by remember { mutableStateOf("Home") }
    var stack by remember { mutableStateOf(listOf<Route>()) }
    val context = LocalContext.current

    LaunchedEffect(Unit) { delay(1400); showSplash = false }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(store.data.settings.onboarded) {
        if (store.data.settings.onboarded && Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val nav = remember {
        Nav(
            go = { route -> stack = stack + route },
            back = { if (stack.isNotEmpty()) stack = stack.dropLast(1) },
            tab = { t -> tab = t; stack = emptyList() },
            toast = { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() }
        )
    }

    BackHandler(enabled = stack.isNotEmpty()) { stack = stack.dropLast(1) }

    CompositionLocalProvider(LocalPal provides pal) {
        MaterialTheme(colorScheme = if (pal.dark) darkColorScheme(
            primary = pal.accent, background = pal.bg, surface = pal.cardStrong, onSurface = pal.text
        ) else lightColorScheme(
            primary = pal.accent, background = pal.bg, surface = pal.cardStrong, onSurface = pal.text
        )) {
            AppBackground {
                when {
                    showSplash -> SplashScreen()
                    !store.data.settings.onboarded -> OnboardingScreen(store, nav) { unlocked = true }
                    !unlocked && store.data.settings.pinHash.isNotEmpty() ->
                        LockScreen(store, activity) { unlocked = true }
                    else -> {
                        val route = stack.lastOrNull()
                        Box(Modifier.fillMaxSize()) {
                            Column(Modifier.fillMaxSize().statusBarsPadding()
                                .padding(horizontal = 16.dp)
                                .padding(bottom = if (route == null) 104.dp else 24.dp)) {
                                if (route == null) {
                                    when (tab) {
                                        "Home" -> HomeScreen(store, nav)
                                        "Plan" -> PlanTab(store, nav)
                                        "Focus" -> FocusScreen(store, nav)
                                        "Spaces" -> SpacesTab(store, nav)
                                        else -> ProfileScreen(store, nav)
                                    }
                                } else {
                                    RouteScreen(store, nav, route)
                                }
                            }
                            if (route == null) {
                                FloatingDock(tab, pal, Modifier.align(Alignment.BottomCenter)
                                    .navigationBarsPadding().padding(bottom = 14.dp)) { t ->
                                    tab = t; stack = emptyList()
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FloatingDock(tab: String, pal: Palette, modifier: Modifier, onTab: (String) -> Unit) {
    val items = listOf(
        Triple("Home", Icons.Filled.Home, "Home"),
        Triple("Plan", Icons.Filled.CalendarMonth, "Plan"),
        Triple("Focus", Icons.Filled.Timer, "Focus"),
        Triple("Spaces", Icons.Filled.GridView, "Spaces"),
        Triple("Profile", Icons.Filled.Person, "Profile")
    )
    Row(modifier.clip(RoundedCornerShape(28.dp)).background(pal.cardStrong)
        .border(1.dp, pal.border, RoundedCornerShape(28.dp)).padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        items.forEach { (name, icon, label) ->
            val sel = tab == name
            Column(Modifier.clip(RoundedCornerShape(20.dp))
                .background(if (sel) pal.accentSoft else Color.Transparent)
                .clickable { onTab(name) }.padding(horizontal = 14.dp, vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(icon, label, tint = if (sel) pal.accent else pal.muted, modifier = Modifier.size(23.dp))
                Text(label, color = if (sel) pal.accent else pal.muted, fontSize = 11.sp,
                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium)
            }
        }
    }
}

@Composable
fun PlanTab(store: Store, nav: Nav) {
    var sub by remember { mutableStateOf("Planner") }
    Column(Modifier.fillMaxSize()) {
        ScreenTitle("Plan", "Tasks, calendar and goals in one place")
        ChipRow(listOf("Planner", "Tasks", "Calendar", "Goals"), sub) { sub = it }
        Spacer(Modifier.height(10.dp))
        Box(Modifier.weight(1f)) {
            when (sub) {
                "Planner" -> PlannerSection(store, nav)
                "Tasks" -> TasksScreen(store, nav)
                "Calendar" -> CalendarScreen(store, nav)
                else -> GoalsScreen(store, nav)
            }
        }
    }
}

@Composable
fun SpacesTab(store: Store, nav: Nav) {
    var sub by remember { mutableStateOf("Projects") }
    Column(Modifier.fillMaxSize()) {
        ScreenTitle("Spaces", "Projects, notes and memories")
        ChipRow(listOf("Projects", "Notes", "Journal", "Collections"), sub) { sub = it }
        Spacer(Modifier.height(10.dp))
        Box(Modifier.weight(1f)) {
            when (sub) {
                "Projects" -> ProjectsScreen(store, nav)
                "Notes" -> NotesScreen(store, nav)
                "Journal" -> JournalScreen(store, nav)
                else -> CollectionsScreen(store, nav)
            }
        }
    }
}

@Composable
fun RouteScreen(store: Store, nav: Nav, route: Route) {
    when (route.name) {
        "taskDetail" -> TaskDetailScreen(store, nav, route.id)
        "tasks" -> TasksScreen(store, nav)
        "goalDetail" -> GoalDetailScreen(store, nav, route.id)
        "goals" -> GoalsScreen(store, nav)
        "projectDetail" -> ProjectDetailScreen(store, nav, route.id)
        "projects" -> ProjectsScreen(store, nav)
        "calendar" -> CalendarScreen(store, nav)
        "eventDetail" -> EventDetailScreen(store, nav, route.id)
        "habitDetail" -> HabitDetailScreen(store, nav, route.id)
        "habits" -> HabitsScreen(store, nav)
        "focusStats" -> FocusStatsScreen(store, nav)
        "focus" -> FocusScreen(store, nav)
        "notes" -> NotesScreen(store, nav)
        "noteEditor" -> NoteEditorScreen(store, nav, route.id)
        "journal" -> JournalScreen(store, nav)
        "collections" -> CollectionsScreen(store, nav)
        "finance" -> FinanceScreen(store, nav)
        "budgets" -> BudgetsScreen(store, nav)
        "financeAnalytics" -> FinanceAnalyticsScreen(store, nav)
        "analytics" -> AnalyticsScreen(store, nav)
        "search" -> SearchScreen(store, nav)
        "notifications" -> NotificationsScreen(store, nav)
        "dashboardCustomize" -> DashboardCustomizeScreen(store, nav)
        "appearance" -> AppearanceScreen(store, nav)
        "notificationSettings" -> NotificationSettingsScreen(store, nav)
        "privacy" -> PrivacyScreen(store, nav)
        "security" -> SecurityScreen(store, nav)
        "backup" -> BackupScreen(store, nav)
        "export" -> ExportScreen(store, nav)
        "language" -> LanguageScreen(store, nav)
        "about" -> AboutScreen(store, nav)
        else -> Column {
            BackHeader("LifeGrid", nav.back)
            EmptyState(Icons.Filled.Search, "Screen not found", "This destination does not exist.", "Go back") { nav.back() }
        }
    }
}

@Composable
fun LockScreen(store: Store, activity: ComponentActivity, onUnlock: () -> Unit) {
    val pal = LocalPal.current
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    val context = LocalContext.current

    fun tryBiometric() {
        if (Build.VERSION.SDK_INT < 28) { error = "Biometric is not available on this device"; return }
        try {
            val prompt = BiometricPrompt.Builder(context)
                .setTitle("Unlock LifeGrid")
                .setSubtitle("Use your fingerprint or face")
                .setNegativeButton("Use PIN", context.mainExecutor) { _, _ -> }
                .build()
            prompt.authenticate(CancellationSignal(), context.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) { onUnlock() }
                override fun onAuthenticationError(code: Int, msg: CharSequence?) { error = msg?.toString() ?: "Biometric failed" }
            })
        } catch (e: Exception) { error = "Biometric unavailable: ${e.message}" }
    }

    LaunchedEffect(Unit) {
        if (store.data.settings.biometric) tryBiometric()
    }

    Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center) {
        Image(painterResource(R.drawable.logo_symbol), "LifeGrid logo", Modifier.size(120.dp))
        Spacer(Modifier.height(18.dp))
        Text("LifeGrid is locked", color = pal.text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text("Enter your PIN to continue", color = pal.muted, fontSize = 14.sp)
        Spacer(Modifier.height(22.dp))
        OutlinedTextField(value = pin, onValueChange = { if (it.length <= 6 && it.all { c -> c.isDigit() }) pin = it },
            label = { Text("PIN") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = pal.text, unfocusedTextColor = pal.text,
                focusedBorderColor = pal.accent, unfocusedBorderColor = pal.border,
                focusedLabelColor = pal.accent, unfocusedLabelColor = pal.muted, cursorColor = pal.accent,
                focusedContainerColor = pal.card, unfocusedContainerColor = pal.card))
        if (error.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(error, color = pal.error, fontSize = 13.sp)
        }
        Spacer(Modifier.height(16.dp))
        PrimaryButton("Unlock", Modifier.fillMaxWidth()) {
            val s = store.data.settings
            if (hashPin(pin, s.pinSalt) == s.pinHash) onUnlock()
            else { error = "Wrong PIN"; pin = "" }
        }
        if (store.data.settings.biometric) {
            Spacer(Modifier.height(10.dp))
            GhostButton("Use biometric", Modifier.fillMaxWidth()) { tryBiometric() }
        }
    }
}
