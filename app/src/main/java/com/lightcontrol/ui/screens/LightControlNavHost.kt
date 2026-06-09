package com.lightcontrol.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.lightcontrol.viewmodel.ControlViewModel
import com.lightcontrol.viewmodel.ScanViewModel

object Routes {
    const val SCAN = "scan"
    const val CONTROL = "control"
}

@Composable
fun LightControlNavHost() {
    val navController = rememberNavController()
    val scanViewModel: ScanViewModel = viewModel()

    NavHost(
        navController = navController,
        startDestination = Routes.SCAN
    ) {
        composable(Routes.SCAN) {
            ScanScreen(
                viewModel = scanViewModel,
                onDeviceConnected = {
                    navController.navigate(Routes.CONTROL) {
                        popUpTo(Routes.SCAN) { inclusive = false }
                    }
                }
            )
        }

        composable(Routes.CONTROL) {
            // ControlViewModel 需要接收 BleManager
            val controlViewModel: ControlViewModel = viewModel()
            // 将 BleManager 传给 ControlViewModel
            if (controlViewModel.bleManager == null) {
                controlViewModel.setBleManager(scanViewModel.bleManager)
            }

            ControlScreen(
                viewModel = controlViewModel,
                onDisconnected = {
                    navController.popBackStack(Routes.SCAN, false)
                }
            )
        }
    }
}
