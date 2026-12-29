# Phone Pet

![The pet in five states](docs/pet.png)

A small bunny that lives on your phone. You pick the apps you scroll too much and a daily limit. When you spend a long time in them, its ears droop and it gets sick. Take a break and it gets better.

- **It always gets better.** No dying, no points to lose, no telling off.
- **It lives on your home screen.** A widget shows the pet and the time you have left.
- **It is private.** The app has no internet permission, so it cannot send anything anywhere. No account, no ads, no tracking.
- **It is honest.** If it cannot see your app time, it says so instead of guessing.

For Android 8.0 and newer.

## How the pet feels

| Pet | When, with a one hour limit |
|---|---|
| Healthy, ears up | under 45 minutes |
| Sleepy | from 45 minutes |
| Sick | from 1 hour |
| Tucked up in bed | from 1 hour 30 minutes |
| Asleep | at night (23:00 to 07:00) when you leave your apps alone |

After five minutes away it starts to recover, about 15 minutes' worth for each hour away at this limit. Past the limit it cannot get fully well on the same day, but a night's rest puts it right. Midnight starts a new count without wiping away a late night.

The rules are in [`PetHealth.kt`](health/src/main/kotlin/dev/phonepet/health/PetHealth.kt). They are worked out from the phone's own history each time and never saved, so restarts, clock changes and a new limit cannot leave the pet stuck.

## How it moves

The bunny is not a video or a set of pictures. Its body is a handful of springs and each ear is a chain of six joints, so ears swing by themselves when it jumps and fold when it lands. Tap it to boop it, pull it and let go, or move a finger around and it watches. If you turned animations off in Android's settings, it stays calm: no idle movements and no wobbling lines.

The movement is in [`bunny/`](bunny/src/main/kotlin/dev/phonepet/bunny) and the pencil drawing in [`BunnyPainter.kt`](app/src/main/kotlin/dev/phonepet/ui/BunnyPainter.kt). The tests compare 68 exact poses.

## Build it

You need JDK 21 and the Android SDK with platform 37.

1. Tell Gradle where the SDK is, either with `ANDROID_HOME` or a `local.properties` file containing `sdk.dir=/path/to/sdk`.
2. Build:

```bash
./gradlew :app:assembleDebug
```

The app is then at `app/build/outputs/apk/debug/app-debug.apk`.

Debug builds are slow by nature. To feel the real speed, build `:app:assembleFast` instead: the release build, signed with your debug key.

Run the tests and checks:

```bash
./gradlew :health:test :bunny:test :app:lintDebug
```

## What is where

| Folder | What it holds |
|---|---|
| `health/` | The pet's rules and their tests. Plain Kotlin, no Android. |
| `app/` | The screens, the widget, and the code that reads app time. |
| `bunny/` | How the pet moves, and its tests. Plain Kotlin, no Android. |
| `docs/` | Pictures for this page. |

## Good to know

- **The widget is not live.** It asks to update every 15 minutes, the shortest gap Android allows. Android may wait longer, for example when the battery is low or the phone is asleep. The widget shows the time of its last update; tap that time to update it.
- **Usage access** is switched on by hand in Android settings. If you installed the APK yourself, newer Android versions may first ask you to "Allow restricted settings" on the app's info page.
- **Picture-in-picture video** is not counted, because Android reports the app as paused.
- Android keeps detailed app history for only a few days. The pet needs just today and yesterday.

## Licence

[MIT](LICENSE)
