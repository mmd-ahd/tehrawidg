package app.tehrawidg

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.lifecycleScope
import app.tehrawidg.data.PlacesRepository
import app.tehrawidg.data.WeatherRepository
import app.tehrawidg.render.BackdropRenderer
import app.tehrawidg.ui.AppScreens
import app.tehrawidg.ui.common.LocalPreviews
import app.tehrawidg.ui.common.Previews
import app.tehrawidg.ui.theme.TehraTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var renderer: BackdropRenderer
    @Inject lateinit var places: PlacesRepository
    @Inject lateinit var weather: WeatherRepository

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase)
        applyOverrideConfiguration(englishOverride())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val previews = Previews(renderer)
        setContent { CompositionLocalProvider(LocalPreviews provides previews) { TehraTheme { AppScreens() } } }
    }

    /** Opening the app brings old weather up to date on every screen, not only on Places. */
    override fun onStart() {
        super.onStart()
        lifecycleScope.launch { weather.refresh(places.places.first()) }
    }
}
