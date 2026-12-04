# UniversalSign Android – Projekt 0.2.1

UniversalSign ist ein Android-Prototyp für einfache sichtbare elektronische Unterschriften in PDF-Dateien.

## Funktionen
- PDF-Datei über den Dateiauswahldialog öffnen.
- PDF über Android „Teilen“ / „Öffnen mit“ an UniversalSign übergeben.
- Unterschrift mit Finger oder Tablet-Stift erfassen.
- Gezeichnete Striche direkt als Vektorkonturen in die erste PDF-Seite einbetten.
- Ergebnis als neue PDF-Datei über Androids Speicherdialog sichern.
- Keine separate PNG- oder JPG-Unterschriftsdatei.
- Temporäre Strichdaten werden nach dem Erzeugen des PDF-Ergebnisses verworfen.

## Ehrliche Funktionsgrenzen
- Die App kann nicht erkennen, wann irgendeine andere Android-App eine Unterschrift verlangt, und sie kann nicht beliebig in fremde Apps hineinschreiben. Android isoliert Apps voneinander.
- Für PDF gibt es einen eigenen Öffnen-/Teilen-Ablauf.
- Die Unterschrift wird in dieser Version auf der **ersten Seite an einer festgelegten Position im unteren Bereich** platziert. Freie Platzierung, PDF-Seitenvorschau und automatische Erkennung von Formular-Signaturfeldern sind noch nicht enthalten.
- Das Original-PDF wird nicht überschrieben; die App speichert eine neue unterschriebene PDF.
- Das Ergebnis ist eine sichtbare einfache elektronische Unterschrift. Es ist keine qualifizierte elektronische Signatur (QES), keine kryptografische PDF-Signatur und kein manipulationssicherer Identitätsnachweis.
- Die Unterschrift wird Bestandteil des PDF-Dokuments. Eine separate Signaturdatei wird nicht erstellt. Das ist nötig, damit die Unterschrift im fertigen Dokument sichtbar bleibt.

## APK ohne lokalen Android-Build
Dieses Projekt enthält einen GitHub-Actions-Workflow unter `.github/workflows/android-build.yml`.

1. ZIP entpacken.
2. Den Projektordner in ein neues GitHub-Repository hochladen.
3. Im Repository den Reiter **Actions** öffnen.
4. Den Workflow **Build UniversalSign APK** auswählen und **Run workflow** starten (oder auf `main`/`master` pushen).
5. Nach erfolgreichem Lauf unter **Artifacts** das Paket `UniversalSign-debug-apk` herunterladen.
6. Darin befindet sich `app-debug.apk`. Auf dem Android-Tablet installieren; Android kann eine Bestätigung für Installationen aus unbekannten Quellen verlangen.

## Lokaler Build
- Android Studio installieren: https://developer.android.com/studio
- Projektordner öffnen und Gradle synchronisieren.
- Build > Build Bundle(s) / APK(s) > Build APK(s).

## Technische Daten
- Android minSdk 26, targetSdk 35
- Kotlin
- PDFBox-Android 2.0.27.0
- Gradle 8.9 / Android Gradle Plugin 8.7.3
