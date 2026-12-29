# Tokenized Stickers · Utya

A dark-theme Telegram client experiment for Android and iOS. The Duck sticker pack has a link to an existing TON token. A sticker sent in chat keeps its usual appearance.

**Source prototype for Telegram Design review.** This is an independent modification. No official Telegram release, account credentials or signed app binaries are included.

## What changes

| Surface | Interaction |
| --- | --- |
| Sticker keyboard | The Duck section header shows $UTYA and its USD price. Wider layouts also show the signed 24-hour change. |
| Chat | Tap a regular Duck sticker to open Telegram’s pack preview. |
| Pack preview | A row below the title shows $UTYA, TON, the price, a sparkline and the 24-hour change. The grid and install controls stay native. |
| Pair details | Tap the row for UTYA / USD. Android opens a Telegram bottom sheet. On iOS the chart expands in place and a second tap collapses it. |

The Desktop prototype opens Gram Wallet. The mobile patches currently provide a read-only chart within Telegram. They do not open a wallet, sign transactions, issue tokens or change sticker ownership.

## Review the code

| Platform | Upstream revision | Changes |
| --- | --- | --- |
| Android 13.4.6 | [DrKLO/Telegram · 4a0740d](https://github.com/DrKLO/Telegram/tree/4a0740dc2a41e53bbb563eee9dafdcf3999bb8d7) | [UI integration](android/integration.patch) · [Quote view](android/TMessagesProj/src/main/java/org/telegram/ui/Components/UtyaQuoteView.java) · [Market data](android/TMessagesProj/src/main/java/org/telegram/ui/Components/UtyaMarket.java) |
| iOS 13.5 | [TelegramMessenger/Telegram-iOS · 4334a02](https://github.com/TelegramMessenger/Telegram-iOS/tree/4334a025cfdfcbf10ed5d98d5f07914797e7c19f) | [UI integration](ios/integration.patch) · [Quote control and feed](ios/submodules/TelegramUI/Components/EntityKeyboard/Sources/UtyaStickerQuote.swift) |

## Apply to your own checkout

Run these commands from this repository with Git and Python 3.10 or later. Each target must be a clean checkout at the pinned revision. The script checks the revision and patch, then copies the new sources without committing anything. Omit the final command to only check compatibility.

### Android

```sh
git clone --filter=blob:none --no-checkout https://github.com/DrKLO/Telegram.git ../Telegram-Android
git -C ../Telegram-Android checkout 4a0740dc2a41e53bbb563eee9dafdcf3999bb8d7
python3 apply.py android ../Telegram-Android --check
python3 apply.py android ../Telegram-Android
```

Follow the [Android build instructions](https://github.com/DrKLO/Telegram/blob/4a0740dc2a41e53bbb563eee9dafdcf3999bb8d7/README.md) with your own API credentials and signing configuration.

### iOS

```sh
git clone --filter=blob:none --no-checkout https://github.com/TelegramMessenger/Telegram-iOS.git ../Telegram-iOS
git -C ../Telegram-iOS checkout 4334a025cfdfcbf10ed5d98d5f07914797e7c19f
git -C ../Telegram-iOS submodule update --init --recursive
python3 apply.py ios ../Telegram-iOS --check
python3 apply.py ios ../Telegram-iOS
```

Follow the [iOS build instructions](https://github.com/TelegramMessenger/Telegram-iOS/blob/4334a025cfdfcbf10ed5d98d5f07914797e7c19f/README.md) on macOS with the pinned Xcode version and your own configuration.

## Binding and network behavior

| Field | Value |
| --- | --- |
| Sticker set | [UtyaDuck](https://t.me/addstickers/UtyaDuck) · `773947703670341644` |
| TON token | `EQBaCgUwOoc6gHCNln_oJzb0mVs79YG7wYoavh-o1ItaneLA` |
| TON pool | `EQCO9NDT4Il25_4ZpHIOgMAUbRJvpsI9pLzqhD8X7eTVB7X_` |

The binding uses the set ID. Renaming another pack to Duck cannot trigger the integration. A shared in-memory feed queries DexScreener for the pinned TON base token and pool about every 30 seconds. GeckoTerminal supplies up to 25 hourly USD closes, normally refreshed every five minutes. Missing data is left blank or marked with a dash. The feed does not synthesize prices.

Requests go directly to both providers when the relevant views are active. Providers receive normal network metadata such as IP addresses and the public token or pool identifier. The requests contain no Telegram user ID, chat ID, message, wallet address or API credentials.

## Verification

Both integrations applied cleanly to the revisions above. The new Java components compiled in isolation against Android classes with Telegram API stubs. The market parser passed deterministic tests and checks against captured provider responses. The Swift changes passed a syntax parse. Full Android and iOS builds, simulator testing and device validation are pending.

To run the offline data checks with JDK 17 and a local [org.json jar](https://repo.maven.apache.org/maven2/org/json/json/20250517/json-20250517.jar) named `json.jar` in the current directory, use the commands below. On Windows use a semicolon as the Java classpath separator.

```sh
javac -encoding UTF-8 -cp json.jar -d build/tests android/TMessagesProj/src/main/java/org/telegram/ui/Components/UtyaMarket.java tests/MarketTest.java
java -cp build/tests:json.jar org.telegram.ui.Components.MarketTest
```

### Device review checklist

1. Enable a dark theme, install Duck and open its keyboard section. Confirm that the price appears before tapping a sticker.
2. Open two different Duck stickers in a test chat. Check that the quote moves with the header, never overlaps the grid and stays readable while scrolling.
3. Tap the chart, inspect UTYA / USD and return to the same pack.
4. Switch to a different pack, recycle keyboard cells, test light mode and change orientation. Check that no unrelated header inherits the price.
5. Test offline launch, stale data and reconnect. Verify that native sending and installation remain available.

## License

New contributions are available under [GPL-2.0-or-later](LICENSE). Upstream code and assets remain subject to their original terms. Telegram and Utya are used here to identify the client and sticker set.
