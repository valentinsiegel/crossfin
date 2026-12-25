package dev.naison.crossfin.ui

import android.os.Looper
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import org.robolectric.Shadows.shadowOf

/**
 * The view model [make] gives, created in [store] as a screen of the app does: clearing [store]
 * clears it.
 */
inline fun <reified VM : ViewModel> newViewModel(
    store: ViewModelStore = ViewModelStore(),
    noinline make: () -> VM,
): VM = ViewModelProvider.create(store, viewModelFactory { initializer { make() } })[VM::class]

/** Runs what is queued on the main thread, without moving the test clock. */
fun runQueued() = shadowOf(Looper.getMainLooper()).idle()
