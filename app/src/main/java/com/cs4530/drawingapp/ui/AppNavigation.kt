package com.cs4530.drawingapp.ui

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.cs4530.drawingapp.data.remote.GoogleCredentials
import com.cs4530.drawingapp.viewmodel.AuthViewModel
import com.cs4530.drawingapp.viewmodel.CloudViewModel
import com.cs4530.drawingapp.viewmodel.DrawingViewModel

@Composable
fun AppNavigation(
    viewModel: DrawingViewModel,
    authViewModel: AuthViewModel,
    cloudViewModel: CloudViewModel
) {
    val navController = rememberNavController()
    val state by viewModel.state.collectAsState()
    val title by viewModel.currentTitle.collectAsState()
    val allDrawings by viewModel.allDrawings.collectAsState()
    val authState by authViewModel.state.collectAsState()
    val cloudState by cloudViewModel.state.collectAsState()
    val appContext = LocalContext.current.applicationContext

    // Local drawings are per account: switch the gallery whenever someone signs in or out.
    LaunchedEffect(authState.user?.uid) {
        viewModel.setOwner(authState.user?.uid)
    }

    // Upload / share / download results, shown as toasts on whatever screen is open.
    LaunchedEffect(Unit) {
        cloudViewModel.messages.collect { Toast.makeText(appContext, it, Toast.LENGTH_SHORT).show() }
    }

    NavHost(
        navController = navController,
        startDestination = "splash"
    ) {
        composable("splash") {
            SplashScreen(onFinished = {
                val next = if (authViewModel.state.value.user != null) "gallery" else "auth"
                navController.navigate(next) {
                    popUpTo("splash") { inclusive = true }
                }
            })
        }

        composable("auth") {
            // The Activity, not appContext: the account picker opens over it.
            val context = LocalContext.current
            val goToGallery = {
                navController.navigate("gallery") {
                    popUpTo("auth") { inclusive = true }
                }
            }
            LaunchedEffect(authState.user) {
                if (authState.user != null) goToGallery()
            }
            AuthScreen(
                state = authState,
                onSignIn = authViewModel::signIn,
                onSignUp = authViewModel::signUp,
                onGoogleSignIn = {
                    authViewModel.signInWithGoogle { GoogleCredentials.requestIdToken(context) }
                },
                onForgotPassword = authViewModel::sendPasswordReset,
                onClearError = authViewModel::clearError,
                onContinueOffline = goToGallery
            )
        }

        composable("gallery") {
            MainGalleryScreen(
                drawings = allDrawings,
                repository = viewModel.repository,
                onOpenDrawing = { id ->
                    viewModel.loadDrawing(id)
                    navController.navigate("canvas/$id")
                },
                onNewDrawing = {
                    viewModel.newDrawing()
                    navController.navigate("canvas/-1")
                },
                onDeleteDrawing = { id ->
                    viewModel.deleteDrawing(id)
                },
                cloudState = cloudState,
                onOpenCloud = { navController.navigate("cloud") },
                onBackupDrawing = cloudViewModel::backupLocalDrawing,
                onSignIn = { navController.navigate("auth") },
                onSignOut = {
                    authViewModel.signOut()
                    navController.navigate("auth") {
                        popUpTo("gallery") { inclusive = true }
                    }
                }
            )
        }

        composable(
            route = "canvas/{drawingId}",
            arguments = listOf(navArgument("drawingId") { type = NavType.LongType })
        ) { backStackEntry ->
            val drawingId = backStackEntry.arguments?.getLong("drawingId") ?: -1L
            LaunchedEffect(drawingId) {
                if (drawingId > 0 && viewModel.currentDrawingId.value != drawingId) {
                    viewModel.loadDrawing(drawingId)
                }
            }

            val context = LocalContext.current
            CanvasScreen(
                state = state,
                title = title,
                onTitleChange = viewModel::setTitle,
                onStrokeStart = viewModel::startStroke,
                onStrokeMove = viewModel::addPoint,
                onStrokeEnd = viewModel::endStroke,
                onColorChange = viewModel::setColor,
                onSizeChange = viewModel::setSize,
                onShapeChange = viewModel::setShape,
                onUndo = viewModel::undo,
                onRedo = viewModel::redo,
                onClear = viewModel::clear,
                onSave = {
                    viewModel.saveCurrentDrawing { id ->
                        // Signed in: every save is also backed up to the cloud (progress shows in the gallery).
                        if (cloudViewModel.state.value.user != null) {
                            cloudViewModel.backupLocalDrawing(id)
                        } else {
                            Toast.makeText(appContext, "Saved on this device", Toast.LENGTH_SHORT).show()
                        }
                        navController.popBackStack()
                    }
                },
                onShare = {
                    viewModel.shareDrawing(context)
                },
                onImportImage = { uri ->
                    viewModel.importImageFromUri(context, uri)
                },
                onAnalyze = {
                    viewModel.analyzeCurrentDrawing()
                },
                onViewAnalysis = {
                    navController.navigate("analysis")
                },
                onClearAnalysis = viewModel::clearAnalysis,
                onDismissAnalysisError = viewModel::dismissAnalysisError,
                onCanvasSizeChanged = { size ->
                    viewModel.setCanvasSize(size.width, size.height)
                },
                onBack = {
                    navController.popBackStack()
                }
            )
        }

        composable("cloud") {
            CloudGalleryScreen(
                state = cloudState,
                onBack = { navController.popBackStack() },
                onOpenImage = { imageTitle, storagePath ->
                    cloudViewModel.importToCanvas(imageTitle, storagePath) { bitmap, t ->
                        viewModel.newDrawingFromImage(bitmap, t)
                        navController.navigate("canvas/-1")
                    }
                },
                onShare = cloudViewModel::share,
                onUnshare = cloudViewModel::unshare,
                onDelete = cloudViewModel::deleteCloudDrawing,
                onRetry = cloudViewModel::retryLoad,
                imageUrlFor = cloudViewModel::imageUrl
            )
        }

        composable("analysis") {
            AnalysisScreen(
                state = state,
                onRetry = {
                    viewModel.dismissAnalysisError()
                    viewModel.analyzeCurrentDrawing()
                },
                onBack = { navController.popBackStack() }
            )
        }
    }
}
