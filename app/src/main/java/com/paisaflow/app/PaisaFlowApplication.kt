package com.paisaflow.app

import android.app.Application

class PaisaFlowApplication : Application() {
    val container by lazy { AppContainer(this) }
}
