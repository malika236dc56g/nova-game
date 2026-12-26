# Carrom Board — Android (2 Player Wi-Fi / Bluetooth)

Native Android app (Java, no libraries). APK: `CarromBoard.apk` (v2.0)
Modern deep-purple UI based on the supplied design, enhanced with a
little 3D-look mascot character, player avatars (boy / girl / robot),
realistic wood-grain board, glossy shaded coins and striker, score
cards, turn pill and a Striker position slider. All UI text is English.

## How to play
- **Wi-Fi:** both phones on the same Wi-Fi or one phone's hotspot.
  One phone taps Wi-Fi Match > Create Room and shows an IP.
  The other taps Wi-Fi Match > Join Room and enters that IP.
- **Bluetooth:** pair both phones in Settings first, then
  Bluetooth Match > Create Room on one, Join Room on the other.
- **2 Players, One Phone** and **Play vs Computer** modes included.

Slide the striker with your finger or the slider, then pull back on
the board and release to shoot. Your opponent's aiming is shown live.

Rules: own coin = 10 + another turn. Queen = 30 but must be covered.
Striker pocketed = foul, -10. One colour finished = match over.

## Rebuild
`bash build.sh` (needs JDK 17 + Android SDK 34 in tools/).
