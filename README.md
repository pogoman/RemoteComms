# Remote Comms

Space travel was invented, and now so are telephones.

- Open the **Intel screen** and pick the new **Comms** category: every colony on the relay network is listed, like contacts are. Select one and press **Hail colony [H]** to browse its comm directory exactly as if you were docked: station commanders, administrators, contacts, officers for hire.
- Or pick one of your contacts and press **Message contact [H]** to call them directly.

Talk, pick up missions and progress quests without flying there.

## Rules

- **Range** - your fleet must be in a star system with a working comm relay, or in hyperspace within 3 light-years of one. Once you are on the network you can reach any planet whose own system also has a working relay, plus everything in the system you are in. Contacts follow the same rule: their colony has to be reachable.
- **No handovers** - nothing can be physically handed over on a remote link. While a channel is open your cargo is out of reach, so deliveries and turn-ins (procurement, smuggling runs, gifts) still need a visit. Options that hand over a ship (Kanta's gifts, the Ziggurat, Nexerelin ship sales) are shown but disabled. Credits, crew and marines are unaffected. Cargo or ships someone gives *you* are delivered as normal.
- Hidden markets (undiscovered pirate and Pather bases) cannot be hailed.
- Only developed contacts (priority, regular or suspended) can be messaged. Potential contacts still have to be met in person.

## Settings

In-game via LunaLib (optional), or `data/config/settings.json` without it: relay requirement, hyperspace range, network-wide vs local-only reach, the contact button, and the handover block. The list of blocked ship-handover options (`rap_blockedOptions`) is in `settings.json`; add option ids from other mods there. So is `rap_extraStations`, for stations like Galatia Academy that run their own market outside the economy and would otherwise be missed.

## Compatibility

Utility mod - stores nothing in the save, so it can be added or removed at any time. The Comms entries are taken out of the intel list before every save and put back after. Works with modded markets and conversations, since it reuses the game's own comm directory and rules.

The contact button works by swapping each vanilla contact intel item for a subclass with one extra button, carrying exactly the same state. Every contact is swapped back to vanilla before the game saves, so saves never reference this mod. Other mods' own contact types (for example Nexerelin's special contacts) are left alone and do not get the button.

## Building

`compile.ps1` (needs a JDK 17; set `JAVA_HOME`).
