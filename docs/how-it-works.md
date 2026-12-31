# How it works

This is a walk through the code, from "you opened an app" to "the pet gets sick" to the blanket. Open the files in this order and read the comment at the top of each one first. You do not have to understand every line.

## The three parts

| Folder | What it does | Needs a phone? |
|---|---|---|
| [`health/`](../health/src/main/kotlin/dev/phonepet/health) | The rules. Minutes go in, "sick" comes out. | No |
| [`bunny/`](../bunny/src/main/kotlin/dev/phonepet) | The body. "Sick" goes in, and it works out where the ears, eyes and paws are. | No |
| [`app/`](../app/src/main/kotlin/dev/phonepet) | Everything Android: reading app time, drawing, screens, the widget, the blanket. | Yes |

The first two are plain Kotlin, so their tests run in seconds on a computer.

## 1. You open an app

Android writes down every time an app is opened or closed. Phone Pet only reads that list.

1. [`PhoneUsage.kt`](../app/src/main/kotlin/dev/phonepet/data/PhoneUsage.kt) asks Android for the list and turns each entry into a small `UsageEvent`: a time, what happened, and which app.
2. [`Sessions.kt`](../health/src/main/kotlin/dev/phonepet/health/Sessions.kt) turns those into sessions: "from 16:02 to 16:20 you were in one of your picked apps".

What you picked and your limit are saved by [`Choices.kt`](../app/src/main/kotlin/dev/phonepet/data/Choices.kt).

## 2. The pet gets sick

[`PetHealth.kt`](../health/src/main/kotlin/dev/phonepet/health/PetHealth.kt) holds the rules. It keeps one number, the **strain**. Every minute in your picked apps adds a minute, and time away takes some off again. Then it compares the strain with your limit:

| Strain, with a 60 minute limit | The pet is |
|---|---|
| less than 45 minutes | `HEALTHY` |
| from 45 minutes | `TIRED` |
| from 60 minutes | `SICK` |
| from 90 minutes | `VERY_SICK` |

The strain is never saved. It is worked out again from Android's list every time, so it cannot get stuck on a wrong value.

The answer is a `Reading`. It is either `Known`, or `NotSure` when the app is not allowed to see the list.

## 3. The pet looks sick

1. [`Words.kt`](../app/src/main/kotlin/dev/phonepet/ui/Words.kt) turns the state into a `Mood` and picks the sentence that goes with it.
2. [`Mood.kt`](../bunny/src/main/kotlin/dev/phonepet/bunny/Mood.kt) says what each mood means for the body: how far the ears hang, how much the eyes close.
3. [`Spring.kt`](../bunny/src/main/kotlin/dev/phonepet/bunny/Spring.kt) is the trick behind all the movement, and it is tiny. A spring has a place where it is (`now`) and a place it wants to be (`to`). It swings there and overshoots a little, which is why the pet looks soft.
4. [`Bunny.kt`](../bunny/src/main/kotlin/dev/phonepet/bunny/Bunny.kt) is a body made of those springs. Every animal uses it, not only the bunny.
5. [`Move.kt`](../bunny/src/main/kotlin/dev/phonepet/bunny/Move.kt) lists what the pet can do, like `YAWN` or `SNEEZE`. The movements are in [`IdleMoves.kt`](../bunny/src/main/kotlin/dev/phonepet/bunny/IdleMoves.kt) (by itself) and [`TouchMoves.kt`](../bunny/src/main/kotlin/dev/phonepet/bunny/TouchMoves.kt) (when you touch it).
6. [`PetPainter.kt`](../app/src/main/kotlin/dev/phonepet/ui/PetPainter.kt) looks at the body and draws it, with [`PetFace.kt`](../app/src/main/kotlin/dev/phonepet/ui/PetFace.kt) for the face and [`PetClothes.kt`](../app/src/main/kotlin/dev/phonepet/ui/PetClothes.kt) for scarves and blankets. The wobbly pencil line is made in [`Pencil.kt`](../app/src/main/kotlin/dev/phonepet/ui/Pencil.kt).

For every picture on the screen, the app does two things: it lets the body move on by a tiny bit of time (`step`), and then it draws it (`draw`). You can see this loop in [`Pet.kt`](../app/src/main/kotlin/dev/phonepet/ui/Pet.kt).

To change what an animal looks like, or to add your own, read [Make a pet](make-a-pet.md).

## 4. The screens

