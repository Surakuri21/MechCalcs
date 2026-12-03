package com.scc.engicalc

import android.app.Application
import com.scc.engicalc.data.EngiCalcRepositoryImpl
import com.scc.engicalc.data.local.EngiCalcDatabase
import com.scc.engicalc.data.local.SessionStore
import com.scc.engicalc.data.remote.EngiCalcApiClient
import com.scc.engicalc.domain.EngiCalcRepository
import com.scc.engicalc.domain.NetworkObserver

class EngiCalcApplication : Application() {
    lateinit var networkObserver: NetworkObserver
        private set
    lateinit var repository: EngiCalcRepository
        private set

    override fun onCreate() {
        super.onCreate()
        networkObserver = NetworkObserver(this)
        val db = EngiCalcDatabase.getInstance(this)
        val sessionStore = SessionStore(this)
        val api = EngiCalcApiClient()
        repository = EngiCalcRepositoryImpl(
            api = api,
            tableDao = db.cachedReferenceTableDao(),
            logDao = db.localCalculationLogDao(),
            sessionStore = sessionStore,
            isOnline = networkObserver.isOnline,
        )
    }
}
