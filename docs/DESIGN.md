# App design (TaleemERP mobile)

The approved design is the prototype that came with `TaleemERP_App_Brief_v2.md`. It is being built in steps; the shared parts live in `core/.../designsystem`.

| File | What is in it |
|---|---|
| `Theme.kt` | Colours (light and dark), fonts, type sizes, corners, `Dimens` |
| `Icons.kt` | `TkIcons` (the app's own icons), `IconTile`, `TwoToneIcon`, `Accent` |
| `Buttons.kt` | `Button`, `SoftButton`, `TextButton`, `PrimaryButton`, `FilterChip` |
| `Kit.kt` | Cards, dark header, status, chips, selector, attendance marks, inputs, titles |
| `Components.kt` | Photos, logo, loading placeholders, empty and error states |

Every token and part is drawn in the screenshots `D01…D05` (light, dark, small phone with 200% text, icons).

## Colour

**Colour must mean something.** No pastel blocks, and no different colour for each subject or card.

| Token | Light | Dark | In code |
|---|---|---|---|
| Page | `#F4F6FB` | `#0B1220` | `colorScheme.background` |
| Card | `#FFFFFF` | `#151F31` | `colorScheme.surface` |
| Text | `#101B2E` | `#EAF0F8` | `colorScheme.onSurface` |
| Muted text | `#5A6880` | `#9DABC0` | `colorScheme.onSurfaceVariant` |
| Divider (0.6 dp, 70%) | `#C3CCD9` | `#3B4A66` | `divider`, `RowDivider` |
| Green buttons | `#0B7A5C` | `#0F8867` | `button` |
| Green text and links | `#07604A` | `#5FE0B2` | `link`, `success` |
| Light green button | `#DDF3EA` | `#123B30` | `soft` |
| Header gradient, 160° | `#0D1B2E` → `#0E4A44` | `#060C16` → `#0A332E` | `Hero`, `DarkCard`, `heroGradient()` |
| Icon tile | `#F0F3F6` | `#1F2B41` | `tile` |
| Selector track / thumb | `#E6EAF1` / `#FFFFFF` | `#1A2438` / `#3A4966` | `selectorTrack`, `selectorThumb` |
| Red text | `#BE2B1E` | `#FF9C90` | `danger`, `colorScheme.error` |

(Names without `colorScheme` are in `LocalTaleemColors.current`.)

- **Status** is an 8 dp dot and plain text (`Pill`): good `#16A877`, attention `#F0A21B`, problem `#E5402F`, information `#3D74F0`. Only a problem colours the text.
- **Attendance marks** (`MarkTrack`): grey letters on a track, a solid thumb on the chosen one: green, red, gold (late, half day), blue. Nothing chosen, no thumb.
- In dark mode buttons and links are different greens, so use the app's `Button`, never Material's.
- Two boxes with the same colour must have the same text colour: Material finds the text colour by the colour of the box. `DesignTokensTest` checks this too.
- `DesignTokensTest` checks that every text colour can be read on every background (4.5:1). One exception comes from the approved palette: white on the dark-mode button green is 4.43:1.

## Icons

One style: 1.8 dp rounded lines with one filled part. Two ways to draw them:

- `Icon(TkIcons.Home, …)`: one colour, the filled part at 20%. For tabs, buttons, back.
- `IconTile(TkIcons.Home, accent = …)`: text-coloured lines, and the filled part in green (normal), gold (needs attention) or red (problem), moved by 1.4 dp.

34 icons come from the prototype. 32 more were drawn in the same style for things it does not show (camera, clock, box…). To add one, copy a line in `TkIcons`.

## Type

- **Inter** 400, 500, 600, 700. **Instrument Serif Italic** only for the accent words of the home banner.
- Large title 34 bold · section title 18 bold · row title 15.5 semibold · body 15 · small text 13.5 · tab label 11.5 · buttons 16 semibold · typed text 16.
- Headings have −0.024 em letter spacing. All text uses tabular numbers, so money, marks and times line up.
- Large titles grow only up to 120% with very large phone text (`titleScaled`), so a word never breaks in two.
- **The text fits the screen by itself** (`look/TextSize`). On a phone narrower than 360 dp the letters are up to 10% smaller, so a page looks the same there. The phone's own text setting counts up to 115% (95% on the narrowest phones). Who needs more chooses **Large** (130%) or **Largest** (160 to 200%, as the phone says) in Profile → Text size. A phone set to 130% or more is asked once, at the first start. `MainActivity.attachBaseContext` sets the size, so sheets and boxes have it too, and `TextSizes.apply` changes it while the app is open; screens read `LocalDensity.current.fontScale` as always.
- Labels in narrow tiles use `Modifier.wholeWords()`: a word that is too wide is drawn a little smaller instead of being broken in two.
- **Money never wraps and is never cut.** `Formats.money` puts a space that never breaks after "Rs", and an amount on its own is drawn with `MoneyText`: when the box is too narrow, the whole amount becomes a little smaller. A sentence with an amount in it uses `Modifier.wholeWords()`. Text that leaves the app (WhatsApp) goes through `Formats.plain`. Every screenshot test checks this (`assertAmountsWhole`), and `MoneyTest` checks five widths and four text sizes.
- **Space for the phone's own buttons, the camera hole and the keyboard is left once.** `ShellFrame` tells the screen inside it what the tab bar already covers (`consumeWindowInsets`), so `StickyBar`, `imePadding` and `navigationBarsPadding` work the same inside and outside the shell. A bar at the bottom adds no padding of its own around its button. `ScreenEdgesTest` checks three buttons, gestures, the keyboard, a phone turned sideways and a tablet.
- What is always on the screen stays small: text in `StickyBar` grows only up to 130%, so with very large phone text the list above it still has room. The register's totals are always one row.

## Shape and size

Cards 22 dp · sheet corners 28 dp · inputs 16 dp · buttons 54 dp high and fully rounded (`Dimens.Button`) · rows at least 66 dp (`Dimens.Row`) · side padding 16 dp · 14 dp between cards · touch targets at least 44 dp. The shadow under cards is very soft in light mode; dark mode has none.

A grouped card in a long list (`cardRows`) has a thin edge instead of a shadow, because a shadow cannot be drawn in pieces.

## Motion

All timings are in `Motion.kt`; a screen never has its own (`MotionRulesTest` reads the code). Only position, scale, rotation and alpha move, inside `graphicsLayer`. Everything can be interrupted. With animations turned off on the phone, screens change without movement.

| What happens | Use | Movement |
|---|---|---|
| A screen opens over another | `OpenOver` | Slides in from the right; the one under it moves 28% left and gets darker. Back is the reverse and follows the finger on Android's back gesture. |
| The app is started | `Intro` | 1.9 s: the name rises letter by letter, outlined school words slide out behind it, while the app loads underneath. A tap ends it. Not after a tapped notification, not on coming back to the app, not with animations turned off. |
| Another tab | `TabPages` | Fades in, scale 0.97 to 1. Each tab keeps its scroll position. |
| A button is pressed | `Button`, `pressable` | Scale 0.97. |
| A row or tappable card is pressed | `clickable`, `TCard(onClick)` | Only the background changes (`PressTint`). A card that is one big button: `TCard(button = true)`. |
| A sheet | `AppSheet(item, onClose)` | Rises with `Motion.sheet`; the page behind goes to 0.92 with round corners and follows the finger. `locked` while something is being sent. |
| First opening | `FirstOpening`, `part`, `parts`, `cardRows` | Up to 8 parts rise 16 dp, 30 ms apart. Once per screen, never while scrolling or on going back. A part that is there before the content is: `rises = false`. |
| A money total | `MoneyTotal` | Counts up in 0.7 s on the first opening. A refresh shows the new amount at once. |
| A payment is received | `PaidPage` | The page turns green from the end of the slide control, the tick is drawn, one ring. The buttons work at once. |
| A card shows more | `OpenedPart` | Is there at once and fades in; the height does not move. |

- Back returns to the screen (or the More menu) something was opened from. On a tab, Back goes to Home first, then leaves the app.
- A long list that arrives while its screen slides in waits for the end of the slide (`afterArriving`). A website page starts its web view then as well.
- Nothing moves without an end; grey blocks (`Skeleton`) stand still. The exceptions are loading circles and the soft pulse of the current lesson.
- The library behind `AppSheet` keeps its own timing (0.3 s) for the last bit after a sheet is dragged down and let go.

## Shared parts

Built once in `core/.../designsystem`, drawn in the screenshots `P01…P23` (light, dark, small phone with 200% text). A screen uses these and draws nothing of the kind itself.

| Part | Use | Notes |
|---|---|---|
| Large title page | `TitleFrame` (`LargeTitlePage`) | The 34 sp title scrolls away while the small one fades into the bar. The frame adds loading, offline, error, empty and pull to refresh. |
| Page with a dark header | `HeroFrame` (`HeroPage`) | The sheet scrolls over the header; the bar with the back button and the title stays, or `HomeBar` with who is signed in and the bell. White clock and battery. |
| Tab bar | `ShellFrame` (`FloatingTabBar`) | Floats above the phone's own buttons and leaves while a screen lies over the tabs. A page leaves `LocalPageBottom` free at its end (the list frames do); one with a button at its end is a `PageWithBar`. |
| The green + | `RoleNav.quickActions` | At most four things this person may do, and "All tools". Families and students have none; their last tab is More. |
| The way back | `LocalGoBack` | Every screen in an `OpenOver` has it; the page parts (`TitleFrame`, `HeroFrame`, `FormPage`, `PageBar`) show the button by themselves. |
| Choose one of a few | `Selector` | Slides for 2 to 6 short options, else a row of chips. |
| Row of a grouped card | `ListRow`, `ListDivider` | A long status or large text moves under the name instead of squeezing it. |
| Money that is received | `SlideToConfirm`, `Keypad`, `PaidPage` | See "Receiving money" below. |
| Attendance of one person | `MarkTrack` | Drawn, not built: a class has 40 of them. `fill` for five marks or whole words. |
| Big amount in a dark header | `HeroAmount`, `HeroButton`, `Ring` | The eye hides the totals of the page. |
| Money per month | `MonthChart` | Starts at zero. A tap or a finger moving sideways chooses a month. |
| A page to fill in, a button at the end | `FormPage`, `PageWithBar` | The button stands above the tab bar or the keyboard; what scrolls fades away behind it. |
| Status, action | `Pill`, `SmallAction` | A dot and plain text is a status; a solid dark button does something. |
| Number | `CountCard`, `DotFigures` | One number under its icon; two to four numbers beside each other, each with its dot. |
| Swipe | `SwipeRow` | The opened screen must offer the same actions. The screen reader gets them in its menu. |
| Ask first | `ConfirmBox` | Log out, reverse, reject, delete. Red unless `danger = false`. |
| "Saved", "Sent" | `Tell(told)`, `LocalMessages.current.show(Told(…))` | Told where the data is collected, not in a list that may be scrolled away; above an open sheet or box (`MessageWindow`). One at a time, long enough to read, read aloud. `ok = false` when it went wrong. |
| A school day | `Timeline`, `withFreeTime` | Worked out on the phone from the lesson times, once a minute. Ten minutes or more without a lesson are a thin row ("No class", "Free"): the website does not send breaks. On another day than today nothing is over or running. |
| How much of it | `Ring`, `Meter` | A ring on a header or card; a bar on a light card. A bar in a list stands still. |
| Home of any role | `HomeBar`, `HeroCard`, `HomeActions`, `CreamButton` | Who is signed in and the bell; the see-through card; at most four things done most; the light button on dark. |
| Which child | `ChildSwitcher` | Pills for two to four children, a card with a list for more, nothing for one. `onDark` on a dark header. |
| Student in a teacher's list | `RollNo`, `shapeFor` | The roll number instead of a picture. `shapeFor` decides once for the list whether the marks stand beside or under the name. |
| Choose one from a long list | `Picker` | Looks like a `TextInput`, opens a menu. |

- Every page has a large title, a dark header or a `PageBar` and draws behind the phone's clock itself.
- **Blur** (`Backdrop`, `frosted`): only the top bar and the tab bar, never in a row. Android 12L and newer with 6 GB memory or more (Android 12.0 does not renew the blur while the page scrolls, and cheaper phones scroll better without); every other phone gets the same bar at 96% solid. No library. A frosted bar that moves in a `graphicsLayer` passes that movement in `moves`: it is then drawn again in its new place. The bar over a dark header gets its colour only when the sheet reaches it.
- **Vibration** (`rememberHaptics`): a light tick for selectors, tabs, toggles and attendance marks, a firmer one when a payment has arrived. The phone's own setting decides whether it is felt.
- The pulse of the current lesson is the one movement without an end; it is gone when the lesson is not on the screen.
- **The lamp** (`LampLight`) comes on when the owner's Home opens, breathes four times and stays on; again when the app comes back to Home.

## Over the page

- **The internet** (`NetBar`, `NetHealth`): one slim bar at the upper edge, behind the clock and one line lower. Dark while there is no internet (it stays), amber when slow, light green when it is back. "Internet is back" is only said after the website has answered. Slow: a screen has waited 5 seconds.
- **A saved copy** is not told again on the page while the bar is there (`LocalNoInternet`). "Showing saved information" is only for a school's server that does not answer. When the internet is back, the open page asks again by itself.
- **A new version** (`UpdatePopup`): a floating card in the brand green; "Later" or a swipe up puts it away until there is a newer version, the next step, or "Check for updates". While it downloads it is a small capsule. With the app closed, `UpdateWorker` looks twice a day and sends one notification for each version.
- The update does not move the page under it. The bar does, by its one line, and only when the internet changes: a bar that stays must not cover a name or a button.
- **Notifications:** the status-bar icon is the TaleemERP mark in a disc. Every channel for messages from the school makes a banner; vivo, Oppo, Xiaomi and similar phones keep banners off until the person switches them on, so the profile says where.

## Receiving money

- One slide sends one payment. `SlideToConfirm` is locked from the end of the slide until the answer; `FeesController.receive` refuses a second one; and the school knows the payment by its key (`Idempotency-Key`).
- "Fee received" is shown only when the school has confirmed it. A refusal slides the control back and shows the reason.
- **A key belongs to one payment.** The school answers a key it knows with the receipt it gave before, whatever is in the request. So another student always gets a new key. After no answer, the same payment goes out under the same key; a changed one first looks whether the money has arrived.
- Left while a payment is on its way: the answer is told as a message on the next owner or office screen.
- With TalkBack on, the slide is an ordinary button ("Receive Rs 5,000").
- The typed amount pays the oldest invoices first (`spread`); each invoice can be changed below it. More than is due cannot be sent.

## Parents and teachers

- **"Ahmed is at school"** is said only from the day's attendance and until the last lesson is over; then "was at school today". A saved copy of an earlier day names that day (`whereabouts`, `dayNow`).
- **Homework to do** is work not handed in, sent back, or not checked as done (`toDo`). The website counts all homework that is not past, so with more than it sends along the home says "due", not "to do".
- **A shared result** is a text with what the school published, nothing else (`resultMessage`).
- **What a teacher typed is not lost.** Leaving marks or ticks that are not saved asks first; checking one hand-in keeps the ticks of the class; nothing changes under a save on its way; an answer that comes after leaving is told, but opens nothing again (`TeacherSavesTest`).
- A mark that is kept on the phone for lack of internet is shown as if it were saved.

## Chat, alerts and the office

- **A chat opens at its newest message** and grows upwards (`reverseLayout`), so older messages never move what is being read. One's own message, or a new one while at the end, brings the list down; somebody reading further up is left there.
- **What was typed stays with its chat** until it is sent. A sent message stands in the chat at once; if the school refuses it, the words go back into the field, also when the chat was left (`ChatTest`).
- The chat asks for new messages only while it is on the screen. There is no "online" dot and no "typing": the server does not send them.
- **Notifications** stand by day; only kinds that are there can be chosen. With a kind chosen, older ones come on a tap.
- **Reports** draws three reports on top (fees, attendance of the last five school days, class averages), only those this person may see. Bars start at zero.
- **The school's plan** is mentioned to the owner and whoever may see the bills, never to teachers, parents or students (`schoolNote`), as on the website.
- **Another school starts the app afresh** (`onSwitched`): nothing that was open or typed in one school is seen in the other.
- An answer that comes after an exam's results were left does not open them again; a leave application or a returned book cannot be answered twice (`TeacherSavesTest`).

## Old phones

The app runs from Android 6. Dates come from `Formats`: `java.time` stops the app before Android 8 (`OldAndroidTest` reads the code).

Before Android 9 a sheet is our own `PlainSheet` (in `ui/motion/Sheet.kt`): the library's stops the app on Android 6 as soon as it opens, and on Android 8 the keyboard jumps up over it. It looks, rises, closes and is pulled down like the other. Always use `AppSheet`, which chooses.

## Large text

With 200% text (**Largest** on a phone set to 200%) on a phone of 320 dp no word may be broken in two. Two things on one line go in `BothEnds`, which puts them under each other when they do not fit; a word that is still too wide gets smaller with `wholeWords()`. Every picture test checks this (`assertAmountsWhole`).

## Honesty

No figure is shown that the server did not send, and features the server does not have are not drawn. The class average on the marks page is worked out from the marks on it.

## Fonts

Bundled in `core/src/main/res/font` (no download at start), Latin characters and Urdu letters only.

**Urdu is shown in Nastaleeq, from the right.** Use `SchoolText` for everything people write themselves (notices, diary, homework, messages, names); rows (`ListRow`) do it already. Words with letters the font does not have (Sindhi, Pashto) stay in the phone's own font.

- Inter 4.1: © 2016 The Inter Project Authors (https://github.com/rsms/inter), SIL Open Font License 1.1.
- Noto Nastaliq Urdu 3.009, weights 400 and 600, made smaller to the letters in `Urdu.kt`: © 2022 The Noto Project Authors (https://github.com/notofonts/nastaliq), SIL Open Font License 1.1. Jameel Noori Nastaleeq is not used: it has no clear licence for business use and is 13 MB.
- Instrument Serif Italic: © The Instrument Serif Project Authors, SIL Open Font License 1.1.
