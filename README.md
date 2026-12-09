# Limite de Volume

App Android de controle parental que **trava o volume de mídia** (vídeos, música, jogos) num teto definido pelo responsável. Mesmo que o volume seja colocado no máximo, ele volta na hora para o limite.

Feito para proteger a audição de um adolescente sem precisar ficar vigiando o volume.

<p align="center">
  <img src="docs/tela-configuracoes.png" width="300" alt="Tela de configurações">
  &nbsp;&nbsp;
  <img src="docs/tela-bloqueada.png" width="300" alt="Tela bloqueada por PIN">
</p>

> Pré-visualização interativa das telas: [`docs/preview.html`](docs/preview.html). Baixe o arquivo e abra no navegador.

## Tela

![Tela do app — criação do PIN e pré-visualização](screenshots/01-app.png)

## Recursos

- Limites separados para **fone / Bluetooth** e **alto-falante**, ajustáveis de **0 a 100%** (0% = mudo).
- **PIN** do responsável para abrir as configurações, com bloqueio de 60 s após 5 tentativas erradas.
- **Administrador do dispositivo**: o app não pode ser desinstalado sem antes desativar essa permissão.
- Reinicia sozinho ao ligar o celular e após atualizações.
- **Histórico** de eventos: limites alterados, PIN, desativação da proteção, reinícios.
- Sem internet, sem anúncios, sem bibliotecas externas. Android 8.0 (API 26) em diante.

## Como funciona

Um serviço em primeiro plano (`VolumeGuardService`) vigia o volume de mídia (`STREAM_MUSIC`):

1. reage na hora ao evento de mudança de volume do sistema (`android.media.VOLUME_CHANGED_ACTION`);
2. reage à conexão e desconexão de fones (`AudioDeviceCallback`);
3. confere de novo a cada 1,5 s, por segurança.

Se o volume passar do limite, o serviço aplica `setStreamVolume()` com o índice máximo permitido:

```
nível_máximo = floor(níveis_do_aparelho × limite% / 100)
```

## 1. Compilar (Android Studio)

1. Clone o repositório e abra a pasta no Android Studio (*File > Open*).
2. Aceite o *Gradle Sync*. Se o Studio sugerir atualizar o AGP ou o Gradle, pode aceitar.
3. Gere o APK em *Build > Build App Bundle(s) / APK(s) > Build APK(s)*.
4. O arquivo sai em `app/build/outputs/apk/debug/app-debug.apk`.

Pela linha de comando, use `gradlew assembleDebug` (Windows) ou `./gradlew assembleDebug`.

## 2. Instalar no Samsung do seu filho

1. **Desligue o Bloqueador automático** (One UI 6 ou superior): *Configurações > Segurança e privacidade > Bloqueador automático*. Ele impede a instalação fora da Play Store. Ligue de novo depois de instalar.
2. Instale o APK de uma destas formas:
   - por USB: `adb install app-debug.apk`;
   - ou copie o arquivo para o celular e abra pelo app *Meus Arquivos*, permitindo "instalar apps desconhecidos".
3. Abra o **Limite de Volume**:
   - crie o **PIN**;
   - permita as **notificações**;
   - toque em **Ativar proteção contra desinstalação** e confirme;
   - toque em **Liberar execução em segundo plano**;
   - ajuste os limites.
4. **Bateria (importante no Samsung)**, para o sistema não matar o serviço:
   - *Configurações > Apps > Limite de Volume > Bateria* → **Não restrito**;
   - *Configurações > Assistência do aparelho > Bateria > Limites de uso em segundo plano > Apps que nunca entram em suspensão* → adicione o Limite de Volume.
5. Teste: com o fone e sem o fone, aperte o volume até o máximo. Ele deve voltar ao limite.

## 3. Limitações (leia)

- **Forçar parada:** em *Configurações > Apps*, a opção "Forçar parada" continua disponível. Ela desliga o limitador até o celular ser reiniciado ou o app ser aberto de novo. Nenhum app comum consegue impedir isso; só o modo *Device Owner* consegue, e ele exige resetar o celular.
- **Desinstalar:** para desinstalar, é preciso primeiro desativar o app em *Administradores do dispositivo*. Essa desativação fica registrada no histórico, então confira o histórico de vez em quando.
- **Percentual não é decibel:** o nível sonoro real depende do fone. Fones mais sensíveis tocam mais alto no mesmo percentual. Ajuste ouvindo com o próprio fone dele.
- **Bluetooth:** uma caixa de som Bluetooth usa o limite de "fone / Bluetooth".
- **Complemento recomendado:** ative também o limitador nativo da Samsung em *Configurações > Sons e vibração > Volume > ⋮ > Limitador de volume de mídia*, com PIN. As duas camadas funcionam juntas.

## 4. Esqueci o PIN

1. *Configurações > Segurança e privacidade > Outras configurações de segurança > Apps de administração do dispositivo* → desative o Limite de Volume.
2. *Configurações > Apps > Limite de Volume > Armazenamento > Limpar dados*.
3. Abra o app e crie um PIN novo.

## Estrutura do código

| Arquivo | Função |
|---|---|
| `VolumeGuardService.kt` | Serviço em primeiro plano. Reage ao evento de mudança de volume e à conexão de fones, e verifica de novo a cada 1,5 s. |
| `AudioRoute.kt` | Detecta se há fone, USB ou Bluetooth conectado e calcula o índice máximo. |
| `Prefs.kt` | Guarda as configurações, o PIN (SHA-256 com sal) e o histórico. |
| `MainActivity.kt` | Telas de criar PIN, bloqueio e configurações (sem XML de layout). Limites ajustáveis de 0 a 100% (0% = mudo). |
| `AdminReceiver.kt` | Administrador do dispositivo (proteção contra desinstalação). |
| `BootReceiver.kt` | Reinicia o serviço ao ligar o celular e após atualizar o app. |

## Tecnologias

Kotlin · Android SDK 35 (target 34) · Android Gradle Plugin 8.7 · Gradle 8.10 · sem dependências externas.

## Licença

[MIT](LICENSE) © 2026 Edelvan Chagas
