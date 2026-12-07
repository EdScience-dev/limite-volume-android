package com.scienceed.limitevolume

import android.Manifest
import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.text.InputFilter
import android.text.InputType
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

/**
 * Tela única com três estados:
 *  1) criar PIN (primeiro uso)
 *  2) bloqueada (pede PIN)
 *  3) configurações (após PIN correto)
 * A tela volta a bloquear sempre que o app sai de primeiro plano.
 */
class MainActivity : Activity() {

    private lateinit var root: LinearLayout
    private var unlocked = false
    private var changingPin = false
    private var failCount = 0
    private var lockedUntil = 0L

    private val adminComponent by lazy { ComponentName(this, AdminReceiver::class.java) }
    private val dpm by lazy { getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val p = dp(20)
            setPadding(p, p, p, p)
        }
        val scroll = ScrollView(this).apply {
            fitsSystemWindows = true
            addView(root)
        }
        setContentView(scroll)

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        if (Prefs.isEnabled(this)) startGuard()
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            unlocked = false
            changingPin = false
        }
    }

    // ------------------------------------------------------------------ estados

    private fun render() {
        root.removeAllViews()
        when {
            !Prefs.hasPin(this) -> renderSetPin(first = true)
            !unlocked -> renderLocked()
            changingPin -> renderSetPin(first = false)
            else -> renderConfig()
        }
    }

    private fun renderSetPin(first: Boolean) {
        title(if (first) "Criar PIN do responsável" else "Trocar PIN")
        text("O PIN protege as configurações. Use de 4 a 8 dígitos e não deixe que ele veja.")
        val p1 = pinField("Novo PIN")
        val p2 = pinField("Confirme o PIN")
        button("Salvar PIN") {
            val a = p1.text.toString()
            val b = p2.text.toString()
            when {
                a.length !in 4..8 -> toast("O PIN deve ter de 4 a 8 dígitos")
                a != b -> toast("Os PINs não conferem")
                else -> {
                    Prefs.setPin(this, a)
                    Prefs.log(this, if (first) "PIN criado" else "PIN alterado")
                    unlocked = true
                    changingPin = false
                    render()
                }
            }
        }
        if (!first) button("Cancelar") { changingPin = false; render() }
    }

    private fun renderLocked() {
        title("Limite de Volume")
        statusLine()
        space(12)
        text("Digite o PIN do responsável para alterar as configurações.")
        val pin = pinField("PIN")
        button("Desbloquear") {
            val now = SystemClock.elapsedRealtime()
            if (now < lockedUntil) {
                toast("Muitas tentativas. Aguarde ${(lockedUntil - now) / 1000 + 1} s")
                return@button
            }
            if (Prefs.checkPin(this, pin.text.toString())) {
                failCount = 0
                unlocked = true
                render()
            } else {
                failCount++
                pin.setText("")
                if (failCount >= 5) {
                    lockedUntil = now + 60_000L
                    failCount = 0
                    Prefs.log(this, "5 tentativas de PIN erradas")
                    toast("PIN incorreto. Bloqueado por 60 s")
                } else {
                    toast("PIN incorreto")
                }
            }
        }
    }

    private fun renderConfig() {
        title("Configurações")
        statusLine()
        space(8)

        // Liga/desliga
        val sw = Switch(this).apply {
            text = "Limitador ligado"
            textSize = 18f
            isChecked = Prefs.isEnabled(this@MainActivity)
            setOnCheckedChangeListener { _, checked ->
                Prefs.setEnabled(this@MainActivity, checked)
                Prefs.log(this@MainActivity, if (checked) "Limitador LIGADO" else "Limitador DESLIGADO")
                if (checked) startGuard() else VolumeGuardService.stop(this@MainActivity)
                render()
            }
        }
        root.addView(sw)
        space(16)

        val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)

        limitSlider(
            label = "Fone de ouvido / Bluetooth",
            initial = Prefs.headphonePct(this),
            max = max,
            save = { Prefs.setHeadphonePct(this, it) }
        )
        text("Recomendação da OMS para fones: no máximo 60% do volume e com pausas.", small = true)
        space(16)
        limitSlider(
            label = "Alto-falante do celular",
            initial = Prefs.speakerPct(this),
            max = max,
            save = { Prefs.setSpeakerPct(this, it) }
        )
        text("Caixas de som Bluetooth contam como \"Bluetooth\".", small = true)

        // Proteções
        space(24)
        section("Proteção")
        if (dpm.isAdminActive(adminComponent)) {
            text("✔ Proteção contra desinstalação ativa", color = 0xFF2E7D32.toInt())
        } else {
            text("✖ Proteção contra desinstalação desligada", color = 0xFFC62828.toInt())
            button("Ativar proteção contra desinstalação") {
                val i = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                    .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent)
                    .putExtra(
                        DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                        "Impede que o Limite de Volume seja desinstalado sem antes desativar esta permissão."
                    )
                startActivity(i)
            }
        }

        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (pm.isIgnoringBatteryOptimizations(packageName)) {
            text("✔ Execução em segundo plano liberada", color = 0xFF2E7D32.toInt())
        } else {
            text("✖ A otimização de bateria pode parar o limitador", color = 0xFFC62828.toInt())
            button("Liberar execução em segundo plano") {
                try {
                    startActivity(
                        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                            .setData(Uri.parse("package:$packageName"))
                    )
                } catch (e: Exception) {
                    openAppSettings()
                }
            }
        }
        button("Abrir configurações do app (bateria: Não restrito)") { openAppSettings() }

        space(24)
        section("Conta")
        button("Trocar PIN") { changingPin = true; render() }
        button("Bloquear agora") { unlocked = false; render() }

        space(24)
        section("Histórico")
        text(Prefs.logText(this), small = true)
    }

    // ------------------------------------------------------------------ componentes

    private fun limitSlider(label: String, initial: Int, max: Int, save: (Int) -> Unit) {
        val tv = TextView(this).apply { textSize = 17f; setTypeface(typeface, Typeface.BOLD) }
        fun update(p: Int) {
            tv.text = "$label: $p%  (nível ${AudioRoute.limitIndex(max, p)} de $max)" +
                if (p == 0) " — mudo" else ""
        }
        update(initial)
        root.addView(tv)
        val sb = SeekBar(this).apply {
            this.max = 100
            min = 0
            progress = initial
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    update(progress)
                    save(progress)
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) {}

                override fun onStopTrackingTouch(seekBar: SeekBar?) {
                    Prefs.log(this@MainActivity, "Limite \"$label\" ajustado para ${seekBar?.progress}%")
                }
            })
        }
        root.addView(sb, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(48)))
    }

    private fun statusLine() {
        val on = Prefs.isEnabled(this)
        text(
            if (on) "Status: ATIVO (fone ${Prefs.headphonePct(this)}% · alto-falante ${Prefs.speakerPct(this)}%)"
            else "Status: DESLIGADO",
            color = if (on) 0xFF2E7D32.toInt() else 0xFFC62828.toInt()
        )
    }

    private fun title(s: String) {
        root.addView(TextView(this).apply {
            text = s
            textSize = 24f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, 0, 0, dp(8))
        })
    }

    private fun section(s: String) {
        root.addView(TextView(this).apply {
            text = s
            textSize = 19f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, 0, 0, dp(4))
        })
    }

    private fun text(s: String, small: Boolean = false, color: Int = Color.DKGRAY) {
        root.addView(TextView(this).apply {
            text = s
            textSize = if (small) 13f else 16f
            setTextColor(color)
            setPadding(0, dp(2), 0, dp(2))
        })
    }

    private fun pinField(hint: String): EditText {
        val e = EditText(this).apply {
            this.hint = hint
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            filters = arrayOf(InputFilter.LengthFilter(8))
        }
        root.addView(e)
        return e
    }

    private fun button(s: String, onClick: () -> Unit) {
        root.addView(Button(this).apply {
            text = s
            isAllCaps = false
            setOnClickListener { onClick() }
        })
    }

    private fun space(dpH: Int) {
        root.addView(View(this), LinearLayout.LayoutParams(1, dp(dpH)))
    }

    // ------------------------------------------------------------------ utilidades

    private fun startGuard() {
        try {
            VolumeGuardService.start(this)
        } catch (e: Exception) {
            toast("Não foi possível iniciar o serviço: ${e.javaClass.simpleName}")
        }
    }

    private fun openAppSettings() {
        startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(Uri.parse("package:$packageName"))
        )
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
