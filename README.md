# LifeGrid — Your Life. One Connected Space.

Offline-first personal life operating system for Android. Kotlin + Jetpack Compose.
No account, no backend, no paid APIs, no ads. All data stays on device.

## Modules
Home dashboard (customisable widgets) · Tasks · Goals · Projects (list/board/timeline) ·
Calendar & daily planner · Habits & routines · Focus timer (countdown/Pomodoro/custom/open) ·
Personal finance (income/expense/transfer, budgets) · Notes & collections · Journal & memories ·
Reminders/notifications · Analytics from real records · Global search · Themes ·
PIN/biometric app lock · Backup/restore (JSON), export CSV + Markdown.

## Build
JDK 17, Android SDK 35.
```
./gradlew assembleDebug
./gradlew testDebugUnitTest
```
Package: in.lifegrid.app · minSdk 26 · targetSdk 35

## Data
App-private JSON store (atomic writes) with schema-versioned backup format.
Backup export/import validates before replacing data and keeps a pre-restore copy.
