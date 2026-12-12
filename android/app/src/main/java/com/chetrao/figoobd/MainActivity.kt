package com.chetrao.figoobd

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.chetrao.figoobd.core.designsystem.theme.CarPulseTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CarStore.migrate(this)
        setContent { CarPulseTheme { CarPulseApp() } }
    }
}
