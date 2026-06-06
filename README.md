# AndroidIDE

A mobile-first IDE for Android, built with Kotlin and Jetpack Compose.

## Features

- 📝 **Code Editor** — Syntax highlighting for Kotlin, Java, XML and more
- 📁 **File Tree** — Browse and manage your project files
- 🤖 **AI Agent** — Gemini-powered coding assistant that can create, edit, and build your projects autonomously
- 🖥️ **Terminal** — Built-in terminal with Termux integration
- 🔀 **Git Integration** — Commit, push, pull and branch management
- ⚙️ **Settings** — API key management, workspace configuration, SSH keys

## Requirements

- Android 8.0+ (API 26+)
- [Termux](https://f-droid.org/packages/com.termux/) (F-Droid) for build support
- OpenJDK-17 via Termux (`pkg install openjdk-17`)

## Setup

1. Install Termux from F-Droid
2. Open Termux and run: `pkg install openjdk-17`
3. Install AndroidIDE APK
4. Open AndroidIDE → Settings → Add your Gemini API key
5. Set your workspace path in Settings

## AI Models Supported

- `gemini-2.5-flash-lite-preview`
- `gemini-2.5-flash-preview-05-20`

## Build

```bash
git clone https://github.com/ceyhunmammadov9599-tech/androidide.git
cd androidide
./gradlew assembleDebug
```

## Contributing

Pull requests are welcome! Please open an issue first to discuss what you'd like to change.

## License

MIT License — see [LICENSE](LICENSE) for details.
