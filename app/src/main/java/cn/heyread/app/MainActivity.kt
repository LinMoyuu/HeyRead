package cn.heyread.app

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.hilt.navigation.compose.hiltViewModel
import cn.heyread.app.navigation.HeyReadNavigation
import cn.heyread.app.viewmodel.AppViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
  private var startupPreDrawGate: StartupPreDrawGate? = null

  @Suppress("DEPRECATION")
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val transparent = android.graphics.Color.TRANSPARENT
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.auto(transparent, transparent),
      navigationBarStyle = SystemBarStyle.auto(transparent, transparent),
    )
    if (Build.VERSION.SDK_INT >= 29) {
      window.isStatusBarContrastEnforced = false
      window.isNavigationBarContrastEnforced = false
    }
    val gate = StartupPreDrawGate(window.decorView)
    startupPreDrawGate = gate
    setContent {
      val viewModel: AppViewModel = hiltViewModel()
      val ui by viewModel.state.collectAsStateWithLifecycle()
      StartupAppearanceContent(ui.startupAppearanceReady, gate) { HeyReadNavigation(viewModel) }
    }
  }

  override fun onDestroy() {
    startupPreDrawGate?.dispose()
    startupPreDrawGate = null
    super.onDestroy()
  }
}
