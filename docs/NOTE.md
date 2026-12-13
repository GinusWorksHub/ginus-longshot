# Note

## Limiti noti

- **App con schermo protetto** (banche, servizi video, alcune app aziendali): la cattura viene nera, perché Android non permette di fotografarle.
- **Sfondi uniformi con pochissimo testo**: l'aggancio fra due foto è più difficile. Lì il modo Auto è più affidabile del Manuale.
- **Contenuti animati** (video, GIF, pubblicità, caroselli) possono disturbare il calcolo dello spostamento.
- **Pagine che caricano mentre scorri**: con la modalità Speed le giunzioni possono sbagliare. Meglio la Precisa con un'attesa più lunga.
- **Cattura da link**: il browser interno non ha le tue sessioni, quindi le pagine che richiedono il login non si catturano. Usa la cattura dallo schermo.
- **Android 13+ con APK installati a mano**: l'Accessibilità va sbloccata con «Consenti impostazioni con restrizioni».
- Solo in **verticale** e solo scorrimento **verso il basso**.
- L'interfaccia è solo in **italiano**.

## Firma dell'APK

L'APK della release è firmato con un keystore di test di GinusWorks, che non è pubblicato. Chi ricompila dai sorgenti ottiene un APK con una firma diversa: per installarlo deve prima disinstallare quello ufficiale.

## Sviluppi futuri (idee)

- Interfaccia anche in inglese.
- Scorrimento orizzontale, per tabelle larghe.
- Test automatici con immagini d'esempio incluse nel repo.
- Compilazione automatica dell'APK con GitHub Actions.
