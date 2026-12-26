package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.MatchRoom
import com.example.data.RoyalemateRepository
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.signOutUser
import com.example.game.GameMode
import com.example.ui.components.RoyalBackground
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.GameModeScreen
import com.example.ui.screens.GameplayScreen
import com.example.ui.screens.LeaderboardScreen
import com.example.ui.screens.MainMenuScreen
import com.example.ui.screens.MatchHistoryScreen
import com.example.ui.screens.MatchmakingScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.TournamentScreen
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.RoyalVelvet
import com.example.ui.theme.RoyalemateTheme
import com.example.ui.theme.SapphireElevated
import com.example.ui.theme.TextIvory
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSilver
import com.example.viewmodel.GameViewModel
import com.example.viewmodel.RoyalemateAppViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RoyalemateTheme {
                RoyalemateRoot()
            }
        }
    }
}

private enum class AppRoute {
    HOME, MODES, RANKS, TOURNAMENTS, PROFILE, MATCHMAKING, GAMEPLAY, HISTORY, SETTINGS
}

private data class NavTab(
    val route: AppRoute,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val MAIN_TABS = listOf(
    NavTab(AppRoute.HOME, "Home", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    NavTab(AppRoute.MODES, "Modes", Icons.Rounded.SportsEsports, Icons.Outlined.SportsEsports, "nav_modes"),
    NavTab(AppRoute.RANKS, "Ranks", Icons.Rounded.Leaderboard, Icons.Outlined.Leaderboard, "nav_ranks"),
    NavTab(AppRoute.TOURNAMENTS, "Cup", Icons.Rounded.EmojiEvents, Icons.Outlined.EmojiEvents, "nav_tournaments"),
    NavTab(AppRoute.PROFILE, "Profile", Icons.Rounded.Person, Icons.Outlined.Person, "nav_profile")
)

@Composable
private fun RoyalemateRoot() {
    var showSplash by remember { mutableStateOf(true) }
    var firebaseAuth by remember { mutableStateOf<FirebaseAuth?>(null) }
    var currentUser by remember { mutableStateOf<FirebaseUser?>(null) }

    // Warm FirebaseAuth off the main thread after initial window frames settle so SurfaceSyncGroup isn't contended.
    LaunchedEffect(Unit) {
        withFrameNanos { }
        withFrameNanos { }
        delay(250L)
        val auth = withContext(Dispatchers.IO) {
            Firebase.auth
        }
        currentUser = auth.currentUser
        firebaseAuth = auth
    }

    DisposableEffect(firebaseAuth) {
        val auth = firebaseAuth ?: return@DisposableEffect onDispose { }
        val listener = FirebaseAuth.AuthStateListener { instance ->
            currentUser = instance.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    if (showSplash || firebaseAuth == null) {
        SplashScreen(onFinished = { showSplash = false })
    } else if (currentUser == null) {
        AuthScreen(onAuthSuccess = { currentUser = firebaseAuth?.currentUser })
    } else {
        val user = currentUser!!
        key(user.uid) {
            AuthenticatedRoyalemateApp(user = user)
        }
    }
}

@Composable
private fun AuthenticatedRoyalemateApp(user: FirebaseUser) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManagerLazy = remember(context) { lazy { CredentialManager.create(context) } }

    val appViewModel: RoyalemateAppViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val repository = RoyalemateRepository(db)
                RoyalemateAppViewModel(
                    repository = repository,
                    currentUserId = user.uid,
                    initialDisplayName = user.displayName ?: "Royal Player",
                    initialEmail = user.email,
                    initialPhotoUrl = user.photoUrl?.toString()
                )
            }
        }
    )

    val gameViewModel: GameViewModel = viewModel(
        key = "${user.uid}_game",
        factory = viewModelFactory {
            initializer {
                GameViewModel(
                    appViewModel = appViewModel,
                    repository = appViewModel.repository
                )
            }
        }
    )

    val profileState by appViewModel.profileState.collectAsStateWithLifecycle()
    val toastMsg by appViewModel.toastMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(toastMsg) {
        val msg = toastMsg ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        appViewModel.clearToast()
    }

    val profile: UserProfile = (profileState as? UiState.Success)?.data ?: UserProfile(
        id = user.uid,
        userId = user.uid,
        displayName = user.displayName ?: "Royal Player",
        email = user.email,
        photoUrl = user.photoUrl?.toString()
    )

    var currentRoute by remember { mutableStateOf(AppRoute.HOME) }
    var matchmakingMode by remember { mutableStateOf("QUICK") }

    val handleSignOut: () -> Unit = {
        signOutUser(credentialManagerLazy.value, scope)
    }

    val launchOfflineMatch: (GameMode) -> Unit = { mode ->
        gameViewModel.startOfflineMatch(mode, profile.autoFlipLocal)
        currentRoute = AppRoute.GAMEPLAY
    }

    val launchOnlineMatch: (MatchRoom) -> Unit = { room ->
        gameViewModel.startOnlineMatch(room)
        currentRoute = AppRoute.GAMEPLAY
    }

    val showBottomBar = currentRoute in setOf(
        AppRoute.HOME, AppRoute.MODES, AppRoute.RANKS, AppRoute.TOURNAMENTS, AppRoute.PROFILE
    )

    if (currentRoute == AppRoute.GAMEPLAY) {
        GameplayScreen(
            gameViewModel = gameViewModel,
            profile = profile,
            onExitToMenu = { currentRoute = AppRoute.HOME },
            onPlayAgain = { mode ->
                if (!mode.isOnline) launchOfflineMatch(mode) else currentRoute = AppRoute.MATCHMAKING
            }
        )
        return
    }

    Scaffold(
        containerColor = ObsidianNight,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = RoyalVelvet,
                    tonalElevation = 8.dp,
                    modifier = Modifier
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .border(width = 0.75.dp, color = BurnishedGold.copy(alpha = 0.22f))
                ) {
                    MAIN_TABS.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = { currentRoute = tab.route },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = {
                                Text(tab.label, style = MaterialTheme.typography.labelSmall)
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = ChampagneGold,
                                selectedTextColor = ChampagneGold,
                                indicatorColor = SapphireElevated,
                                unselectedIconColor = TextMuted,
                                unselectedTextColor = TextMuted
                            ),
                            modifier = Modifier.testTag(tab.testTag)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        RoyalBackground(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            when (currentRoute) {
                AppRoute.HOME -> MainMenuScreen(
                    profile = profile,
                    onQuickPlayAi = { launchOfflineMatch(GameMode.AI_INTERMEDIATE) },
                    onOpenModes = { currentRoute = AppRoute.MODES },
                    onOpenOnlineQuick = {
                        matchmakingMode = "QUICK"
                        currentRoute = AppRoute.MATCHMAKING
                    },
                    onOpenPrivateRoom = {
                        matchmakingMode = "PRIVATE"
                        currentRoute = AppRoute.MATCHMAKING
                    },
                    onOpenRanked = {
                        matchmakingMode = "RANKED"
                        currentRoute = AppRoute.MATCHMAKING
                    },
                    onOpenLeaderboard = { currentRoute = AppRoute.RANKS },
                    onOpenTournaments = { currentRoute = AppRoute.TOURNAMENTS },
                    onOpenHistory = { currentRoute = AppRoute.HISTORY },
                    onOpenSettings = { currentRoute = AppRoute.SETTINGS }
                )

                AppRoute.MODES -> {
                    BackHandler { currentRoute = AppRoute.HOME }
                    GameModeScreen(
                        onStartOfflineMatch = launchOfflineMatch,
                        onStartOnlineMatchmaking = { mode ->
                            matchmakingMode = mode
                            currentRoute = AppRoute.MATCHMAKING
                        }
                    )
                }

                AppRoute.MATCHMAKING -> MatchmakingScreen(
                    appViewModel = appViewModel,
                    initialMode = matchmakingMode,
                    onRoomReady = launchOnlineMatch,
                    onBack = { currentRoute = AppRoute.MODES }
                )

                AppRoute.RANKS -> {
                    BackHandler { currentRoute = AppRoute.HOME }
                    LeaderboardScreen(appViewModel = appViewModel, profile = profile)
                }

                AppRoute.TOURNAMENTS -> {
                    BackHandler { currentRoute = AppRoute.HOME }
                    TournamentScreen(appViewModel = appViewModel, profile = profile)
                }

                AppRoute.PROFILE -> {
                    BackHandler { currentRoute = AppRoute.HOME }
                    ProfileScreen(
                        appViewModel = appViewModel,
                        profile = profile,
                        onOpenHistory = { currentRoute = AppRoute.HISTORY },
                        onOpenSettings = { currentRoute = AppRoute.SETTINGS },
                        onSignOut = handleSignOut
                    )
                }

                AppRoute.HISTORY -> {
                    BackHandler { currentRoute = AppRoute.PROFILE }
                    Box(Modifier.fillMaxSize()) {
                        SubScreenTopBar(title = "Match History", onBack = { currentRoute = AppRoute.PROFILE })
                        Box(Modifier.padding(top = 56.dp)) {
                            MatchHistoryScreen(appViewModel = appViewModel)
                        }
                    }
                }

                AppRoute.SETTINGS -> {
                    BackHandler { currentRoute = AppRoute.PROFILE }
                    Box(Modifier.fillMaxSize()) {
                        SubScreenTopBar(title = "Settings", onBack = { currentRoute = AppRoute.PROFILE })
                        Box(Modifier.padding(top = 56.dp)) {
                            SettingsScreen(
                                appViewModel = appViewModel,
                                profile = profile,
                                onSignOut = handleSignOut
                            )
                        }
                    }
                }

                AppRoute.GAMEPLAY -> Unit
            }
        }
    }
}

@Composable
private fun SubScreenTopBar(
    title: String,
    onBack: () -> Unit
) {
    Row(
        modifier = Modifier
            .background(Color.Transparent)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("subscreen_back_button")) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = ChampagneGold
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = TextIvory
        )
    }
}
