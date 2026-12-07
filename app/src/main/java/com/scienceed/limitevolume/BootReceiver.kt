package com.scienceed.limitevolume

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Religa o serviço ao ligar o celular e após atualização do app. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!Prefs.isEnabled(context)) return
        val motivo = when (intent.action) {
            Intent.ACTION_MY_PACKAGE_REPLACED -> "após atualização do app"
            else -> "após ligar o celular"
        }
        try {
            VolumeGuardService.start(context)
            Prefs.log(context, "Serviço iniciado $motivo")
        } catch (e: Exception) {
            Prefs.log(context, "Falha ao iniciar serviço $motivo: ${e.javaClass.simpleName}")
        }
    }
}