1. [`MainActivity.kt`](../app/src/main/kotlin/dev/phonepet/MainActivity.kt) is where Android starts the app.
2. [`PhonePetApp.kt`](../app/src/main/kotlin/dev/phonepet/PhonePetApp.kt) decides which page you see, and reads the pet again every minute.
3. [`Home.kt`](../app/src/main/kotlin/dev/phonepet/ui/Home.kt) is the first page. The others are next to it and end in `Page`, like [`LimitPage.kt`](../app/src/main/kotlin/dev/phonepet/ui/LimitPage.kt).
4. [`Scene.kt`](../app/src/main/kotlin/dev/phonepet/ui/Scene.kt) puts the meadow and the weather behind the pet.

All the words are in [`strings.xml`](../app/src/main/res/values/strings.xml).

## 5. The timer and the blanket

This part runs while you are in another app, and only if you turned it on.

1. [`PeekService.kt`](../app/src/main/kotlin/dev/phonepet/peek/PeekService.kt) is a service: a part of an app that keeps running without a screen. Every two seconds it looks which app is open.
2. If it is one of your picked apps, it shows the small pet with the clock, [`TimerPetView.kt`](../app/src/main/kotlin/dev/phonepet/peek/TimerPetView.kt).
3. When your time is up, [`LimitCall.kt`](../health/src/main/kotlin/dev/phonepet/health/LimitCall.kt) decides if the blanket is due: at the limit, after every 10 minutes more, or when your "5 more minutes" are over.
4. [`Bedtime.kt`](../bunny/src/main/kotlin/dev/phonepet/bunny/Bedtime.kt) is the story of the blanket: the pet comes up, yawns, pulls, and pulls back when you pull.
5. [`BedtimeView.kt`](../app/src/main/kotlin/dev/phonepet/peek/BedtimeView.kt) puts it over the screen and passes on your touches. [`BedPainter.kt`](../app/src/main/kotlin/dev/phonepet/ui/BedPainter.kt) draws it.

Twice a second `PeekService` also checks that you are still in the app, and four times a second that there is no call or alarm. If there is, or if anything goes wrong, the blanket goes away.

## 6. The rest

- The widget: [`PetWidget.kt`](../app/src/main/kotlin/dev/phonepet/widget/PetWidget.kt)
- The diary: [`Diary.kt`](../health/src/main/kotlin/dev/phonepet/health/Diary.kt) for the rules, [`DayNotes.kt`](../app/src/main/kotlin/dev/phonepet/data/DayNotes.kt) for saving, [`WeekPicture.kt`](../app/src/main/kotlin/dev/phonepet/week/WeekPicture.kt) for the picture
- The sounds: [`Notes.kt`](../app/src/main/kotlin/dev/phonepet/data/Notes.kt) works them out with sine waves
- The squeaky voice: [`Echo.kt`](../app/src/main/kotlin/dev/phonepet/data/Echo.kt)

## Try it: a pet that gets tired sooner

Now the pet gets tired after three quarters of your limit: 45 minutes of 60. Let us make it 39 minutes.

**1. Find the rule.** In [`PetHealth.kt`](../health/src/main/kotlin/dev/phonepet/health/PetHealth.kt), look for `TIRED`:

```kotlin
private const val TIRED = 0.75
```

**2. Change the number.**

```kotlin
private const val TIRED = 0.65
```

**3. Run the tests for the rules.**

```bash
./gradlew :health:test
```

One test fails, and that is right. It still expects the old rule:

```text
PetHealthTest > it gets worse step by step FAILED
```

**4. Tell the tests about the new rule.** Open [`PetHealthTest.kt`](../health/src/test/kotlin/dev/phonepet/health/PetHealthTest.kt) and find that test. It says the pet is fine at 44 minutes and tired at 45. Change those two numbers:

```kotlin
38L to HEALTHY,
39L to TIRED, 59L to TIRED,
```

Run the tests again. Now they all pass.

If you try a bigger change, like `0.5`, more tests fail, because other rules lean on this number too. Read each one before you change it: sometimes the test is right and the new number is not.

**5. Look at it.** Build the app and put it on a phone or an emulator:

```bash
./gradlew :app:installDebug
```

If you have the downloaded version of Phone Pet on that phone, Android will not install yours over it, and uninstalling deletes your pet's diary. An emulator is safer for trying things out.

With a limit of 60 minutes, the pet now gets sleepy from 39 minutes on. Three places still tell people the old rule: the comment above `PetHealth`, the table in the README, and `about_feel` in `strings.xml`. A finished change fixes those too.

## More small things to change

| Change | Where |
|---|---|
| The colour of the big blanket | `CLOTH` in `BedPainter.kt` |
| How often the blanket comes back | `EVERY` in `LimitCall.kt` |
| How long the pet waves | the times in `wave` in `IdleMoves.kt` |
| Any sentence in the app | `strings.xml` |

The tests in `bunny/` compare exact poses. If you change a movement on purpose, some of them will fail, and that is fine: they are there to catch changes nobody meant to make.
