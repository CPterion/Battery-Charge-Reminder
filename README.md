# Battery Charge Reminder
A small Windows program written in Java that reminds you when to plug in or unplug your charger. It calls the Windows API directly through Java's Foreign Function & Memory (FFM) API, so there are no extra libraries needed.

## Features
- Notifies you to **plug in** when the battery is at or below a low threshold (default 25%) while on battery.
- Notifies you to **unplug** when the battery is at or above a high threshold (default 60%) while charging.
- Plays an .mp3 alert and repeats it every 45 seconds until the situation is resolved.
- Runs quietly from the system tray, with an **End reminder** menu.

## Requirements
- Windows 10 or newer
- Java 22 or newer

## Run
```
javaw --enable-native-access=ALL-UNNAMED BatteryChargeReminder.java
```
Close it by right-clicking the tray icon and selecting **End reminder**.

### Start on startup
Instead of manually running it everytime, you could do the following:
- Create a shortcut of `BatteryChargeReminder.java`. Rename it to however you like.
- Right-click on the created shortcut, then choose Properties.
- Put `javaw --enable-native-access=ALL-UNNAMED BatteryChargeReminder.java` in Target then press OK. Copy the shortcut file.
- Press `Win + R`, enter `shell:startup`. Paste the shortcut in that folder.

## Configuration
Edit the constants at the top of `BatteryChargeReminder.java`:

| Constant | Default | Description |
|---|---|---|
| `LOW_BATTERY` | `25` | Remind to plug in at or below this % (on battery) |
| `FULL_BATTERY` | `60` | Remind to unplug at or above this % (charging) |
| `CHECK_INTERVAL` | `5000` | How often the battery is checked in milliseconds |
| `REMINDER_INTERVAL` | `45000` | How often the alert sound repeats in milliseconds |
| `LOW_SOUND` | `low battery.mp3` | File name for the low battery alert |
| `FULL_SOUND` | `battery full.mp3` | File name for the full battery alert |

## Troubleshooting
- **No sound:** make sure the .mp3 files are in the folder the program is started from (the working directory), and that their names match `LOW_SOUND` and `FULL_SOUND`.
- **Warning about native access:** add `--enable-native-access=ALL-UNNAMED` to the command.
- **`UnsupportedClassVersionError` or compile errors about `java.lang.foreign`:** you are on a Java version older than 22.
- **No notifications:** the system tray may not be supported or notifications may be disabled in Windows (check Focus Assist / Do Not Disturb).
- **Duplicate notifications:** another copy is already running. Exit it from the tray before starting a new one.