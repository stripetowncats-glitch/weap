# WeaponTraitsSMP

A Paper 1.21.11 SMP plugin. Players receive one randomly assigned vanilla weapon, and each player kill levels up that weapon.

**Made by Jestire.**

## Features

- First-time players receive one randomly selected weapon trait: Sword, Axe, Spear, Mace, or Trident.
- The five vanilla Minecraft item models float in a ring around the player during the selection animation.
- A glowing highlight cycles through the weapons, slows down, and reveals the winner.
- Each player kill adds one level to their assigned weapon, up to the configured maximum.
- Weapon level adds bonus attack damage to the assigned weapon.
- Player weapon and level are saved in the plugin config.
- `/weapontraits` shows your assigned weapon and level.
- `/about` displays the Jestire creator credit.
- No resource pack or custom item textures are needed.

## Requirements

- Paper 1.21.11
- Java 21
- Maven (only needed to build locally; GitHub Actions builds it automatically)

## Build using GitHub

1. Create a GitHub repository.
2. Upload the contents of this project so `pom.xml`, `src/`, and `.github/` are at the repository root.
3. Open the **Actions** tab and enable GitHub Actions if prompted.
4. Push/commit to `main` or `master`, or run **Build Paper plugin** using **Run workflow**.
5. Open the completed workflow run.
6. Under **Artifacts**, download `WeaponTraitsSMP`.
7. Put the downloaded JAR in your Paper server's `plugins` folder and restart the server.

## Build locally

From the folder containing `pom.xml`, run:

```bash
mvn clean package
```

The JAR will be created in `target/`.

## Configuration

After the first server start, edit `plugins/WeaponTraitsSMP/config.yml`:

- `max-level`: maximum weapon level (default 30)
- `damage-per-level`: bonus attack damage per level (default 0.5)
- `roll-duration-ticks`: selection animation duration (default 60 ticks)
- `restore-on-respawn`: restore the assigned weapon if it is missing after respawn

Restart the server or run `/weapontraits reload` after changing the config.

## Commands

- `/weapontraits` — show your weapon and level
- `/weapontraits reload` — reload config (operator permission)
- `/about` — show the creator credit

## License

MIT
