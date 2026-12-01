# BlightedMC

[![XERJ Corpus Hub contributor](https://hub.xerj.org/contributors/Trixmas/badge.svg)](https://hub.xerj.org/contributors/Trixmas)

A Minecraft server plugin delivering a high-difficulty survival experience with custom mobs, weapons, and much more.

Vanilla Minecraft is no longer **CHALLENGING** enough. That's why the Blight is now corrupting your world to put your
survival skills to the test.

## Demo

This demo showcases some of BlightedMC's gameplay mechanics. Explore
the [BlightedMC Wiki](https://github.com/Trixmas/BlightedMC/wiki) to discover everything the Blight has to offer.

https://github.com/user-attachments/assets/45c34ca7-a766-4bbe-94bd-d053cf85b781

https://github.com/user-attachments/assets/5f23ecd6-8307-4751-b913-3669e601bcb3

## Project Structure

- **`bedrock`**: Shared framework powering the plugins.
- **`blighted-smp`**: Main plugin introducing custom survival content and mechanics.
- **`blighted-mod`**: Server moderation and management tools.

## Requirements

- Java 26+
- Spigot 26.3
- Maven (for building from source)

## Getting Started

Clone the repository and build the project from its root:

```bash
mvn clean package
```

1. Copy the `blighted-smp` JAR from its `target/` directory into your server's `plugins/` directory.
2. Optionally, install `blighted-mod` for moderation tools.
3. Start your server.

*May the Blight be with you.*
