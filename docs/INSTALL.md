# Installazione

## Requisiti

- Telefono o tablet con **Android 11** o successivo.
- Circa 1 MB di spazio per l'app, più lo spazio per le catture.

## 1. Scarica l'APK

Dalla pagina [Releases](https://github.com/GinusWorksHub/ginus-longshot/releases/latest) scarica `GinusLongShot_v1.3.1.apk`.

## 2. Installa

**Dal telefono:** apri il file scaricato. Se Android lo chiede, consenti l'installazione da quella app (Chrome, File, …): *Impostazioni → App → Accesso speciale → Installa app sconosciute*.

**Dal PC** con il telefono collegato e il debug USB attivo:

```bash
adb install -r GinusLongShot_v1.3.1.apk
```

> L'APK pubblicato è firmato con un keystore di test di GinusWorks. Se in passato hai installato una versione firmata con un altro keystore, prima disinstallala: Android non aggiorna un'app con una firma diversa.

## 3. Attiva l'Accessibilità

Al primo avvio la schermata principale mostra «⚠ Accessibilità non attiva».

1. Tocca **Attiva**, poi **Apri impostazioni**.
2. Tocca «App installate» (o «Servizi scaricati») e scegli **Ginus LongShot**.
3. Attiva **Utilizza servizio** e conferma con **OK**.

Su **Android 13 e successivi**, con le app installate da APK l'opzione può essere grigia. Sblocca così: *Impostazioni → App → Ginus LongShot → ⋮ → Consenti impostazioni con restrizioni*, poi ripeti i passi.

I passi con le schermate sono nel [manuale](MANUALE.md#primo-avvio).

## Permessi e perché servono

| Permesso | A cosa serve |
| --- | --- |
| **Accessibilità** | Fare gli swipe dello scroll automatico e mostrare il pannellino dei comandi sopra le altre app. L'app **non legge** i contenuti delle altre app. |
| **Registrazione dello schermo** (MediaProjection) | Fotografare lo schermo durante la cattura. Android lo chiede ogni volta con «Avvia adesso». Niente audio, e nulla esce dal telefono. |
| `FOREGROUND_SERVICE` e `FOREGROUND_SERVICE_MEDIA_PROJECTION` | Tenere attiva la cattura mentre usi un'altra app. |
| `POST_NOTIFICATIONS` | La notifica fissa obbligatoria durante la cattura. |
| `INTERNET` | Solo per la **cattura da link**: il browser interno deve caricare la pagina. |
| `VIBRATE` | La doppia vibrazione a fine cattura e l'avviso in modo Manuale. |

## Ricompilare dai sorgenti

Il progetto **non usa Gradle**: si compila con `build.sh` e gli strumenti dell'SDK Android. Su Ubuntu o Debian:

```bash
sudo apt install aapt apksigner zipalign dalvik-exchange openjdk-21-jdk-headless zip
```

Serve anche il file `android-34.jar` della piattaforma Android 34 (dall'SDK Android: `platforms/android-34/android.jar`).

1. Copia `.env.example` come `.env` e metti i tuoi valori: il percorso di `android-34.jar`, il nome del keystore e la password. Il file `.env` **non va mai pubblicato** ed è già escluso da `.gitignore`.
2. Lancia:

   ```bash
   chmod +x build.sh
   ./build.sh
   ```

3. L'APK firmato è in `build/GinusLongShot.apk`.

Se il keystore indicato non esiste, `build.sh` ne crea uno nuovo. **Conservalo**: per aggiornare l'app sopra a una versione installata serve lo stesso keystore. Il keystore usato per l'APK della release non è pubblicato, quindi un APK compilato da te va installato al posto di quello ufficiale, dopo averlo disinstallato.

## Test della cucitura sul PC

Le classi in `core/` sono Java puro e si provano sul PC con una qualsiasi cattura lunga larga 1080 px (`pagina_lunga.png`, non inclusa):

```bash
javac -d /tmp/t app/src/main/java/it/ginusworks/longshot/core/*.java test/*.java
java -Xmx3g -Djava.awt.headless=true -cp /tmp/t StitchTest
java -Xmx3g -Djava.awt.headless=true -cp /tmp/t ChromeTest
java -Xmx6g -Djava.awt.headless=true -cp /tmp/t ComposerTest pagina_lunga.png
java -Xmx4g -Djava.awt.headless=true -cp /tmp/t ProbeTest pagina_lunga.png
java -Xmx6g -Djava.awt.headless=true -cp /tmp/t FastTest pagina_lunga.png
java -Xmx6g -Djava.awt.headless=true -cp /tmp/t StepTest pagina_lunga.png
```
