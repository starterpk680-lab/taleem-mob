package store.taleemerp.gateway

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class GatewayApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Firebase must be ready even when Android starts the app only to hand over a wake-up.
        if (GatewayPush.init(this) && GatewayStore(this).pushToken.isNullOrBlank()) {
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch { AddressKeeper(GatewayStore(this@GatewayApp), GatewayPush.address(this@GatewayApp)).refresh() }
        }
    }
}
