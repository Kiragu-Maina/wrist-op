# WristOp: smartwatch notification filter for Android

**Stop your smartwatch buzzing for every notification.** WristOp is an open source Android app that sits between your phone and your watch and lets through only the alerts that matter: messages from a few VIP contacts, keyword matches in chosen WhatsApp and Telegram groups, server and production alerts through [ntfy](https://ntfy.sh), and "build done" pings from your terminal or AI coding agent.

It works with any watch whose companion app can mirror notifications per app, such as Xiaomi Smart Band and Mi Band (Mi Fitness), Amazfit (Zepp), Garmin (Garmin Connect), Fitbit, Samsung Galaxy Watch and Wear OS. It was built and tested with Mi Fitness on a Google Pixel.

![Platform: Android 10+](https://img.shields.io/badge/platform-Android%2010%2B-3ddc84)
![Language: Kotlin](https://img.shields.io/badge/language-Kotlin-7f52ff)
![UI: Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-4285f4)

## Contents

- [Why WristOp](#why-wristop)
- [How it works](#how-it-works)
- [Features](#features)
- [What reaches your wrist](#what-reaches-your-wrist)
- [Quick start](#quick-start)
- [Send alerts from a terminal, a server or an AI agent](#send-alerts-from-a-terminal-a-server-or-an-ai-agent)
- [Modes](#modes)
- [Architecture](#architecture)
- [Privacy](#privacy)
- [FAQ](#faq)
- [Build and test](#build-and-test)

## Why WristOp

Watch companion apps give you one switch per app. Turn WhatsApp on and you get every group chat. Turn it off and you miss the one person you need to hear from. The result is notification fatigue: the watch buzzes all day, so you stop looking at it.

WristOp replaces the per-app switch with a rules engine. Every alert has to pass one test:

> Does knowing this right now change what I do in the next 5 minutes?

If the answer is no, the alert stays on the phone and the watch stays quiet.

## How it works

1. In your watch companion app, turn notifications **off** for every app.
2. Turn them **on** for WristOp only. Keep the native incoming call alert on.
3. WristOp reads your phone notifications, applies your rules, and posts a short two-line alert of its own for each one that passes.

The watch mirrors WristOp and nothing else, so only filtered alerts reach your wrist. Your phone notifications are not changed or hidden.

## Features

- **VIP contacts.** One-to-one WhatsApp, WhatsApp Business and SMS messages get through only from the names you list.
- **Group and channel filters.** Pick a WhatsApp group or Telegram channel, then add include keywords and exclude words. Example: buzz for "down" or "new sale", never for the bot account.
- **Server alerts with ntfy.** Any server, cron job or script can page your watch with one `curl` call. No foreground service and no battery drain, because the ntfy app handles push delivery.
- **Agent and build pings.** Run `wrist-ping "Build done" "Check terminal"` when a long build, test run or AI coding agent (Claude Code, Codex, Cursor and others) finishes.
- **Scheduled nudges.** On-device reminders at set times, which fire even when your computer is asleep.
- **Daily budget.** Non-critical alerts are capped per day (6 by default), so the watch cannot become noisy again.
- **Duplicate protection.** A cooldown per source, plus a guard that ignores the re-posts chat apps send for the same unread message.
- **Focus, Normal and Sleep modes.** Switch from the app, a Quick Settings tile or a launcher shortcut.
- **Audit log.** See what was blocked and why, and how much of the daily budget is used.
- **Local only.** No account, no server of ours, no analytics.

## What reaches your wrist

WristOp blocks by default. An alert is delivered only if it lands in one of two lanes.

| Lane | Delivered in | Daily budget | Sources |
| --- | --- | --- | --- |
| **Critical** | Focus and Normal | No cap | VIP contacts, group filters set to critical, `wrist-ping --critical` |
| **Intentional** | Normal only | Capped (6 by default) | Group filters, scheduled nudges, `wrist-ping` |

Both lanes share the duplicate cooldown (5 minutes by default). Everything else is blocked and counted on the dashboard.

Alerts are rewritten to a pager format that reads at a glance on a small screen:

```text
[OPS] Database down
Check server logs
```

## Quick start

### 1. Install the app

Download the latest APK from the [Releases page](https://github.com/Kiragu-Maina/wrist-op/releases/latest) and open it on your phone. Android will ask you to allow installs from your browser or file manager. There is no Play Store listing yet.

Or build it from source. You need JDK 17 and the Android SDK.

```bash
git clone https://github.com/Kiragu-Maina/wrist-op.git
cd wrist-op/android
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

A build from source is signed with a different key from the released APK, so Android will not install one over the other. Uninstall first if you switch.

### 2. Grant access

Open WristOp and grant **Notification access** and **Post notifications**. Add your VIP contacts and any group filters.

### 3. Point your watch at WristOp

In your companion app (for example Mi Fitness, then Device, then App notifications), disable every app and enable only WristOp. Leave the incoming call alert on.

Use the test button in WristOp to check that the watch buzzes.

### 4. Optional: set up ntfy for remote alerts

Create a private, hard-to-guess topic:

```bash
mkdir -p ~/.config/wrist-op
cp cli/config.example.env ~/.config/wrist-op/config.env
echo "wristop-$(openssl rand -hex 12)"
```

Put the topic in `~/.config/wrist-op/config.env`, install the [ntfy Android app](https://ntfy.sh) and subscribe to the same topic. Keep ntfy switched off in your watch app. It is only the transport; WristOp decides what reaches the watch.

## Send alerts from a terminal, a server or an AI agent

`wrist-ping` is a small bash script with no dependencies beyond `curl`. It runs on macOS and Linux.

```bash
chmod +x cli/wrist-ping
ln -sf "$(pwd)/cli/wrist-ping" /usr/local/bin/wrist-ping

# Non-critical ping, counts toward the daily budget
wrist-ping "Build done" "Check terminal"

# Critical alert, gets through Focus mode and ignores the daily budget
wrist-ping --critical "Database down" "Check server logs"

# Custom tag shown on the watch
wrist-ping --tag deploy "Deploy finished" "Smoke test the site"
```

Ideas:

- Run it at the end of a long command: `make test; wrist-ping "Tests finished"`.
- Add it to a monitoring script or cron job on a VPS for uptime alerts.
- Call it from an AI coding agent hook so your watch taps you when the agent needs input.

Plain ntfy messages without the `wrist-ping` title format also work. High priority messages are treated as critical.

## Modes

| Mode | What gets through |
| --- | --- |
| **Focus** | Critical lane only |
| **Normal** | Critical lane, plus Intentional lane within the daily budget |
| **Sleep** | Nothing |

## Architecture

- `android/` is a native Kotlin and Jetpack Compose app. It has no foreground service.
  - `GatekeeperEngine`: the rules engine in pure Kotlin, with no Android dependencies. Modes, VIP matching, group filters, daily budget, cooldown and the pager format.
  - `RepostGuard`: ignores repeated posts of the same unread chat message.
  - `PhoneNotificationGatekeeper`: a `NotificationListenerService` that reads ntfy, WhatsApp, Telegram and SMS notifications and passes them to the engine.
  - `RoutineScheduler`: `AlarmManager` scheduling for daily nudges, restored after reboot.
  - `WristNotifier`: posts the filtered alert that the watch mirrors.
- `cli/` holds the bash tools: `wrist-ping`, and `x-harvest.sh`, an optional weekly script that collects recent git commits into a Markdown file as raw material for social posts.

## Privacy

- WristOp needs notification access to do its job. Notification content is processed on the phone and is never sent anywhere.
- The app makes no network requests of its own and has no analytics.
- Rules, counters and the audit log are stored in the app's private storage. The audit log keeps alert titles, not message bodies.
- If you use ntfy, your alert text passes through the ntfy server you choose. Use a random topic name, or self-host ntfy with a token.

## FAQ

**How do I get only important notifications on my Mi Band or Xiaomi Smart Band?**
In Mi Fitness, turn off app notifications for everything except WristOp, then set your VIP contacts and group filters in WristOp.

**Can I get WhatsApp notifications on my watch from only some contacts?**
Yes. Add those contacts as VIPs. One-to-one messages from anyone else are blocked, and group chats are blocked unless you add a group filter.

**Can I filter a WhatsApp group or Telegram channel by keyword?**
Yes. Add a group filter with include keywords, exclude words, or both.

**Does it need Wear OS?**
No. It runs on the phone, so it works with fitness bands and watches that only mirror phone notifications.

**Will it drain my battery?**
It has no foreground service and no polling. It runs only when a notification arrives or a scheduled nudge fires.

**Can I send a notification to my watch from a server or a script?**
Yes, with `wrist-ping` or any ntfy client.

**Does it work on iPhone?**
No. It depends on Android's notification listener API.

**Why did the same WhatsApp message buzz more than once?**
Chat apps re-post unread notifications when anything changes. WristOp tracks the newest message per chat and ignores those re-posts.

## Build and test

```bash
cd android
./gradlew testDebugUnitTest   # rules engine unit tests
./gradlew assembleDebug       # debug APK
./gradlew assembleRelease     # release APK, unsigned unless you set up a key
```

To sign release builds, create `~/.config/wrist-op/keystore.properties` with `storeFile`, `storePassword`, `keyAlias` and `keyPassword`, or point `WRISTOP_KEYSTORE_PROPERTIES` at such a file.

Requirements: JDK 17, Android SDK 35, Android 10 or newer on the phone.

Issues and pull requests are welcome.
