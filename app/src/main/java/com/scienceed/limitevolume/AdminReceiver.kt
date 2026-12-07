package com.scienceed.limitevolume

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent

/**
 * Com o app como "Administrador do dispositivo", o Android só permite
 * desinstalá-lo depois que essa permissão for desativada manualmente.
 * Toda desativação fica registrada no histórico.
 */
class AdminReceiver : DeviceAdminReceiver() {
    override fun onEnabled(context: Context, intent: Intent) {
        Prefs.log(context, "Proteção contra desinstalação ATIVADA")
    }

    override fun onDisableRequested(context: Context, intent: Intent): CharSequence =
        "Isto desliga a proteção do Limite de Volume. A desativação fica registrada para o responsável."

    override fun onDisabled(context: Context, intent: Intent) {
        Prefs.log(context, "ATENÇÃO: proteção contra desinstalação DESATIVADA")
    }
}
