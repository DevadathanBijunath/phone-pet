# Make a pet

![Bunny, cat and frog](pets.png)

A pet is one small Kotlin file of numbers. You do not have to draw or animate anything: the jumping, yawning, sneezing and getting better come for free.

## 1. Copy the cat

Copy [`Cat.kt`](../bunny/src/main/kotlin/dev/phonepet/pets/Cat.kt) to a new file in the same folder, for example `Fox.kt`. Change `CAT` to `FOX`, the `id` to `"fox"` and the `name` to `"Fox"`.

Then add it to the list at the bottom of [`Species.kt`](../bunny/src/main/kotlin/dev/phonepet/pets/Species.kt):

```kotlin
val ALL_PETS: List<Species> = listOf(BUNNY, CAT, FROG, FOX)
```

It now shows up in the app under **My pet**.

## 2. Change the shape

The pet stands on `y = 0`, in the middle at `x = 0`. **Up is negative**, so the top of the head is about `-250`. The body is about 300 wide.

A shape is a list of corners, `x, y, x, y, ...`. The pencil draws a smooth line through them.

| What | How |
|---|---|
| `body` | 6 to 18 corners. Start at the top and go round **clockwise**. |
| `patch` | An area in the second colour, like a tummy. Go round the **other way**. It may stick out of the body in one place and is cut off there. |
| `ears` | `length` 1 is a bunny ear, .5 a cat ear. `width` is half the width at six places from head to tip. `droop` is how far they fall when the pet is sick. Leave `ears` out for none. |
| `stripes` | Short lines: from x, y to x, y. |
| `tail` | `NONE`, `PUFF` or `LONG`. |
| `eyeBumps` | Bumps the eyes sit on, like a frog has. |
| `top` | Where hats sit. Use the height of the head. |

## 3. Pick colours

Each `Coat` is a name, the fur, the second colour and, if you like, the pink of the cheeks. The first one is what people see first. Light and warm colours look best with the blue pencil.

## 4. Check it

```bash
./gradlew :bunny:test :app:assembleDebug
```

The test tells you if a shape goes round the wrong way or has too many corners. Then look at it in the app, in light and dark, and with a scarf on.

## 5. Send it

Open a pull request with your file and a screenshot. Please draw your own idea, not a character from a game, film or brand.
