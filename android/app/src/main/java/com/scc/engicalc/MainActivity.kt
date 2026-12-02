package com.scc.engicalc

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.scc.engicalc.ui.auth.SignInScreen
import com.scc.engicalc.ui.history.RecentCalculationsDrawerContent
import com.scc.engicalc.ui.home.HomeDashboardScreen
import com.scc.engicalc.ui.reference.ReferenceLibraryScreen
import com.scc.engicalc.ui.reference.ReferenceTableDetailScreen
import com.scc.engicalc.ui.solver.PressureHeadScreen
import com.scc.engicalc.ui.solver.PressureHeadViewModel
import com.scc.engicalc.ui.theme.EngiCalcTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as EngiCalcApplication

        setContent {
            EngiCalcTheme {
                val isOnline by app.networkObserver.isOnline.collectAsStateWithLifecycle()
                val session by app.repository.observeSession().collectAsStateWithLifecycle(initialValue = null)
                val recentLogs by app.repository.observeRecentLogs().collectAsStateWithLifecycle(initialValue = emptyList())

                if (session == null) {
                    SignInScreen(
                        repository = app.repository,
                        isOnline = isOnline,
                    )
                } else {
                    LaunchedEffect(session, isOnline) {
                        if (isOnline) {
                            app.repository.syncManifestIfOnline()
                        }
                    }

                    val navController = rememberNavController()
                    val drawerState = rememberDrawerState(DrawerValue.Closed)
                    val scope = rememberCoroutineScope()
                    val openHistory: () -> Unit = { scope.launch { drawerState.open() } }

                    ModalNavigationDrawer(
                        drawerState = drawerState,
                        drawerContent = {
                            RecentCalculationsDrawerContent(logs = recentLogs)
                        },
                    ) {
                        NavHost(navController = navController, startDestination = "home") {
                            composable("home") {
                                HomeDashboardScreen(
                                    userEmail = session?.userEmail,
                                    isOnline = isOnline,
                                    onOpenPressureHead = { navController.navigate("solver/pressure_head") },
                                    onOpenReferenceLibrary = { navController.navigate("reference") },
                                    onOpenRecentHistory = openHistory,
                                    onSignOut = { scope.launch { app.repository.signOut() } },
                                )
                            }
                            composable("solver/pressure_head") {
                                val vm = remember {
                                    PressureHeadViewModel(
                                        repository = app.repository,
                                        isOnline = app.networkObserver.isOnline,
                                    )
                                }
                                PressureHeadScreen(
                                    viewModel = vm,
                                    onBack = { navController.popBackStack() },
                                    onOpenHistory = openHistory,
                                )
                            }
                            composable("reference") {
                                ReferenceLibraryScreen(
                                    repository = app.repository,
                                    isOnline = isOnline,
                                    onSelectTable = { slug -> navController.navigate("reference/$slug") },
                                    onBack = { navController.popBackStack() },
                                    onOpenHistory = openHistory,
                                )
                            }
                            composable(
                                route = "reference/{slug}",
                                arguments = listOf(navArgument("slug") { type = NavType.StringType }),
                            ) { backStackEntry ->
                                val slug = backStackEntry.arguments?.getString("slug") ?: return@composable
                                ReferenceTableDetailScreen(
                                    slug = slug,
                                    repository = app.repository,
                                    isOnline = isOnline,
                                    onBack = { navController.popBackStack() },
                                    onOpenHistory = openHistory,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
