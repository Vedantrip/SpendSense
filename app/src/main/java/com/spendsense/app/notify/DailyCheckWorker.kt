package com.spendsense.app.notify

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.spendsense.app.data.ExpenseRepository

/** Runs about once a day, so alerts still work when the app is closed. */
class DailyCheckWorker(appContext: Context, params: WorkerParameters) :
    CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val repository = ExpenseRepository(applicationContext)
        val expenses = repository.loadExpenses()
        val budget = repository.loadBudget()
        Alerts.checkBudget(applicationContext, expenses, budget, repository)
        Alerts.checkMonthEnd(applicationContext, expenses, budget, repository)
        return Result.success()
    }
}
