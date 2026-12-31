# Phone Pet

![The bunny closes its eyes when stroked, then is picked up, thrown, tumbles, and slides when the phone is tipped](docs/play.gif)

A small bunny that lives on your phone. You pick the apps you scroll too much and a daily limit. When you spend a long time in them, its ears droop and it gets sick. Take a break and it gets better.

When your time is up, it tucks the app into bed:

![The timer reaches zero, the bunny comes up yawning and pulls a red blanket over the app. A small tug on the blanket is lost, a long pull wins, and Good night turns the sky dark](docs/blanket.gif)

- **You can play with it.** Feed it, keep a ball in the air together, or talk and it says it back in a squeaky voice. Its nose, tummy, ears and feet all feel different. Pick it up and throw it, and it tumbles and bounces off the sides. Tip the phone and it slides. Shake it and it gets dizzy. Stroke it and it closes its eyes.
- **It has a place to live.** The sky follows your clock, with a sun, a moon and stars. When the pet is sick, it rains.
- **It always gets better.** No dying, no points to lose, no telling off.
- **It lives on your home screen.** A widget shows the pet and the time you have left.
- **It keeps the time in your apps.** Turn it on, and the pet sits at the bottom of the apps you picked with a running clock. Drag it anywhere, tap it to play, or flick it away.
- **It tucks your app into bed.** At your limit the pet comes up, yawns and pulls a blanket over the app you are in. Tap **Good night** and it falls asleep, and you are back on your home screen. Tap **5 more minutes**, or pull the blanket all the way down and win them. Let go too early and the pet pulls it back up.
- **It comes back, but it never traps you.** After "5 more minutes" the pet is back when you have used the app for 5 more. If you go on without asking for them, it comes every 10 minutes. Home and Back always work, and the blanket makes room for calls, alarms and the lock screen.
- **It keeps a diary.** Your week as one small picture you can share. It never shows which apps you used.
- **It gets presents.** A scarf, a flower, a crown: one for every few good days. A bad day takes nothing away.
- **It can be your own.** Pick a bunny, a cat or a frog, or [make a new pet](docs/make-a-pet.md).
- **It is private.** The app has no internet permission, so it cannot send anything anywhere. No account, no ads, no tracking.
- **It is honest.** If it cannot see your app time, it says so instead of guessing.

## Download

**[Get the latest version](https://github.com/DevadathanBijunath/phone-pet/releases/latest)**, for Android 8.0 and newer. It is free. It has been used on one real phone so far, a Samsung Galaxy M31, so please [say so](https://github.com/DevadathanBijunath/phone-pet/issues) if something looks wrong on yours.

1. On your phone, open the link above and tap the file ending in `.apk`.
2. Open the file. Android warns you about apps from outside the Play Store and asks you to allow your browser to install them. You can switch that off again afterwards. Play Protect may also offer to scan the app.
3. Open Phone Pet, pick your apps and turn on **Usage access** when it asks.
4. If Android says the setting is restricted, open **Settings > Apps > Phone Pet**, tap the three dots at the top, choose **Allow restricted settings**, and try again. "Appear on top" may need the same step.

To update, install the newer file over the old one. Your pet and diary stay. The app has no internet access, so it cannot tell you about new versions. If you built the app yourself, Android will not install the download over it: the two are signed with different keys, and uninstalling deletes your pet's diary.

![Bunny, cat and frog in all their moods](docs/pets.png)

![A bunny waves, gets sleepy, gets sick under a blanket, and then jumps for joy](docs/pet.gif)

## How the pet feels

| Pet | When, with a one hour limit |
|---|---|
| Healthy, ears up | under 45 minutes |
| Sleepy | from 45 minutes |
| Sick | from 1 hour |
| Tucked up in bed | from 1 hour 30 minutes |
| Asleep | at night (23:00 to 07:00) when you leave your apps alone |

After five minutes away it starts to recover, about 15 minutes' worth for each hour away at this limit. Food and games are only for fun and do not make it healthier. Past the limit it cannot get fully well on the same day, but a night's rest puts it right. Midnight starts a new count without wiping away a late night.

The rules are in [`PetHealth.kt`](health/src/main/kotlin/dev/phonepet/health/PetHealth.kt). They are worked out from the phone's own history each time and never saved, so restarts, clock changes and a new limit cannot leave the pet stuck.

## How it moves

The bunny is not a video or a set of pictures. Its body is a handful of springs and each ear is a chain of six joints, so ears swing by themselves when it jumps and fold when it lands. Tap it to boop it, stretch it, throw it, or move a finger around and it watches. The tilt sensor is only read while the pet is on the screen. If you turned animations off in Android's settings, it stays calm: no idle movements and no wobbling lines.

The movement is in [`bunny/`](bunny/src/main/kotlin/dev/phonepet/bunny) and the pencil drawing in [`PetPainter.kt`](app/src/main/kotlin/dev/phonepet/ui/PetPainter.kt). The tests compare 68 exact poses.

To read the code from the start, or to change something yourself, see [How it works](docs/how-it-works.md).

## What it asks for

| Permission | Why |
|---|---|
| Usage access | To see which apps are open and for how long. Needed. |
| Appear on top | Only for the timer in your apps and for the blanket when your time is up. Off until you turn it on. |
| Microphone | Only for Talk. Asked the first time you tap it. What it hears is played back and forgotten, never saved. |
| Run in the background and start with the phone | Only for the timer in your apps. Android gives these without asking, and they are not used while the timer is off. |

It has no internet permission, and it cannot see what is on your screen. Your choices and one short note a day are saved on your phone and nowhere else. Uninstalling the app deletes them.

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
./gradlew :health:test :bunny:test :app:testDebugUnitTest :app:lintDebug
```

## What is where

| Folder | What it holds |
|---|---|
| `health/` | The pet's rules and their tests. Plain Kotlin, no Android. |
| `app/` | The screens, the widget, and the code that reads app time. |
| `bunny/` | How the pets move and what they look like, with tests. Plain Kotlin, no Android. |
| `docs/` | [How it works](docs/how-it-works.md), [how to make a pet](docs/make-a-pet.md), and the pictures for this page. |

## Good to know

- **The widget is not live.** It asks to update every 15 minutes, the shortest gap Android allows. Android may wait longer, for example when the battery is low or the phone is asleep. The widget shows the time of its last update; tap that time to update it.
- **Usage access** is switched on by hand in Android settings. If you installed the APK yourself, newer Android versions may first ask you to "Allow restricted settings" on the app's info page.
- **The timer uses some battery.** It checks which app is open every few seconds while the screen is on, and does nothing while it is off. Android shows a small notification while it is on.
- **The diary can have gaps.** Android forgets the details after a few days, so a day is only written down if the widget or the app ran soon after.
- **Picture-in-picture video** is not counted, because Android reports the app as paused.
- Android keeps detailed app history for only a few days. The pet needs just today and yesterday.

## Support it

Phone Pet is free and stays free. If you like it, you can [buy me a coffee](https://buymeacoffee.com/devadathanb) or [sponsor me on GitHub](https://github.com/sponsors/DevadathanBijunath).

## Licence

[MIT](LICENSE)
