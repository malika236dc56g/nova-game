# Carrom Board — Android (2 / 3 / 4 Players, Wi-Fi / Bluetooth)

Native Android app (Java, no libraries). APK: `CarromBoard.apk` (v3.0)
Modern deep-purple UI from the supplied design, total English, a little
3D-look mascot character, player avatars (boy / girl / robot), realistic
wood board (design colours), clearly white vs black glossy coins, score
cards, turn pill and a Striker position slider.

## Modes
- **Play vs Computer**
- **2 Players, One Phone** and **3 or 4 Players, One Phone**
  (board turns to each player; 3P = everyone for themselves, any coin
  scores; 4P = partners opposite, P1+P3 white vs P2+P4 black)
- **Wi-Fi Match / Bluetooth Match — Custom Room:** the host picks a
  room name and 2, 3 or 4 players. Friends join with the same room
  name (plus the host IP on Wi-Fi, or the paired host phone on
  Bluetooth). Every phone sees its own side at the bottom, aiming is
  shown live, and the host keeps everyone in sync.

Wi-Fi: all phones on the same Wi-Fi or one phone's hotspot.
Bluetooth: pair all phones with the host in Settings first.

Slide the striker with your finger or the slider, then pull back on
the board and release to shoot.

Rules: own coin = 10 + another turn. Queen = 30 but must be covered.
Striker pocketed = foul, -10.

## Rebuild
`bash build.sh` (needs JDK 17 + Android SDK 34 in tools/).
