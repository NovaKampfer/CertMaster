package com.MatthewBaerg.certmaster

import android.app.Application
import com.MatthewBaerg.certmaster.ads.AdManager
import com.MatthewBaerg.certmaster.billing.BillingManager
import com.MatthewBaerg.certmaster.data.ProgressRepository
import com.MatthewBaerg.certmaster.data.QuestionBank
import com.MatthewBaerg.certmaster.data.SettingsRepository
import com.MatthewBaerg.certmaster.data.appPrefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class CertMasterApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.billing.start()
    }
}

/** The app's long-lived objects, created once per process. */
class AppContainer(app: Application) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val questionBank = QuestionBank(app.assets)
    val settings = SettingsRepository(app.appPrefs)
    val progress = ProgressRepository(app, ioScope, settings)
    val billing = BillingManager(app, settings, scope)
    val ads = AdManager(app, scope)
}
