package com.mizan.budget

import android.app.Application
import com.mizan.budget.data.MizanRepository
import com.mizan.budget.data.local.MizanDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MizanApplication : Application() {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val database by lazy { MizanDatabase.getInstance(this) }
    val repository by lazy { MizanRepository(database.dao(), database) }

    override fun onCreate() {
        super.onCreate()
        applicationScope.launch {
            repository.ensureSeeded()
        }
    }
}
