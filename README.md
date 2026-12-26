# Nova Game — Android (Carrom + Cross & Dot)

Native Android app (Java, no libraries). APK: `NovaGame.apk` (v3.1)
Modern deep-purple UI from the supplied design, total English, a little
3D-look mascot character, player avatars (boy / girl / robot), realistic
wood board (design colours), clearly white vs black glossy coins, score
cards, turn pill and a Striker position slider.

Two games in one app. The first screen asks which game to play.

## Cross & Dot
2 players on one phone, or play vs the computer. Make a line of
three crosses or dots to win the round; scores are kept.

## Carrom modes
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
