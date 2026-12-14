package com.chetrao.figoobd

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.chetrao.figoobd.core.designsystem.theme.CarPulseTheme

class MainActivity : ComponentActivity() {
    private val amount = androidx.compose.runtime.mutableStateOf<Double?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CarStore.migrate(this)
        // Only attribute the old global results if the owner has one unambiguous vehicle.
        val prefs = Store.p0(this)
        if (!prefs.getBoolean("scopedHealth", false)) {
            val car = CarStore.cars(this).singleOrNull()
            if (car != null) {
                CarStore.setActive(this, car.id)
                for (file in Store.HEALTH_FILES) {
                    if (Store.readJson(this, file) == null)
                        Store.read(java.io.File(filesDir, file))?.let { Store.saveJson(this, file, it) }
                }
            }
            prefs.edit().putBoolean("scopedHealth", true).apply()
        }
        if (savedInstanceState == null) receive(intent)
        ReminderJob.schedule(this)
        setContent { CarPulseTheme { CarPulseApp(amount.value) { amount.value = null } } }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        receive(intent)
    }

    private fun receive(incoming: android.content.Intent) {
        if (incoming.action != android.content.Intent.ACTION_SEND || incoming.type != "text/plain") return
        val text = incoming.getStringExtra(android.content.Intent.EXTRA_TEXT).orEmpty()
        amount.value = paymentAmount(text)
        if (amount.value == null) toast(this, "No single payment found. Check amount manually in Car file.")
        incoming.removeExtra(android.content.Intent.EXTRA_TEXT)
    }
}
