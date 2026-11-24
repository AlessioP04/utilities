# Utilities

Una "cassetta degli attrezzi" per Android: piccoli strumenti comodi, raccolti in un'app leggera
(circa 5 MB). Nella home tieni solo quelli che usi; i nuovi arrivano con gli aggiornamenti e li aggiungi
se ti servono. Le idee per i prossimi sono in [IDEE.md](IDEE.md).

## Strumenti

### Scarica video

Video e musica da YouTube, salvati sul telefono.

- **Dall'app YouTube**: tocca *Condividi* sotto il video e scegli *Utilities*. Compare un pannello sopra
  YouTube, senza uscire dall'app: scegli la qualità e tocca *Scarica*. Il download continua in
  background, con l'avanzamento nelle notifiche.
- **Dall'app**: incolla il link (anche dentro un testo più lungo: il link si trova da solo).
- **Video**: tutte le qualità offerte da YouTube, fino al 4K. Fino al 1080p esce un MP4 (H.264 + AAC), che si
  apre ovunque; oltre, un WebM (VP9 + Opus), il formato in cui YouTube li fornisce.
- **Solo audio**: *Massima compatibilità* (M4A, AAC 128 kbps) o *Qualità migliore* (Opus 160 kbps).
- I video finiscono in **galleria** (album *Utilities*, cartella `Movies/Utilities`), gli audio in
  `Music/Utilities`. Nell'app trovi l'elenco dei file scaricati, con condivisione ed eliminazione.
- L'app ricorda le ultime scelte (video o audio, qualità preferita).

Veloce per costruzione: i flussi si scaricano a blocchi in parallelo, e audio e video si uniscono senza
ricodificare, copiando i dati (un video 1080p di 3 minuti si completa in meno di un secondo dopo il download).

Le dirette in corso, i video privati, quelli vietati ai minori e i contenuti a pagamento non si possono scaricare.

### Testo da foto

Riconosce il testo in una foto, sul telefono (le immagini non vengono inviate a nessuno).

- **Scatta una foto**, **scegli dalla galleria** oppure **condividi** un'immagine o uno screenshot con Utilities.
- Sulla foto compaiono i riquadri del testo trovato: toccali per copiare solo una parte.
- *Testo continuo* riunisce le righe in paragrafi (anche le parole spezzate col trattino), comodo per libri e
  documenti; *Righe come nella foto* mantiene l'impaginazione.
- Il modello di riconoscimento lo forniscono i Google Play services: la prima volta si scarica (pochi MB),
  poi funziona anche offline. Riconosce l'alfabeto latino (italiano, inglese, francese, spagnolo, tedesco…).

## Installazione e aggiornamenti

Scarica `utilities-X.Y.Z.apk` dall'ultima [Release](https://github.com/AlessioP04/utilities/releases/latest)
e aprilo (serve consentire l'installazione da origini sconosciute al browser). Play Protect potrebbe proporre
una scansione: l'app risulta sicura.

All'apertura l'app controlla su GitHub se c'è una versione nuova (al massimo ogni 6 ore) e in quel caso mostra
un banner: *Scarica* apre il download, e l'APK si installa sopra quello attuale senza perdere niente.

**Motore YouTube sempre aggiornato**: YouTube cambia spesso e i downloader smettono di funzionare finché non
vengono corretti. Le correzioni arrivano in [NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor),
il motore usato dall'app: ogni giorno un workflow controlla se ne è uscita una nuova versione e, se tutto
compila, pubblica da solo una nuova release dell'app. Basta aggiornare quando compare il banner.

### Permessi

| Permesso | Serve per | Se lo neghi |
|---|---|---|
| Notifiche | vedere l'avanzamento dei download fuori dall'app | i download funzionano lo stesso |

Nient'altro: per salvare in galleria e scegliere foto non servono permessi, e la fotocamera la usa l'app di
sistema.

## Sviluppo

Android nativo in Kotlin e Jetpack Compose, minimo Android 10. Il progetto Gradle è in `android/`:

| Modulo | Contenuto |
|---|---|
| `app` | home, scelta degli strumenti, condivisioni, aggiornamenti |
| `core` | interfaccia `Tool`, catalogo, grafica comune (tema, icone, componenti), lavori in background con notifica |
| `youtube` | *Scarica video*: NewPipeExtractor, download a blocchi, unione MP4/WebM/Ogg senza ricodifica |
| `ocr` | *Testo da foto*: ML Kit (versione dei Play services) |

**Aggiungere uno strumento**: nuovo modulo libreria che dipende da `:core` e implementa `Tool`; una voce in
`Catalog` (core: nome, descrizione, icona, colori) e una in `Tools` (app: come crearlo); il modulo tra le
dipendenze di `app`. Comparirà nel catalogo come novità.

> Perché non moduli scaricabili dall'app? Si può fare (APK divisi installati dall'app stessa), ed era stato
> realizzato e provato: ma un'app che scarica e installa codice da internet è lo schema tipico dei malware, e
> Google Play Protect la blocca come "dannosa". Con un unico APK leggero la stessa app risulta sicura.

Comandi (da `android/`):

```
./gradlew testDebugUnitTest lintDebug assembleDebug   # test, controlli, APK di prova
./gradlew assembleRelease                             # APK firmato (serve keystore.properties)
```

### Pubblicare una versione

```
git tag v0.2.0
git push origin v0.2.0
```

Il workflow *Release app* compila, firma e pubblica `utilities-0.2.0.apk`. La versione viene dal tag
(`versionCode` = major·10000 + minor·100 + patch).

**Chiave di firma**: `../utilities-firma/` (fuori dal repo, con `LEGGIMI.txt`); la stessa è nei secret del repo
(`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`). Va conservata: senza, gli
aggiornamenti non si installano sopra la versione esistente.

## Licenza

GPLv3 (necessaria perché l'app usa NewPipeExtractor, anch'esso GPLv3). Vedi [LICENSE](LICENSE).
