# PDF Viewer

A tiny PDF viewer for Android, written in Kotlin with Material 3.

It has no launcher icon to tap: open a PDF from any app and pick **PDF Viewer**. Back takes you to where you were.

## Features

- Pinch to zoom out for several pages at once, or in for single words; double tap to zoom
- Draggable scroll handle with a page counter
- Top bar that gets out of the way while you read
- Search, send, download and print
- Material 3 Expressive, with your wallpaper colours on Android 12 and newer
- Black background for OLED screens

## Privacy

No permissions, no internet access, no telemetry. No history, no recent files, no saved reading position. A copy is only kept if you tap **Download**.

## Requirements

Android 10 or newer, on an ARM device. Pages are drawn by the system; search uses a bundled [PDFium](https://pdfium.googlesource.com/pdfium/), through [PdfiumAndroidKt](https://github.com/johngray1965/PdfiumAndroidKt).

Password protected PDFs are not supported.

## Build

```sh
./gradlew assembleRelease
```

The APK is written to `build/outputs/apk/release/`. It is minified with R8 and signed with the local debug key; use your own key to distribute it.

## License

[GPL-3.0](LICENSE)
