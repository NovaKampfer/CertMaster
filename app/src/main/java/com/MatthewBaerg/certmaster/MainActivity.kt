package com.MatthewBaerg.certmaster

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.MatthewBaerg.certmaster.ui.CertMasterRoot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val container = (application as CertMasterApplication).container
        container.ads.gatherConsentAndStart(this) {
            container.billing.state.value.activePlan != null
        }

        setContent { CertMasterRoot() }
    }

    override fun onResume() {
        super.onResume()
        // Picks up purchases made or refunded while the app was in the background.
        (application as CertMasterApplication).container.billing.refresh()
    }
}
