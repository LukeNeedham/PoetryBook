package com.lukeneedham.poetrybook.uitest

import android.app.Application
import androidx.test.runner.AndroidJUnitRunner
import org.koin.core.context.loadKoinModules

/** Runs the UI tests with the app's backup folder gate off: the system's folder picker is not the app's to test. */
class PoetryBookTestRunner : AndroidJUnitRunner() {
    override fun callApplicationOnCreate(app: Application) {
        super.callApplicationOnCreate(app)
        // After the app has started Koin, and before anything has asked for what this replaces.
        loadKoinModules(UiTestModules.noBackupFolder)
    }
}
